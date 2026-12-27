import os, sys, threading, time, json, re, socket, struct, logging, hashlib, traceback
from pathlib import Path
root=Path(os.environ['SB_ROOT'])
home=Path(os.environ['SB_HOME'])
version=os.environ['SB_VERSION']
state=dict(phase='loading',msg='正在加载本机引擎',version=version,game='',online=0,hello=0,sent=0,ask=0,reply=0,probe=0,errors=0,ms=0,model='',events=[])
lock=threading.RLock()
def save():
    with lock:
        state['updated']=int(time.time())
        state['pid']=os.getpid()
        try:state['rss']=round(int(Path('/proc/self/statm').read_text().split()[1])*os.sysconf('SC_PAGE_SIZE')/1048576)
        except (OSError,IndexError,ValueError):pass
        tmp=home/'status.tmp'
        tmp.write_text(json.dumps(state))
        tmp.replace(home/'status.json')
def event(msg):
    with lock:
        state['events']=(state['events']+[time.strftime('%H:%M:%S')+'  '+msg])[-10:]
        save()
def phase(key,msg):
    with lock:
        state.update(phase=key,msg=msg)
        event(msg)
def run():
    try:main()
    except BaseException as e:
        traceback.print_exc()
        phase('error','启动失败 · '+type(e).__name__+' '+str(e).replace(str(home),'…')[:130])
def main():
    phase('loading','正在校验已导入的模型')
    models=home/'models'
    cat=json.loads((root/'catalog.json').read_text())
    names={r['name'].split('-')[0]:r['label'] for r in cat['models']}
    allowed={r['name']:r['sha256'] for r in cat['models']}
    pts=list(models.glob('*.pt'))
    if not pts:raise ValueError('请先导入一个角色模型')
    for p in pts:
        with p.open('rb') as f:
            if hashlib.file_digest(f,'sha256').hexdigest()!=allowed.get(p.name):raise ValueError('模型校验失败，请重新导入')
    base=root/version
    sys.path.insert(0,str(base/'server'))
    phase('loading','正在初始化 PyTorch')
    import torch
    torch.set_num_threads(2)
    torch.set_num_interop_threads(1)
    import advisor_server as srv
    phase('loading','正在加载角色模型')
    handle0=srv.AdvisorRequestHandler.handle
    decode0=srv.decode_request
    encode0=srv.encode_response
    write0=srv.write_message
    loop0=srv.AdvisorTCPServer.serve_forever
    local=threading.local()
    def handle(obj):
        local.live=False
        local.kind=''
        local.ok=False
        try:return handle0(obj)
        finally:
            if local.live:
                with lock:
                    state['online']-=1
                    event('游戏已断开，等待重新连接')
    def decode(raw):
        local.kind=''
        local.ok=False
        h,frame=decode0(raw)
        local.start=time.monotonic()
        with lock:
            client=h.get('client','')
            if h.get('op')=='hello':
                m=re.fullmatch(r'SpireAdvisor/(\d{1,3}\.\d{1,3}\.\d{1,3})',str(client))
                if m:
                    local.kind='game'
                    state['game']=m[1]
                    state['hello']+=1
                    event('收到游戏握手 · '+m[1])
                elif client=='SpireAdvisor/probe':
                    state['probe']+=1
                    if state['probe']==1:event('收到托管探测，请关闭自动启停')
            elif h.get('op')=='infer' and local.live:
                local.kind='infer'
                state['ask']+=1
                if state['ask']==1:event('收到首个推理请求')
        return h,frame
    def encode(response):
        raw=encode0(response)
        local.ok=response.get('ok') is True
        local.retry=response.get('error')=='reset_flags_mismatch'
        if local.kind=='game':local.ok=local.ok and response.get('server','').startswith('advisor/')
        local.prediction=response.get('pwin')
        ch=response.get('model_character')
        if ch in names:state['model']=names[ch]
        return raw
    def write(sock,data):
        res=write0(sock,data)
        with lock:
            if local.kind and not local.ok:
                if getattr(local,'retry',False):event('正在同步编码参数')
                else:
                    state['errors']+=1
                    if state['errors']<=3:event('服务返回错误，请核对版本和角色')
            elif local.kind=='game' and not local.live:
                state['trace']=[]
                state['online']+=1
                local.live=True
                state['sent']+=1
                event('握手已回复' if state['game']==version else 'MOD 版本与服务端不同')
            elif local.kind=='infer':
                state['reply']+=1
                v=local.prediction
                if type(v) in (float,int) and 0<=v<=1:
                    state['trace']=(state.get('trace',[])+[round(v*100,1)])[-24:]
                state['ms']=round((time.monotonic()-local.start)*1000)
                if state['reply']==1:event('首次推理结果已发出')
            local.kind=''
        return res
    def ready(server):
        try:
            from protocol import AdvisorClient
            with AdvisorClient(timeout=25) as cli:
                h=cli.hello()
                if h.get('ok')!=True or not h.get('server','').startswith('advisor/'):raise ValueError()
            phase('ready','本机自检通过，可以进入游戏')
            while not (home/'stop').exists():
                time.sleep(1)
                save()
        except Exception as e:
            phase('error','本机握手未完成 · '+type(e).__name__)
        server.shutdown()
    def loop(server,*args,**kwargs):
        threading.Thread(target=ready,args=(server,),daemon=True).start()
        return loop0(server,*args,**kwargs)
    srv.AdvisorRequestHandler.handle=handle
    srv.decode_request=decode
    srv.encode_response=encode
    srv.write_message=write
    srv.AdvisorTCPServer.serve_forever=loop
    rc=srv.main(['--host','127.0.0.1','--port','47800','--device','cpu','--models-dir',str(models),'--vocab-dir',str(base/'vocab')])
    if rc:phase('error',{2:'没有可用模型',3:'47800 已被占用，请停止其他服务',4:'模型加载失败，请重新导入'}.get(rc,'服务异常退出'))
    elif state['phase']!='error':phase('off','服务已停止')
