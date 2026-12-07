#!/data/data/com.termux/files/usr/bin/bash
# SPIRE_ANDROID_TOOLBOX_V1 - independent community helper
# Requires official Termux ARM64. Optional shell autostart; no default changes to SillyTavern.
set -u
if [ -z "${PREFIX:-}" ] || [ ! -x "$PREFIX/bin/pkg" ] || [ "$(uname -m)" != aarch64 ]; then
  echo '请在 Android ARM64 的 Termux 中运行（不是 Debian / proot）。'; exit 1
fi
umask 077
BOX="$HOME/.spire-toolbox"
mkdir -p "$BOX" || exit 1
# Rebuild the embedded manager even for --start, so self-updates take effect.

# Copy the current script to a private path; do not overwrite unrelated commands.
if [ ! -f "$PREFIX/bin/spire-box" ] || grep -q '^# SPIRE_ANDROID_TOOLBOX_V1' "$PREFIX/bin/spire-box"; then
  if [ "$0" != "$PREFIX/bin/spire-box" ]; then
    cp "$0" "$BOX/launcher.tmp.$$" && chmod 700 "$BOX/launcher.tmp.$$" && mv "$BOX/launcher.tmp.$$" "$PREFIX/bin/spire-box" || exit 1
  fi
else
  echo '已有其他 spire-box 命令，未覆盖；仍可用本文件启动。'
fi
cat > "$BOX/manager.py.tmp.$$" <<'SPIRE_MANAGER_EOF'
#!/usr/bin/env python3
import fcntl
import hashlib
import zipfile
import shutil
import os
from pathlib import Path
import signal
import socket
import subprocess
import sys
import time

HOME = Path.home()
ROOT = HOME / 'spire-advisor'
IDLE = HOME / 'spire_idle.py'
STATE = HOME / '.spire-menu'
STATE.mkdir(mode=0o700, exist_ok=True)
PIDFILE = STATE / 'relay.pid'
LOG = STATE / 'relay.log'
MODELS = (
    'IRONCLAD-s49r4-h18-v97070-ema.pt',
    'SILENT-s59r4-h18-v244774-ema.pt',
    'REGENT-s58r4-h15-v64618-ema.pt',
    'NECROBINDER-s50r4-h12-v107696-ema.pt',
    'DEFECT-s48d12-h15-v104813-ema.pt',
    'FOOL-s44fr4-h15-v255133-ema.pt',
)


def proc_info(pid):
    try:
        p = Path('/proc') / str(pid)
        if p.stat().st_uid != os.getuid():
            return None
        args = [os.fsdecode(a) for a in (p / 'cmdline').read_bytes().split(b'\0') if a]
        raw = (p / 'stat').read_text().rsplit(')', 1)[1].split()
        if raw[0] == 'Z':
            return None
        return args, int(raw[1]), raw[19]
    except (OSError, ValueError, IndexError):
        return None


def is_relay(pid):
    info = proc_info(pid)
    if not info:
        return False
    args = info[0]
    if len(args) < 2 or not Path(args[0]).name.startswith('python'):
        return False
    try:
        script_index = 1
        while script_index < len(args) and args[script_index] in ('-u', '-B', '-I', '-E', '-s', '-S'):
            script_index += 1
        if script_index >= len(args):
            return False
        script = Path(args[script_index])
        if not script.is_absolute():
            script = Path(os.readlink(f'/proc/{pid}/cwd')) / script
        return script.resolve() == IDLE.resolve()
    except OSError:
        return False


def all_pids():
    try:
        return [int(p.name) for p in Path('/proc').iterdir() if p.name.isdecimal()]
    except OSError:
        return []


def relay_pids():
    candidates = set(all_pids())
    try:
        candidates.add(int(PIDFILE.read_text().strip()))
    except (OSError, ValueError):
        pass
    return sorted(p for p in candidates if is_relay(p))


def listening(port):
    with socket.socket() as sock:
        sock.settimeout(0.3)
        return sock.connect_ex(('127.0.0.1', port)) == 0


def children(pid):
    result = set()
    try:
        result.update(int(p) for p in Path(f'/proc/{pid}/task/{pid}/children').read_text().split())
    except (OSError, ValueError):
        pass
    for p in all_pids():
        info = proc_info(p)
        if info and info[1] == pid:
            result.add(p)
    return sorted(p for p in result if proc_info(p) and proc_info(p)[1] == pid)


def backend_pids(relays):
    result = []
    for pid in relays:
        for child in children(pid):
            info = proc_info(child)
            if info and 'server/advisor_server.py' in info[0] and '47801' in info[0]:
                result.append(child)
    return result


def start():
    if relay_pids():
        print('AI 自动待机服务已经运行，无需重复启动。')
        return
    if listening(47800) or listening(47801):
        print('端口 47800 或 47801 已被占用。请先停止旧的 AI 服务（原终端 Ctrl+C），不自动结束未知进程。')
        return
    if not IDLE.is_file() or not (ROOT / 'server/advisor_server.py').is_file():
        print('未找到推理服务文件，请先选择 1 安装。')
        return
    if not any((ROOT / 'models' / n).is_file() and (ROOT / 'models' / n).stat().st_size > 0 for n in MODELS):
        print('没有当前兼容组合的模型，请先选择 2、3 或 4 安装。')
        return
    if LOG.exists() and LOG.stat().st_size > 2 * 1024 * 1024:
        LOG.replace(STATE / 'relay.previous.log')
    with LOG.open('wb') as log:
        p = subprocess.Popen([sys.executable, '-u', str(IDLE)], cwd=HOME,
                             stdin=subprocess.DEVNULL, stdout=log, stderr=log,
                             start_new_session=True)
    PIDFILE.write_text(str(p.pid))
    deadline = time.monotonic() + 5
    while time.monotonic() < deadline:
        if p.poll() is not None:
            print('启动失败：\n' + LOG.read_text(errors='replace')[-2500:])
            PIDFILE.unlink(missing_ok=True)
            return
        if '[待机]' in LOG.read_text(errors='replace') and listening(47800):
            print(f'AI 自动待机已启动（PID {p.pid}），可返回工具箱菜单或直接打开游戏。')
            print('空闲 60 秒自动释放模型，不额外申请防休眠锁。')
            return
        time.sleep(0.1)
    print(f'启动状态待确认，请选择 7 查看日志：{LOG}')


def stop():
    relays = relay_pids()
    if not relays:
        print('未发现自动待机服务。若旧版 spire-ai 仍在运行，请在原终端按 Ctrl+C。')
        return
    targets = {p: proc_info(p) for p in relays}
    for p, identity in targets.items():
        if identity and is_relay(p) and proc_info(p) == identity:
            try:
                os.kill(p, signal.SIGINT)
            except ProcessLookupError:
                pass
    deadline = time.monotonic() + 10
    while time.monotonic() < deadline:
        remaining = [p for p in relays if is_relay(p) and proc_info(p) == targets[p]]
        if not remaining:
            PIDFILE.unlink(missing_ok=True)
            print('自动待机服务已退出。')
            if listening(47801):
                print('内部端口仍在监听，请稍后查看 7；未强制终止其他进程。')
            return
        time.sleep(0.2)
    print('服务仍在退出或未响应，未强制结束。请查看 7 或回到原终端停止。')


HASHES = (
    'c79ee4cafc1fa5939378eabb4855670184c4fb885fea640bbd6e367475a60222',
    'a9637cc156e593df3516bb838cb0419f587d638efc31b201f68efeeb9175c96c',
    'd8a02d6ed8370731739ac248924414367459fa8af1c27417aafcd4839eafd2b7',
    'db5b4ef330d0ef63f8ec53ec2eb7ad482ee8f5698b85a9b84c4bf5827fd02b6b',
    '7ccd0b179b1835032d69410c169a5781e6501cc06481e1cb747172b28cf1225f',
    '579f2cad5bc2076ba39a35d7050fe924ad33d67e2e74370f56037322ac9d52c0',
)
BASE = 'https://github.com/YuuLuo/spirenet/releases/download/v2.2/'
MOD_NAME = 'SpireAdvisor-v1.7.4-STS2-v0.114.0.zip'
MOD_URL = 'https://github.com/YuuLuo/spire-advisor/releases/download/v1.7.4/' + MOD_NAME

def sha256(path):
    with path.open('rb') as f:
        return hashlib.file_digest(f, 'sha256').hexdigest()

def busy():
    return bool(relay_pids() or listening(47800) or listening(47801))

def require_idle():
    if busy():
        raise ValueError('请先选择 6 停止待机服务；旧版 spire-ai 请在原终端 Ctrl+C。')

ROLE_NAMES = {'IRONCLAD':'铁甲战士', 'SILENT':'静默猎手', 'REGENT':'储君',
              'NECROBINDER':'亡灵契约师', 'DEFECT':'故障机器人', 'FOOL':'愚者'}

def role_label(name):
    key = name.split('-',1)[0]
    return ROLE_NAMES.get(key,key) + ' / ' + key

def model_folder():
    if not (ROOT / 'server/advisor_server.py').is_file() or not (ROOT / 'vocab').is_dir():
        raise ValueError('基础环境未安装，请先选择 1。')
    folder = ROOT / 'models'
    folder.mkdir(exist_ok=True)
    return folder

def selected_models():
    print('输入角色编号，可用空格或逗号分隔（例如 1 3）；A 全选，0 返回。')
    for i,n in enumerate(MODELS,1):
        p = ROOT / 'models' / n
        print(f'{i}. {role_label(n)}' + ('（已有文件）' if p.is_file() else ''))
    choice = input('选择：').strip().lower()
    if choice in ('','0'):
        return []
    if choice == 'a':
        return list(MODELS)
    numbers = choice.replace(',',' ').replace('，',' ').split()
    if not numbers or any(not re.fullmatch(r'[1-6]',x) for x in numbers):
        raise ValueError('请输入 1～6 的角色编号、A 或 0。')
    return [n for i,n in enumerate(MODELS,1) if str(i) in numbers]

def install_verified(part, dest, expected):
    if sha256(part) != expected:
        raise ValueError('SHA-256 不匹配：'+dest.name)
    if dest.exists():
        backup = dest.with_name(dest.name + '.bad-' + str(time.time_ns()))
        shutil.copy2(dest,backup)
    part.replace(dest)

def model_download(url,dest,expected):
    part=dest.with_name(dest.name+'.part')
    if part.is_file() and sha256(part)==expected:
        install_verified(part,dest,expected)
        return
    args=['curl','-fL','--retry','3','--connect-timeout','20','--write-out','%{http_code}']
    resume=part.is_file() and part.stat().st_size>0
    if resume:
        print('发现未完成的下载，尝试断点续传。',flush=True)
    result=subprocess.run(args+(['-C','-'] if resume else [])+[url,'-o',str(part)],stdout=subprocess.PIPE,text=True)
    if resume and (result.returncode in (33,36) or result.stdout.strip()=='416'):
        print('服务器不接受该续传位置，重新下载此文件。',flush=True)
        part.unlink(missing_ok=True)
        result=subprocess.run(args+[url,'-o',str(part)],stdout=subprocess.PIPE,text=True)
    if result.returncode:
        raise subprocess.CalledProcessError(result.returncode,'curl')
    if sha256(part)!=expected:
        part.unlink(missing_ok=True)
        raise ValueError('下载文件 SHA-256 不匹配，已移除错误临时文件；原模型未修改。')
    install_verified(part,dest,expected)

def download(custom=False):
    require_idle()
    folder=model_folder()
    names=selected_models() if custom else list(MODELS)
    if not names:
        return
    extras=[p.name for p in folder.glob('*.pt') if p.name not in MODELS]
    if extras:
        print('注意：检测到其他权重，请自行确认没有同角色旧版混用：'+', '.join(extras))
    for i,name in enumerate(names,1):
        expected=HASHES[MODELS.index(name)]
        dest=folder/name
        if dest.is_file() and sha256(dest)==expected:
            print(f'[{i}/{len(names)}] 校验通过，跳过 {role_label(name)}',flush=True)
            continue
        print(f'[{i}/{len(names)}] 下载 {role_label(name)}：{name}',flush=True)
        model_download(BASE+name,dest,expected)
        print('SHA-256 校验通过。')
    print('选定角色均已通过 SHA-256 校验。未选择的角色保持原样。')

def model_status(verify=False):
    for name,expected in zip(MODELS,HASHES):
        p=ROOT/'models'/name
        if p.is_file():
            state=('校验通过' if sha256(p)==expected else '校验失败') if verify else '已有文件（未校验）'
        else:
            state='未安装'
        print(f'{role_label(name)}：{state}')
    if verify:
        print('仅检查现有模型，不下载、不删除；缺失或损坏可选择 3 或 4 补装。')

# Search only public download folders, never the entire device or app-private data.
PUBLIC_DOWNLOAD_NAMES = {
    'download','downloads','quark','quarkdownloads','quarkdownload','夸克','夸克网盘',
    'baidunetdisk','baidunetdiskdownload','baidu','百度网盘','ucdownloads',
    'aliyundrive','alipan','阿里云盘','115','thunderdownload','xunlei','迅雷',
}

def is_model_source(p):
    try:
        if not p.is_file() or not os.access(p,os.R_OK):
            return False
        if p.name in MODELS:
            return True
        if p.suffix.lower()!='.zip':
            return False
        with zipfile.ZipFile(p) as archive:
            return any(not x.is_dir() and Path(x.filename).name in MODELS for x in archive.infolist())
    except (OSError,ValueError,zipfile.BadZipFile,RuntimeError):
        return False

def discover_model_sources(manual=None):
    roots=[]
    files=[]
    seen=set()
    scanned=set()
    truncated=False
    if manual is not None:
        p=Path(manual).expanduser()
        if p.is_file():
            return ([p.resolve()] if is_model_source(p) else []),False
        if not p.is_dir():
            return [],False
        roots.append(p)
    else:
        roots.append(HOME/'storage/downloads')
        shared=HOME/'storage/shared'
        try:
            roots.extend(p for p in shared.iterdir() if p.name.casefold() in PUBLIC_DOWNLOAD_NAMES and not p.is_symlink() and p.is_dir())
        except OSError:
            pass
        for package in ('com.quark.browser','com.baidu.netdisk','com.UCMobile','com.alicloud.databox','com.xunlei.downloadprovider'):
            p=shared/'Android/media'/package
            if p.is_dir() and not p.is_symlink():
                roots.append(p)
    visited=0
    inspected=0
    for root in roots:
        try:
            root=root.resolve(strict=True)
        except (OSError,RuntimeError):
            continue
        stack=[(root,0)]
        while stack:
            folder,depth=stack.pop()
            if folder in scanned:
                continue
            if visited>=3000 or inspected>=25000 or len(files)>=250:
                truncated=True
                break
            scanned.add(folder)
            visited+=1
            try:
                with os.scandir(folder) as entries:
                    for entry in entries:
                        inspected+=1
                        if inspected>25000 or len(files)>=250:
                            truncated=True
                            break
                        if entry.name.startswith('.') or entry.is_symlink():
                            continue
                        p=Path(entry.path)
                        try:
                            if entry.is_dir(follow_symlinks=False):
                                if depth<8:
                                    stack.append((p,depth+1))
                                else:
                                    truncated=True
                            elif entry.is_file(follow_symlinks=False) and (p.name in MODELS or p.suffix.lower()=='.zip'):
                                if p not in seen and is_model_source(p):
                                    seen.add(p)
                                    files.append(p)
                        except OSError:
                            continue
            except OSError:
                continue
        if visited>=3000 or inspected>=25000 or len(files)>=250:
            truncated=True
            break
    return sorted(files),truncated

def choose_model_sources(manual=None):
    files,truncated=discover_model_sources(manual)
    while True:
        if truncated:
            print('搜索已达到范围上限；可用 P 指定更精确的目录。')
        if files:
            print('找到可导入的模型文件（仅列出当前兼容组合）：')
            for i,p in enumerate(files,1):
                try:
                    size=p.stat().st_size/2**20
                except OSError:
                    size=0
                print(f'{i}. {p.name} ({size:.1f} MiB)')
                print('   位置：'+str(p.parent))
        else:
            print('没有找到匹配模型。请确认已下载到本机，而不只是保存到网盘。')
            print('自动搜索需要文件权限：termux-setup-storage。')
        choice=input('文件编号（空格分隔），A 全选，U 打开文件选择器，P 手动路径，0 返回：').strip().lower()
        if choice in ('','0'):
            return []
        if choice=='u':
            return None
        if choice=='p':
            raw=input('请输入本地文件或目录的完整路径（不要输入网盘链接）：').strip()
            if not raw:
                continue
            if len(raw)>=2 and raw[0]==raw[-1] and raw[0] in ('"',"'"):
                raw=raw[1:-1]
            files,truncated=discover_model_sources(raw)
            continue
        if choice=='a' and files:
            return files
        fields=choice.replace(',',' ').replace('，',' ').split()
        if not fields or any(not x.isascii() or not x.isdecimal() or not 1<=int(x)<=len(files) for x in fields):
            print('文件编号无效，请重新输入。')
            continue
        return [files[i-1] for i in sorted(set(map(int,fields)))]

def import_model_source(p,folder,picked=False):
    expected_by_name=dict(zip(MODELS,HASHES))
    accepted=0
    def import_one(name,stream):
        nonlocal accepted
        dest=folder/name
        expected=expected_by_name[name]
        if dest.is_file() and sha256(dest)==expected:
            print('已安装，跳过 '+role_label(name))
            accepted+=1
            return
        fd,tmp=tempfile.mkstemp(prefix='.import-',dir=folder)
        part=Path(tmp)
        try:
            with os.fdopen(fd,'wb') as out:
                total=0
                while chunk:=stream.read(1024*1024):
                    total+=len(chunk)
                    if total>1024**3:
                        raise ValueError('单个模型超过 1 GiB 上限。')
                    out.write(chunk)
            if sha256(part)!=expected:
                print('跳过：SHA-256 不匹配 '+name)
                return
            require_idle()
            install_verified(part,dest,expected)
            accepted+=1
            print('导入成功 '+role_label(name))
        finally:
            part.unlink(missing_ok=True)
    if picked:
        # Browser upload has no trusted filename; identify raw PT by hash first.
        actual=sha256(p)
        name=next((n for n,h in expected_by_name.items() if h==actual),None)
        if name:
            with p.open('rb') as stream:
                import_one(name,stream)
            return accepted
    elif p.name in expected_by_name:
        with p.open('rb') as stream:
            import_one(p.name,stream)
        return accepted
    if not zipfile.is_zipfile(p):
        return 0
    with zipfile.ZipFile(p) as archive:
        processed=set()
        for info in archive.infolist():
            name=Path(info.filename).name
            if info.is_dir() or name not in expected_by_name or name in processed:
                continue
            if info.file_size>1024**3:
                print('跳过过大的模型 '+name)
                continue
            before=accepted
            with archive.open(info) as stream:
                import_one(name,stream)
            if accepted>before:
                processed.add(name)
    return accepted

def public_folder(relative):
    # Only browse public shared storage. Do not expose HOME or Android private app data.
    if not isinstance(relative,str) or len(relative)>4096 or '\\' in relative:
        raise ValueError('无效目录')
    parts=relative.split('/') if relative else []
    if any(not x or x in ('.','..') or x.startswith('.') or '\x00' in x for x in parts):
        raise ValueError('无效目录')
    if len(parts)>=2 and parts[0].casefold()=='android' and parts[1].casefold() in ('data','obb'):
        raise ValueError('Android 应用私有目录不开放')
    root=(HOME/'storage/shared').resolve(strict=True)
    folder=root
    for part in parts:
        folder=folder/part
        if folder.is_symlink():
            raise ValueError('不允许符号链接目录')
    if not folder.is_dir() or not os.access(folder,os.R_OK|os.X_OK):
        raise ValueError('无法访问此目录，请检查存储权限')
    return folder

def public_folder_list(relative):
    folder=public_folder(relative)
    children=[]
    truncated=False
    with os.scandir(folder) as entries:
        for entry in entries:
            if entry.name.startswith('.') or entry.is_symlink():
                continue
            if relative.casefold()=='android' and entry.name.casefold() in ('data','obb'):
                continue
            if entry.is_dir(follow_symlinks=False):
                if len(children)>=500:
                    truncated=True
                    break
                children.append(entry.name)
    return {'path':relative,'folders':sorted(children,key=str.casefold),'truncated':truncated}

def folder_model_sources(relative):
    if not relative or relative.casefold()=='android':
        raise ValueError('请先进入具体下载目录，不能导入整个内部存储')
    folder=public_folder(relative)
    files,truncated=discover_model_sources(str(folder))
    return files,truncated

PICKER_HTML = '''<!doctype html><html lang="zh-CN"><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<title>SpireBox 本地模型导入</title>
<style>
body{font:16px system-ui,sans-serif;background:#10171e;color:#eef5f6;margin:0;padding:24px;line-height:1.6}
main{max-width:560px;margin:auto}h1{font-size:25px;color:#65dde0}
button,input{font:inherit;max-width:100%;box-sizing:border-box}
button{padding:13px 18px;border:0;border-radius:10px;background:#76d9cb;color:#102421;margin:8px 0;width:100%;font-weight:700}
button:disabled{opacity:.5}input{width:100%;padding:14px 0}pre{white-space:pre-wrap;overflow-wrap:anywhere;background:#1a2530;padding:12px;border-radius:10px}
small{color:#adbbc7}progress{width:100%}h2{font-size:18px}.tabs{display:flex;gap:8px}.tabs button[aria-pressed=false]{background:#273640;color:#d1e3e6}#folders{max-height:34vh;overflow:auto}#folders button,#up{background:#24343e;color:#e3eef0;text-align:left;overflow-wrap:anywhere}#path{overflow-wrap:anywhere;color:#76d9cb}#folderpanel[hidden],#filepanel[hidden],#found[hidden]{display:none}body{padding:16px}main{padding-bottom:24px}
</style><main><h1>⚔ SpireBox 本地模型导入</h1>
<p>从手机文件管理器选择原始 PT 模型或 ZIP 整合包，可多选。无需解压。</p>
<p><small>文件仅传输到本机 Termux，不上传互联网。每个模型通过 SHA-256 校验后才安装。</small></p>
<h2>导入方式</h2>
<div class="tabs"><button id="filemode" aria-pressed="true">选择文件</button><button id="foldermode" aria-pressed="false">选择文件夹</button></div>
<section id="filepanel">
<input id="files" type="file" multiple>
<button id="send">开始导入所选文件</button></section>
<section id="folderpanel" hidden>
<p><small>直接浏览手机公共存储，进入模型文件夹后可一次导入其中全部匹配的模型（包含子目录）。首次使用需在 Termux 执行 termux-setup-storage 并授权。</small></p>
<div id="path">内部存储</div>
<button id="up">返回上一级</button>
<div id="folders"></div>
<button id="preview">检查当前文件夹</button>
<pre id="found" hidden></pre>
<button id="folderimport" disabled>导入当前文件夹</button>
</section>
<progress id="progress" max="100" value="0"></progress>
<pre id="log">请选择文件。</pre>
<button id="finish">完成 / 返回工具箱</button>
<script>
const files=document.getElementById('files'), send=document.getElementById('send'), finish=document.getElementById('finish'), log=document.getElementById('log'), bar=document.getElementById('progress');
const base=location.pathname;
const byId=id=>document.getElementById(id);
const filemode=byId('filemode'), foldermode=byId('foldermode'), filepanel=byId('filepanel'), folderpanel=byId('folderpanel'), up=byId('up'), folders=byId('folders'), preview=byId('preview'), found=byId('found'), folderimport=byId('folderimport');
let current='', verifiedPath=null, working=false;
function setBusy(v){
 working=v;
 for(const control of [filemode,foldermode,send,finish,files,up,preview,folderimport,...folders.querySelectorAll('button')])control.disabled=v;
 if(!v){up.disabled=!current;preview.disabled=!current;folderimport.disabled=verifiedPath!==current||!current;}
}
async function request(action,path,post=false){
 const url=base+'/'+action+(post?'':'?path='+encodeURIComponent(path));
 const response=await fetch(url,post?{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({path})}:{cache:'no-store'});
 const result=await response.json();
 if(!response.ok)throw new Error(result.error||'操作失败');
 return result;
}
function invalidate(){verifiedPath=null;found.hidden=true;folderimport.disabled=true;}
async function browse(path){
 if(working)return;
 invalidate();setBusy(true);
 try{
  const data=await request('folders',path);
  current=data.path;byId('path').textContent='内部存储 / '+current;
  folders.replaceChildren();
  for(const name of data.folders){
   const button=document.createElement('button');button.textContent='📁 '+name;
   button.onclick=()=>browse(current?current+'/'+name:name);folders.appendChild(button);
  }
  if(!data.folders.length)folders.textContent='此目录没有可显示的子文件夹。';
  log.textContent=data.truncated?'文件夹列表过多，请尝试自动搜索或手动路径。':'进入目标文件夹，然后点击检查。';
 }catch(e){log.textContent=e.message+'。请返回 Termux 授权存储，或改用选择文件。';folders.replaceChildren();}
 finally{setBusy(false);}
}
filemode.onclick=()=>{folderpanel.hidden=true;filepanel.hidden=false;filemode.setAttribute('aria-pressed','true');foldermode.setAttribute('aria-pressed','false');};
foldermode.onclick=()=>{filepanel.hidden=true;folderpanel.hidden=false;filemode.setAttribute('aria-pressed','false');foldermode.setAttribute('aria-pressed','true');browse('');};
up.onclick=()=>browse(current.split('/').slice(0,-1).join('/'));
preview.onclick=async()=>{invalidate();setBusy(true);try{
 const data=await request('folder-preview',current);
 found.hidden=false;found.textContent=data.files.length?data.files.join('\\n'):'没有匹配的模型文件。';
 if(data.truncated)found.textContent+='\\n搜索达到上限，请选择更具体的子目录。';
 if(data.files.length&&!data.truncated)verifiedPath=current;
 log.textContent='找到 '+data.files.length+' 个候选文件。确认后导入。';
}catch(e){log.textContent=e.message;}finally{setBusy(false);}};
folderimport.onclick=async()=>{if(verifiedPath!==current||!current)return;setBusy(true);log.textContent='正在检查和导入文件夹，请勿关闭 Termux…';bar.removeAttribute('value');
 try{const result=await request('folder-import',current,true);log.textContent=result.message;bar.value=100;}
 catch(e){log.textContent=e.message;bar.value=0;}
 finally{invalidate();setBusy(false);}};

function postFile(file){return new Promise((resolve,reject)=>{
 const xhr=new XMLHttpRequest();xhr.open('POST',base+'/import');
 xhr.setRequestHeader('Content-Type','application/octet-stream');
 xhr.upload.onprogress=e=>{if(e.lengthComputable)bar.value=e.loaded/e.total*100};
 xhr.onload=()=>{if(xhr.status===200)resolve(xhr.responseText);else reject(new Error(xhr.responseText||('HTTP '+xhr.status)))};
 xhr.onerror=()=>reject(new Error('本地连接中断，请返回 Termux 检查。'));
 xhr.send(file);
});}
send.onclick=async()=>{if(!files.files.length){log.textContent='请先选择文件。';return;}
 setBusy(true);log.textContent='';
 for(const file of Array.from(files.files)){bar.value=0;log.textContent+='正在导入 '+file.name+'…\\n';
  try{const result=await postFile(file);log.textContent+=result+'\\n';}
  catch(e){log.textContent+='未完成：'+e.message+'\\n';}}
 setBusy(false);
};
finish.onclick=async()=>{finish.disabled=send.disabled=true;try{
 const response=await fetch(base+'/finish',{method:'POST',body:''});
 if(!response.ok)throw new Error('本地连接已关闭');
 log.textContent+='\\n导入结束，请返回 Termux。';
}catch(e){log.textContent+='\\n请返回 Termux。';}};
</script></main></html>'''

def browser_import(folder):
    from http.server import HTTPServer,BaseHTTPRequestHandler
    from urllib.parse import urlsplit,parse_qs
    import secrets
    token='/'+secrets.token_urlsafe(24)
    finished=False
    accepted=0
    deadline=time.monotonic()+600
    class Handler(BaseHTTPRequestHandler):
        def setup(self):
            super().setup()
            self.connection.settimeout(120)
        def log_message(self,*args):
            pass
        def reply(self,status,body,kind='text/plain; charset=utf-8'):
            data=body.encode('utf-8')
            self.send_response(status)
            self.send_header('Content-Type',kind)
            self.send_header('Content-Length',str(len(data)))
            self.send_header('Cache-Control','no-store')
            self.send_header('X-Content-Type-Options','nosniff')
            self.send_header('Referrer-Policy','no-referrer')
            self.send_header('Content-Security-Policy',"default-src 'none'; script-src 'unsafe-inline'; style-src 'unsafe-inline'; connect-src 'self'; form-action 'none'; frame-ancestors 'none'; base-uri 'none'")
            self.end_headers()
            self.wfile.write(data)
        def allowed(self):
            host='127.0.0.1:'+str(self.server.server_port)
            return self.headers.get('Host')==host and self.headers.get('Origin') in (None,'http://'+host)
        def json_reply(self,status,data):
            self.reply(status,json.dumps(data,ensure_ascii=False),'application/json; charset=utf-8')
        def do_GET(self):
            nonlocal deadline
            if not self.allowed():
                self.reply(404,'Not found')
                return
            url=urlsplit(self.path)
            if url.path==token:
                self.reply(200,PICKER_HTML,'text/html; charset=utf-8')
                return
            if url.path not in (token+'/folders',token+'/folder-preview'):
                self.reply(404,'Not found')
                return
            relative=parse_qs(url.query,keep_blank_values=True).get('path',[''])[0]
            try:
                if url.path==token+'/folders':
                    data=public_folder_list(relative)
                else:
                    paths,truncated=folder_model_sources(relative)
                    root=public_folder(relative)
                    data={'files':[str(p.relative_to(root)) for p in paths],'truncated':truncated}
                self.json_reply(200,data)
            except (OSError,ValueError,RuntimeError):
                self.json_reply(400,{'error':'无法读取此目录，请检查共享存储权限或选择具体下载文件夹'})
            finally:
                deadline=time.monotonic()+600
        def do_POST(self):
            nonlocal finished,accepted,deadline
            if not self.allowed() or self.path not in (token+'/import',token+'/finish',token+'/folder-import'):
                self.reply(403,'拒绝非本地或无效会话请求')
                return
            if self.path==token+'/finish':
                finished=True
                self.reply(200,'完成')
                return
            if self.path==token+'/folder-import':
                try:
                    length=self.headers.get('Content-Length','')
                    if self.headers.get('Transfer-Encoding') or not re.fullmatch(r'[0-9]{1,5}',length) or not 0<int(length)<=16384:
                        raise ValueError('无效请求')
                    request=json.loads(self.rfile.read(int(length)))
                    if not isinstance(request,dict):
                        raise ValueError('无效请求')
                    require_idle()
                    paths,truncated=folder_model_sources(request.get('path'))
                    if truncated:
                        raise ValueError('搜索范围过大，请进入更具体的文件夹')
                    count=0
                    failed=0
                    for p in paths:
                        try:
                            n=import_model_source(p,folder)
                            count+=n
                            failed+=int(not n)
                        except (OSError,ValueError,zipfile.BadZipFile,RuntimeError) as exc:
                            failed+=1
                            print('跳过',p.name,exc)
                    accepted+=count
                    self.json_reply(200,{'message':f'导入结束：{count} 个模型条目已验证或已安装，{failed} 个文件未导入。'})
                except (OSError,ValueError,RuntimeError) as exc:
                    self.json_reply(400,{'error':'文件夹导入失败：请检查目录、权限、剩余空间或 AI 状态。'})
                finally:
                    deadline=time.monotonic()+600
                return
            length=self.headers.get('Content-Length','')
            if self.headers.get('Transfer-Encoding') or not re.fullmatch(r'[0-9]{1,10}',length) or not 0<int(length)<=2*1024**3:
                self.reply(400,'文件大小无效或超过 2 GiB')
                return
            size=int(length)
            if shutil.disk_usage(folder).free < size+128*1024**2:
                self.reply(507,'手机剩余空间不足，请清理空间')
                return
            fd,tmp=tempfile.mkstemp(prefix='.picker-',dir=folder)
            p=Path(tmp)
            try:
                require_idle()
                with os.fdopen(fd,'wb') as out:
                    fd=None
                    remaining=size
                    while remaining:
                        chunk=self.rfile.read(min(1024*1024,remaining))
                        if not chunk:
                            raise ValueError('文件传输未完成')
                        out.write(chunk)
                        remaining-=len(chunk)
                count=import_model_source(p,folder,picked=True)
                accepted+=count
                self.reply(200 if count else 422,f'{count} 个模型已验证或已安装。' if count else '未找到哈希匹配的模型，请检查版本和文件。')
            except (OSError,ValueError,zipfile.BadZipFile,RuntimeError) as exc:
                print('本地导入失败：',exc)
                try:
                    self.reply(400,'导入失败，请检查 Termux 日志、文件或可用空间。')
                except OSError:
                    pass
            finally:
                if fd is not None:
                    os.close(fd)
                p.unlink(missing_ok=True)
                deadline=time.monotonic()+600
    with HTTPServer(('127.0.0.1',0),Handler) as server:
        server.timeout=1
        url=f'http://127.0.0.1:{server.server_port}{token}'
        print('本机导入页面（仅在本次操作期间有效）：',url,flush=True)
        print('浏览器选择文件后点击开始导入；结束后点击完成，或回到 Termux 按 Ctrl+C。',flush=True)
        opener=shutil.which('termux-open-url')
        if opener:
            try:
                subprocess.run([opener,url],check=False,timeout=10)
            except (OSError,subprocess.TimeoutExpired):
                pass
        try:
            while not finished and time.monotonic()<deadline:
                server.handle_request()
        except KeyboardInterrupt:
            print('\n本地文件选择已关闭。')
    print(f'本机导入页面已关闭：{accepted} 个模型条目已验证或已安装。')

def import_models():
    require_idle()
    folder=model_folder()
    print('网盘链接及说明：https://github.com/lib935059-create/SpireBox#离线模型下载专区')
    print('自动搜索 Download、夸克、百度网盘等公共下载目录及子目录。')
    print('原始 .pt 或 ZIP 无需解压；仅导入 SHA-256 匹配的模型，不执行包内代码。')
    print('1. 打开本地导入页面（选文件 / 文件夹）')
    print('2. 自动搜索常见下载目录')
    print('3. 手动输入本地路径')
    print('0. 返回')
    mode=input('请选择 [0-3]：').strip()
    if mode=='1':
        browser_import(folder)
        return
    if mode=='2':
        files=choose_model_sources()
    elif mode=='3':
        raw=input('请输入本地文件或目录完整路径：').strip()
        if not raw:
            return
        if len(raw)>=2 and raw[0]==raw[-1] and raw[0] in ('"',"'"):
            raw=raw[1:-1]
        files=choose_model_sources(raw)
    else:
        return
    if files is None:
        browser_import(folder)
        return
    accepted=0
    for p in files:
        try:
            accepted+=import_model_source(p,folder)
        except (OSError,ValueError,zipfile.BadZipFile,RuntimeError) as exc:
            print(f'跳过 {p.name}：{exc}')
    print(f'完成：{accepted} 个模型条目已验证或已安装。')
    if not accepted:
        print('未找到可用模型。请确认文件名、版本和完整性；不支持 RAR/7z。')

def mod_download():
    folder = HOME / 'storage/downloads'
    if not folder.is_dir() or not os.access(folder, os.W_OK):
        folder = STATE
        print('未取得 Download 目录权限，暂存于工具箱目录。')
    dest = folder / MOD_NAME
    part = folder / (MOD_NAME + '.part')
    subprocess.run(['curl','-fL','--retry','3','--connect-timeout','20',MOD_URL,'-o',str(part)],check=True)
    with zipfile.ZipFile(part) as z:
        if not z.namelist() or z.testzip() is not None:
            raise ValueError('MOD ZIP 检查失败。')
    part.replace(dest)
    print(f'MOD ZIP 已下载：{dest}（ZIP CRC 检查，非官方哈希认证）')
    print('请在启动器手动导入并启用 MOD，切换键鼠模式。')
    if folder == STATE:
        print('授权 termux-setup-storage 后可复制到 ~/storage/downloads/，或浏览器直接下载：')
        print(MOD_URL)

def install_project():
    require_idle()
    server = ROOT / 'server/advisor_server.py'
    if ROOT.exists():
        if not server.is_file() or not (ROOT / 'vocab').is_dir():
            raise ValueError('已有项目目录不完整；为保护旧文件，不自动覆盖。')
        print('复用已有项目，不执行 git reset / pull。')
        tag = subprocess.run(['git','-C',str(ROOT),'describe','--tags','--exact-match'],capture_output=True,text=True)
        if tag.stdout.strip() != current_bundle()['advisor']:
            print('现有源码不是可确认的目标标签；请自行确认兼容性。')
    else:
        tmp = HOME / ('.spire-clone-' + str(time.time_ns()))
        try:
            subprocess.run(['git','clone','--depth','1','--branch',current_bundle()['advisor'],'https://github.com/YuuLuo/spire-advisor.git',str(tmp)],check=True)
            if not (tmp / 'server/advisor_server.py').is_file() or not (tmp / 'vocab').is_dir():
                raise ValueError('源码结构不完整。')
            tmp.rename(ROOT)
        finally:
            if tmp.exists():
                shutil.rmtree(tmp)
    subprocess.run([sys.executable,'-B','server/advisor_server.py','--help'],cwd=ROOT,check=True,timeout=60)
    print('基础运行环境安装完成。请选择 2、3 或 4 安装模型，11 下载 MOD。')

def doctor():
    print('架构:', os.uname().machine, 'Python:', sys.version.split()[0])
    print('HOME 可用空间: %.2f GiB' % (shutil.disk_usage(HOME).free/2**30))
    for cmd in ('git','curl','pkg'):
        print(cmd, shutil.which(cmd) or '未找到')
    print('PyTorch / NumPy 运算测试（临时进程，可能短暂占用内存）')
    if busy():
        print('AI 已运行，为避免额外内存占用，请先停止再做运算测试。')
    else:
        subprocess.run([sys.executable,'-c','import pyexpat,torch,numpy; print(pyexpat.EXPAT_VERSION, torch.__version__, numpy.__version__); print(torch.rand(2,3))'])
    status()

def status():
    relays = relay_pids()
    backends = backend_pids(relays)
    if relays:
        print('自动待机 PID:', ', '.join(map(str, relays)))
        print('47800:', '监听中' if listening(47800) else '未监听')
        print('推理进程:', ', '.join(map(str, backends)) if backends else '未检测到（待机或尚未启动）')
    else:
        print('未检测到自动待机服务。')
        if listening(47800):
            print('47800 有其他服务监听，可能是旧版 spire-ai。')
    print('内部端口 47801:', '监听中' if listening(47801) else '未监听')
    count = sum((ROOT / 'models' / n).is_file() and (ROOT / 'models' / n).stat().st_size > 0 for n in MODELS)
    print(f"{current_bundle()['model']} 模型文件：{count}/6（状态页仅计数；安装/下载时校验哈希）")
    if LOG.exists():
        print('\n最近后台日志：')
        with LOG.open('rb') as fp:
            fp.seek(max(0, LOG.stat().st_size - 4096))
            print('\n'.join(fp.read().decode(errors='replace').splitlines()[-10:]))


def memory():
    relays = relay_pids()
    backends = backend_pids(relays)
    if not relays:
        print('未检测到自动待机服务。')
        return
    totals = {'RSS': 0, 'PSS': 0}
    known = {'RSS': 0, 'PSS': 0}
    for pid in relays + backends:
        values = {}
        for filename, key, label in [('status', 'VmRSS:', 'RSS'), ('smaps_rollup', 'Pss:', 'PSS')]:
            try:
                for line in Path(f'/proc/{pid}/{filename}').read_text().splitlines():
                    if line.startswith(key):
                        values[label] = int(line.split()[1])
                        break
            except (OSError, ValueError, IndexError):
                pass
        print(f"{'待机代理' if pid in relays else 'AI 推理'} PID {pid}: " + ', '.join(f'{k} {values[k]/1024:.1f} MiB' if k in values else f'{k} 不可读' for k in totals))
        for k, value in values.items():
            totals[k] += value
            known[k] += 1
    for k in totals:
        if known[k] == len(relays + backends):
            print(f'{k} 合计: {totals[k]/1024:.1f} MiB')
    print('仅统计识别到的 AI 进程；RSS 合计可能重复计算共享内存，PSS 更适合比较。')


AUTO_DIR = HOME / '.spire-toolbox'
AUTO_MODE = AUTO_DIR / 'autostart.mode'
AUTO_BEGIN = '# BEGIN SPIREBOX_AUTOSTART'
AUTO_END = '# END SPIREBOX_AUTOSTART'
AUTO_BLOCK = '''# BEGIN SPIREBOX_AUTOSTART
# Optional SpireBox hook: interactive Bash only, once per shell.
if [ -n "${BASH_VERSION:-}" ] && [ -z "${TMUX:-}" ] && [ -z "${SPIREBOX_SESSION_GUARD:-}" ]; then
    case $- in
        *i*)
            SPIREBOX_SESSION_GUARD=1
            if [ -r "$HOME/.spire-toolbox/autostart.mode" ]; then
                IFS= read -r _spirebox_mode < "$HOME/.spire-toolbox/autostart.mode"
                if [ "$_spirebox_mode" = service ] || [ "$_spirebox_mode" = both ]; then
                    if [ -x "${PREFIX:-}/bin/spire-box" ]; then
                        "$PREFIX/bin/spire-box" --start
                    fi
                fi
                if [ "$_spirebox_mode" = menu ] || [ "$_spirebox_mode" = both ]; then
                    if [ -x "${PREFIX:-}/bin/spire-box" ]; then
                        "$PREFIX/bin/spire-box"
                    fi
                fi
                unset _spirebox_mode
            fi
            ;;
    esac
fi
# END SPIREBOX_AUTOSTART
'''


def strip_auto(data):
    lines = data.splitlines(keepends=True)
    starts = [i for i, line in enumerate(lines) if line.rstrip(b'\r\n') == AUTO_BEGIN.encode()]
    ends = [i for i, line in enumerate(lines) if line.rstrip(b'\r\n') == AUTO_END.encode()]
    if not starts and not ends:
        return data
    if len(starts) != 1 or len(ends) != 1 or starts[0] >= ends[0]:
        raise ValueError('自启标记不完整，为保护原配置已取消操作。')
    return b''.join(lines[:starts[0]] + lines[ends[0]+1:])


def auto_mode():
    try:
        return AUTO_MODE.read_text().strip()
    except FileNotFoundError:
        return 'off'


def set_auto(mode):
    if mode not in ('menu', 'service', 'both', 'off'):
        raise ValueError('无效自启模式')
    AUTO_DIR.mkdir(mode=0o700, exist_ok=True)
    profiles = [HOME / n for n in ('.bash_profile', '.bash_login', '.profile')]
    login = next((p for p in profiles if p.is_file()), profiles[0])
    rc = HOME / '.bashrc'
    targets = [rc, login]
    changes = []
    for p in dict.fromkeys([rc] + profiles):
        if not p.exists() and not (mode != 'off' and p in targets):
            continue
        if p.is_symlink() or (p.exists() and not p.is_file()):
            raise ValueError(f'{p.name} 不是普通文件，未修改配置。')
        before = p.read_bytes() if p.exists() else b''
        after = strip_auto(before)
        if mode != 'off' and p in targets:
            after = AUTO_BLOCK.encode() + after
        if before != after:
            changes.append((p, before, after, p.exists()))
    stamp = str(time.time_ns())
    backups = AUTO_DIR / 'autostart-backups' / stamp
    if changes:
        backups.mkdir(mode=0o700, parents=True)
        for p, before, after, existed in changes:
            if existed:
                (backups / p.name).write_bytes(before)
        print('原配置备份目录:', backups)
    if mode == 'off':
        AUTO_MODE.unlink(missing_ok=True)
    for p, before, after, existed in changes:
        if not after and not existed:
            continue
        tmp = p.with_name(p.name + '.spirebox-' + stamp)
        try:
            with tmp.open('xb') as f:
                f.write(after)
            os.chmod(tmp, (p.stat().st_mode & 0o777) if existed else 0o600)
            os.replace(tmp, p)
        finally:
            tmp.unlink(missing_ok=True)
    if mode != 'off':
        tmp = AUTO_DIR / ('autostart.mode.' + stamp)
        tmp.write_text(mode + '\n')
        os.replace(tmp, AUTO_MODE)
    print('自启设置已保存，下次新建 Termux 终端会话生效。')
    print('本操作不会启动或停止当前 AI 服务，也不会修改酒馆自启标记。')


def autostart():
    names = {'off': '关闭', 'menu': '仅菜单', 'service': '仅 AI 待机', 'both': '菜单 + AI 待机'}
    print('当前自启模式:', names.get(auto_mode(), '未知'))
    print('1. 打开 Termux 自动进入 SpireBox 菜单')
    print('2. 打开 Termux 自动启动 AI 待机（不弹出菜单）')
    print('3. 两者都开启')
    print('4. 关闭 SpireBox 自启')
    print('0. 返回')
    choice = input('请选择 [0-4]：').strip()
    mode = {'1': 'menu', '2': 'service', '3': 'both', '4': 'off'}.get(choice)
    if not mode:
        return
    if mode != 'off' and not (Path(os.environ.get('PREFIX', '/nonexistent')) / 'bin/spire-box').is_file():
        print('未安装 spire-box 命令，无法设置自启。')
        return
    if mode in ('menu', 'both'):
        rc = HOME / '.bashrc'
        if rc.is_file() and b'BEGIN ANGLER_TOOLBOX_AUTOSTART' in rc.read_bytes():
            print('检测到酒馆自启：两套菜单会依次出现，建议已有酒馆的用户选择 2。')
            if input('仍然启用？[y/N] ').strip().lower() != 'y':
                return
    set_auto(mode)


# Version management: upstream discovery is independent of the reviewed catalog.
import json
import re
import tempfile

BOX_VERSION = '1.3.3-beta'
BOX_URL = 'https://raw.githubusercontent.com/lib935059-create/SpireBox/main/'
CATALOG_URL = BOX_URL + 'compatibility.json'
BASELINE = {'schema':1,'game':'v0.114.0','advisor':'v1.7.4','model':'v2.2',
            'mod_file':MOD_NAME,'models':[{'name':n,'sha256':h} for n,h in zip(MODELS,HASHES)]}
ACTIVE_FILE = '.spirebox-bundle.json'
UPDATE_DIR = HOME / '.spire-toolbox' / 'update-backups'
AUTO_CHECK = HOME / '.spire-toolbox' / 'update-check.enabled'
TAG_RE = re.compile(r'v[0-9]+(?:\.[0-9]+){1,3}\Z')
CHARACTERS = {'IRONCLAD','SILENT','REGENT','NECROBINDER','DEFECT','FOOL'}

def version_key(tag):
    return tuple(int(x) for x in tag.lstrip('v').split('.'))

def validate_bundle(b):
    if not isinstance(b,dict) or b.get('schema') != 1:
        raise ValueError('不支持的兼容清单格式。')
    for k in ('game','advisor','model'):
        if not isinstance(b.get(k),str) or not TAG_RE.fullmatch(b[k]):
            raise ValueError('清单版本格式错误：'+k)
    if b.get('mod_file') != f"SpireAdvisor-{b['advisor']}-STS2-{b['game']}.zip":
        raise ValueError('MOD 文件名与目标版本不匹配。')
    rows = b.get('models')
    if not isinstance(rows,list) or len(rows)!=6 or any(not isinstance(x,dict) for x in rows):
        raise ValueError('清单必须列出六角色模型及哈希。')
    seen = set()
    for row in rows:
        n,h = row.get('name'),row.get('sha256')
        if not isinstance(n,str) or not re.fullmatch(r'[A-Z]+-[A-Za-z0-9.-]+\.pt',n) or not isinstance(h,str) or not re.fullmatch(r'[a-f0-9]{64}',h):
            raise ValueError('模型文件名或 SHA-256 格式错误。')
        ch = n.split('-',1)[0]
        if ch not in CHARACTERS or ch in seen:
            raise ValueError('角色重复或未知。')
        seen.add(ch)
    return b

def current_bundle(root=ROOT):
    p = root / ACTIVE_FILE
    return validate_bundle(json.loads(p.read_text())) if p.is_file() else BASELINE

def select_bundle(b):
    global MODELS,HASHES,BASE,MOD_NAME,MOD_URL
    MODELS = tuple(x['name'] for x in b['models'])
    HASHES = tuple(x['sha256'] for x in b['models'])
    BASE = 'https://github.com/YuuLuo/spirenet/releases/download/'+b['model']+'/'
    MOD_NAME = b['mod_file']
    MOD_URL = 'https://github.com/YuuLuo/spire-advisor/releases/download/'+b['advisor']+'/'+MOD_NAME

def remote_json(url, timeout=12):
    res = subprocess.run(['curl','-fsSL','--connect-timeout','5','--max-time',str(timeout),url],
                         capture_output=True,check=True)
    return json.loads(res.stdout)

def reviewed_catalog():
    data = remote_json(CATALOG_URL)
    if not isinstance(data,dict) or data.get('schema')!=1 or not isinstance(data.get('bundles'),list):
        raise ValueError('远程兼容清单格式不正确。')
    return [validate_bundle(b) for b in data['bundles']]

def release_tag(project, timeout=7):
    try:
        data=remote_json('https://api.github.com/repos/YuuLuo/'+project+'/releases/latest',timeout)
        return data.get('tag_name','未知') if isinstance(data,dict) else '未知'
    except (OSError,ValueError,subprocess.CalledProcessError):
        return '查询失败（网络或 API 限制）'

def check_updates(quiet=False):
    active=current_bundle()
    print(f"当前组合：游戏 {active['game']} / MOD {active['advisor']} / 模型 {active['model']}")
    for key,project in [('advisor','spire-advisor'),('model','spirenet')]:
        tag=release_tag(project,4 if quiet else 10)
        newer = isinstance(tag,str) and TAG_RE.fullmatch(tag) and version_key(tag)>version_key(active[key])
        print(f'{project}: {tag}'+('（发现新版，需核对兼容清单）' if newer else ''))
    if quiet:
        return
    catalog=reviewed_catalog()
    try:
        res = subprocess.run(['curl','-fsSL','--connect-timeout','5','--max-time','10',BOX_URL+'spire-box.sh'],capture_output=True,check=True)
        launcher=Path(os.environ['PREFIX'])/'bin/spire-box'
        remote=re.search(rb"(?m)^BOX_VERSION = '([^']+)'",res.stdout)
        label=remote.group(1).decode() if remote else '未标注版本'
        different=not launcher.is_file() or launcher.read_bytes()!=res.stdout
        print(f'SpireBox: 本地 {BOX_VERSION} / 仓库 {label}'+('（仓库内容有变化，选 17）' if different else '（一致）'))
    except (OSError,ValueError,subprocess.CalledProcessError):
        print('SpireBox 自身版本查询失败。')
    print('已登记兼容组合：')
    for b in catalog:
        print(f"  游戏 {b['game']} / MOD {b['advisor']} / 模型 {b['model']}")
    print('未登记的新版本仅提示；选择 16 安装已登记组合，避免协议或词表错配。')

def fetch_asset(url, dest):
    part=dest.with_name(dest.name+'.part')
    subprocess.run(['curl','-fL','--retry','3','--connect-timeout','20',url,'-o',str(part)],check=True)
    return part

def export_mod(root,b):
    archive=root / '.spirebox-mod.zip'
    folder=HOME/'storage/downloads'
    if not folder.is_dir() or not os.access(folder,os.W_OK):
        folder=STATE
    dest=folder/b['mod_file']
    part=dest.with_name(dest.name+'.part')
    shutil.copyfile(archive,part)
    part.replace(dest)
    print('请手动导入对应 MOD（旧 MOD 先禁用）：',dest)
    if folder==STATE:
        print('如需导入，请授权 termux-setup-storage 后复制到 Download。')

def bundle_update():
    require_idle()
    catalog=reviewed_catalog()
    game=input('请输入启动器中实际游戏版本（如 v0.114.0）：').strip()
    if not game.startswith('v'):
        game='v'+game
    matches=[b for b in catalog if b['game']==game]
    if not matches:
        print('没有登记该游戏版本的兼容组合；保留现有环境。')
        return
    matches.sort(key=lambda b:(version_key(b['advisor']),version_key(b['model'])),reverse=True)
    b=matches[0]
    print(f"目标：游戏 {b['game']} / MOD {b['advisor']} / 模型 {b['model']}")
    if ROOT.exists() and b==current_bundle():
        print('已是该组合；如需修复权重选 3，下载 MOD 选 11。')
        return
    installed={n.split('-',1)[0] for n in MODELS if (ROOT/'models'/n).is_file()}
    if not installed:
        installed={n.split('-',1)[0] for n in selected_models()}
    if not installed:
        return
    print('将更新已选择的角色：'+', '.join(sorted(installed)))
    print('请完全退出游戏。将创建独立新目录并保留旧版，需额外存储空间。')
    if input('确认成套下载更新？[y/N] ').strip().lower()!='y':
        return
    UPDATE_DIR.mkdir(parents=True,exist_ok=True)
    stamp=str(time.time_ns())
    stage=HOME/('.spire-update-'+stamp)
    backup=UPDATE_DIR/('bundle-'+stamp)
    try:
        subprocess.run(['git','clone','--depth','1','--branch',b['advisor'],'https://github.com/YuuLuo/spire-advisor.git',str(stage)],check=True)
        if not (stage/'server/advisor_server.py').is_file() or not (stage/'vocab').is_dir():
            raise ValueError('新版源码结构变化，未启用。')
        (stage/'models').mkdir(exist_ok=True)
        for row in b['models']:
            n,h=row['name'],row['sha256']
            if n.split('-',1)[0] not in installed:
                continue
            dest=stage/'models'/n
            old=ROOT/'models'/n
            if old.is_file() and sha256(old)==h:
                shutil.copy2(old,dest)
            else:
                model_download('https://github.com/YuuLuo/spirenet/releases/download/'+b['model']+'/'+n,dest,h)
            if sha256(dest)!=h:
                raise ValueError('模型校验失败：'+n)
        archive=stage/'.spirebox-mod.zip'
        part=fetch_asset('https://github.com/YuuLuo/spire-advisor/releases/download/'+b['advisor']+'/'+b['mod_file'],archive)
        with zipfile.ZipFile(part) as z:
            if not z.namelist() or z.testzip() is not None:
                raise ValueError('MOD ZIP 完整性检查失败。')
        part.replace(archive)
        subprocess.run([sys.executable,'-B','server/advisor_server.py','--help'],cwd=stage,check=True,timeout=60)
        (stage/ACTIVE_FILE).write_text(json.dumps(b,ensure_ascii=False,indent=2))
        require_idle()
        had_root=ROOT.exists()
        if had_root:
            ROOT.rename(backup)
        try:
            stage.rename(ROOT)
        except BaseException:
            if had_root and not ROOT.exists():
                backup.rename(ROOT)
            raise
        select_bundle(b)
        print('服务端及模型已切换，尚需游戏实测。旧目录备份：',backup if had_root else '无')
        export_mod(ROOT,b)
    finally:
        if stage.exists():
            shutil.rmtree(stage)

def validate_launcher(path):
    src=path.read_text()
    if '# SPIRE_ANDROID_TOOLBOX_V1' not in src or not src.startswith('#!'):
        raise ValueError('不是有效 SpireBox 脚本。')
    subprocess.run(['bash','-n',str(path)],check=True)
    for marker in ('SPIRE_MANAGER_EOF','SPIRE_RELAY_EOF'):
        matches=re.findall(r"<<'"+marker+r"'\n(.*?)\n"+marker+r"(?:\n|$)",src,re.S)
        if len(matches)!=1:
            raise ValueError('脚本内嵌组件格式异常：'+marker)
        compile(matches[0],marker,'exec')
    return src

def toolbox_update():
    require_idle()
    launcher=Path(os.environ['PREFIX'])/'bin/spire-box'
    if not launcher.is_file():
        raise ValueError('未安装 spire-box 命令。')
    validate_launcher(launcher)
    UPDATE_DIR.mkdir(parents=True,exist_ok=True)
    with tempfile.TemporaryDirectory(dir=HOME,prefix='.spire-self-') as tmp:
        candidate=Path(tmp)/'spire-box'
        fetch_asset(BOX_URL+'spire-box.sh',candidate).replace(candidate)
        src=validate_launcher(candidate)
        if src==launcher.read_text():
            print('工具箱已是仓库当前版本。')
            return
        if input('已下载并通过语法检查，确认更新工具箱？[y/N] ').strip().lower()!='y':
            return
        backup=UPDATE_DIR/('toolbox-'+str(time.time_ns())+'.sh')
        shutil.copy2(launcher,backup)
        replace_launcher(candidate,launcher)
        print('更新完成，退出当前菜单后输入 spire-box 使用新版。备份：',backup)

def replace_launcher(source,launcher):
    fd,tmp=tempfile.mkstemp(prefix='.spire-box-',dir=launcher.parent)
    try:
        with os.fdopen(fd,'wb') as out:
            out.write(source.read_bytes())
        os.chmod(tmp,0o700)
        os.replace(tmp,launcher)
    finally:
        if os.path.exists(tmp):
            os.unlink(tmp)

def rollback_update():
    require_idle()
    kind=input('1. 回退服务端和模型  2. 回退工具箱  0. 取消：').strip()
    if kind not in ('1','2'):
        return
    if not UPDATE_DIR.is_dir():
        print('没有可用版本备份。')
        return
    paths=sorted(UPDATE_DIR.glob('bundle-*' if kind=='1' else 'toolbox-*.sh'),reverse=True)
    paths=[p for p in paths if not p.is_symlink() and (p.is_dir() if kind=='1' else p.is_file())]
    if not paths:
        print('没有可用版本备份。')
        return
    for i,p in enumerate(paths,1):
        print(f'{i}. {p.name}')
    n=input('选择备份编号（回车取消）：').strip()
    if not n.isdecimal() or not 1<=int(n)<=len(paths):
        return
    p=paths[int(n)-1]
    if input('确认回退？当前版本也会备份。[y/N] ').strip().lower()!='y':
        return
    stamp=str(time.time_ns())
    if kind=='2':
        launcher=Path(os.environ['PREFIX'])/'bin/spire-box'
        validate_launcher(p)
        if launcher.is_file():
            shutil.copy2(launcher,UPDATE_DIR/('toolbox-'+stamp+'.sh'))
        replace_launcher(p,launcher)
        print('已回退工具箱，退出后重新输入 spire-box。')
        return
    b=current_bundle(p)
    if not (p/'server/advisor_server.py').is_file() or not (p/'vocab').is_dir():
        raise ValueError('备份目录不完整。')
    dest=UPDATE_DIR/('bundle-'+stamp)
    had_root=ROOT.exists()
    if had_root:
        ROOT.rename(dest)
    try:
        p.rename(ROOT)
    except BaseException:
        if had_root and not ROOT.exists():
            dest.rename(ROOT)
        raise
    select_bundle(b)
    print(f"已回退至 {b['advisor']} / {b['model']}；请同步恢复游戏 MOD。")
    if (ROOT/'.spirebox-mod.zip').is_file():
        export_mod(ROOT,b)
    else:
        print('对应 MOD 下载：',MOD_URL)

def update_settings():
    print('打开工具箱自动检查更新：','开启' if AUTO_CHECK.is_file() else '关闭')
    n=input('1. 开启  2. 关闭  0. 返回：').strip()
    if n=='1':
        AUTO_CHECK.touch()
        print('开启：每次进入交互菜单检查上游版本；不自动覆盖。')
    elif n=='2':
        AUTO_CHECK.unlink(missing_ok=True)
        print('已关闭自动检查。')

def safe_local_path(path):
    # Never traverse a symlink from HOME when cleaning user data.
    try:
        rel=path.relative_to(HOME)
    except ValueError:
        return False
    if not rel.parts or '..' in rel.parts:
        return False
    p=HOME
    for component in rel.parts:
        p=p/component
        if p.is_symlink():
            return False
    return True

def known_weight(name):
    return bool(re.fullmatch(r'(?:IRONCLAD|SILENT|REGENT|NECROBINDER|DEFECT|FOOL)-[A-Za-z0-9.-]+\.pt(?:\.bad-[0-9]+|\.part)?',name))

def cleanup_candidates(folder, predicate):
    if not safe_local_path(folder) or not folder.is_dir():
        return []
    return sorted(p for p in folder.iterdir() if predicate(p.name) and not p.is_symlink() and p.is_file())

def historic_models():
    folders=[]
    for base in sorted(HOME.glob('spire-models-backup*')):
        if re.fullmatch(r'spire-models-backup(?:-[0-9]+)?',base.name):
            folders.append(base)
    for base in sorted(HOME.glob('spire-old-*')):
        if re.fullmatch(r'spire-old-[0-9]{8}-[0-9]{6}',base.name):
            folders.append(base/'spire-advisor/models')
    if safe_local_path(UPDATE_DIR) and UPDATE_DIR.is_dir():
        for base in sorted(UPDATE_DIR.glob('bundle-*')):
            if re.fullmatch(r'bundle-[0-9]+',base.name):
                folders.append(base/'models')
    paths=[]
    for folder in folders:
        paths.extend(cleanup_candidates(folder,known_weight))
    paths.extend(cleanup_candidates(ROOT/'models',lambda n:known_weight(n) and '.pt.bad-' in n))
    return sorted(set(paths))

def confirm_delete(paths):
    paths=sorted(set(paths))
    if not paths:
        print('没有符合条件的文件。')
        return False
    total=0
    print('以下文件将被永久删除：')
    for p in paths:
        size=p.stat().st_size
        total+=size
        print(f'  {p.relative_to(HOME)}  ({size/2**20:.1f} MiB)')
    print(f'共 {len(paths)} 个文件，文件大小合计约 {total/2**20:.1f} MiB。实际释放空间可能不同。')
    if input('确认选择？[y/N] ').strip().lower()!='y':
        print('已取消。')
        return False
    if input('再次确认，请输入 DELETE（大写）：').strip()!='DELETE':
        print('已取消。')
        return False
    require_idle()
    for p in paths:
        if not safe_local_path(p) or not p.is_file():
            raise ValueError('文件状态发生变化，停止清理：'+str(p))
    for p in paths:
        p.unlink()
    print(f'已删除 {len(paths)} 个文件。')
    return True

def owned_launcher(path):
    if path.is_symlink() or not path.is_file():
        return False
    with path.open('rb') as f:
        return f.readline().startswith(b'#!') and f.readline().rstrip()==b'# SPIRE_ANDROID_TOOLBOX_V1 - independent community helper'

def tree_size(root):
    total=0
    for directory,dirs,files in os.walk(root,followlinks=False):
        for name in files:
            p=Path(directory)/name
            if not p.is_symlink() and p.is_file():
                total+=p.stat().st_size
    return total

def uninstall_box():
    require_idle()
    if not safe_local_path(ROOT) or not safe_local_path(AUTO_DIR) or not safe_local_path(STATE):
        raise ValueError('目录经过符号链接，拒绝卸载；请手动检查。')
    launcher=Path(os.environ['PREFIX'])/'bin/spire-box'
    if launcher.exists() and not owned_launcher(launcher):
        raise ValueError('spire-box 命令不是可识别的本工具箱，拒绝删除。')
    if ROOT.exists():
        if not ROOT.is_dir() or not (ROOT/'server/advisor_server.py').is_file() or not (ROOT/'vocab').is_dir():
            raise ValueError('服务端目录结构无法识别，拒绝递归删除；请手动检查。')
        origin=subprocess.run(['git','-C',str(ROOT),'remote','get-url','origin'],capture_output=True,text=True)
        if origin.returncode or origin.stdout.strip().rstrip('/') not in ('https://github.com/YuuLuo/spire-advisor.git','https://github.com/YuuLuo/spire-advisor'):
            raise ValueError('无法验证服务端 Git 来源，拒绝递归删除；可先使用模型删除功能。')
    files=[]
    for p in (HOME/'spire-box.sh',):
        if safe_local_path(p) and owned_launcher(p):
            files.append(p)
    if safe_local_path(IDLE) and IDLE.is_file():
        with IDLE.open('rb') as f:
            f.readline()
            if f.readline().startswith(b'"""Local, on-demand SpireAdvisor TCP relay.'):
                files.append(IDLE)
            else:
                print('保留无法确认归属的旧待机脚本：',IDLE)
    for p in (AUTO_DIR/'manager.py',AUTO_CHECK,STATE/'relay.pid',STATE/'relay.log',STATE/'relay.previous.log'):
        if safe_local_path(p) and p.is_file():
            files.append(p)
    print('将永久卸载当前 SpireBox 及其服务端/模型。')
    print('使用同一 AI 服务的旧工具箱或酒馆 AI 扩展也将无法启动该服务。')
    total=sum(p.stat().st_size for p in files)
    if launcher.is_file():
        files.append(launcher)
        total+=launcher.stat().st_size
    if ROOT.is_dir():
        total+=tree_size(ROOT)
        print('  整个服务端目录：',ROOT)
    for p in files:
        print('  文件：',p)
    print(f'文件大小合计约 {total/2**20:.1f} MiB。')
    print('只移除本工具箱自启标记；保留酒馆、共享 Python/PyTorch、游戏 MOD、Download 和历史备份。')
    print('如已安装双工具箱切换器，其菜单仍保留；可自行关闭或重新安装 SpireBox。')
    if input('确认卸载？[y/N] ').strip().lower()!='y' or input('再次确认，输入 UNINSTALL（大写）：').strip()!='UNINSTALL':
        print('已取消。')
        return
    require_idle()
    set_auto('off')
    if ROOT.is_dir():
        shutil.rmtree(ROOT)
    for p in files:
        p.unlink(missing_ok=True)
    print('已卸载当前工具箱及服务端；历史备份和其他项目未删除。')
    print('如需再次安装，请从 GitHub 获取脚本。')
    sys.exit(20)

def cleanup_menu():
    print('【卸载与清理管理】')
    print('1. 删除指定角色模型')
    print('2. 删除全部六角色模型')
    print('3. 清理未完成的模型下载文件')
    print('4. 清理历史模型备份（影响对应备份的回退）')
    print('5. 卸载 SpireBox 及 AI 服务端')
    print('0. 返回主菜单')
    choice=input('请选择 [0-5]：').strip()
    if choice not in ('1','2','3','4','5'):
        return
    require_idle()
    folder=ROOT/'models'
    if choice=='1':
        names=selected_models()
        if names:
            confirm_delete(cleanup_candidates(folder,lambda n:n in names))
    elif choice=='2':
        confirm_delete(cleanup_candidates(folder,lambda n:n in MODELS))
    elif choice=='3':
        confirm_delete(cleanup_candidates(folder,lambda n:known_weight(n) and n.endswith('.pt.part')))
    elif choice=='4':
        print('仅清理已识别的历史角色权重和坏文件备份；保留目录、配置与源码。')
        print('清理后旧环境回退可能需要重新下载模型。')
        confirm_delete(historic_models())
    else:
        uninstall_box()

select_bundle(current_bundle())

if __name__ == '__main__':
    actions = {'start': start, 'stop': stop, 'download': download, 'download-custom': lambda: download(True), 'import-models': import_models, 'model-status': model_status, 'model-verify': lambda: model_status(True), 'status': status, 'memory': memory, 'install': install_project, 'mod': mod_download, 'doctor': doctor, 'autostart': autostart, 'updates': check_updates, 'quick-check': lambda: check_updates(True), 'bundle-update': bundle_update, 'self-update': toolbox_update, 'rollback': rollback_update, 'update-settings': update_settings, 'cleanup': cleanup_menu}
    if len(sys.argv) != 2 or sys.argv[1] not in actions:
        sys.exit('用法: start / stop / download / status / memory')
    try:
        with (STATE / 'control.lock').open('a') as lock:
            fcntl.flock(lock, fcntl.LOCK_EX | fcntl.LOCK_NB)
            actions[sys.argv[1]]()
    except BlockingIOError:
        print('另一个 AI 管理操作正在执行。')
        sys.exit(1)
    except (OSError, ValueError, subprocess.CalledProcessError, subprocess.TimeoutExpired, zipfile.BadZipFile) as exc:
        print(f'操作失败: {exc}')
        sys.exit(1)
    except KeyboardInterrupt:
        print('\n操作已取消。')

SPIRE_MANAGER_EOF
mv "$BOX/manager.py.tmp.$$" "$BOX/manager.py" || exit 1
if [ ! -e "$HOME/spire_idle.py" ]; then
cat > "$BOX/relay.py.tmp.$$" <<'SPIRE_RELAY_EOF'
#!/usr/bin/env python3
"""Local, on-demand SpireAdvisor TCP relay. No third-party imports."""
import asyncio
import os
import sys
from pathlib import Path

ROOT = Path.home() / 'spire-advisor'
HOST = '127.0.0.1'
PORT, BACKEND = 47800, 47801
IDLE = 60

class Relay:
    def __init__(self, command, idle=IDLE, backend=BACKEND):
        self.command, self.idle, self.backend = command, idle, backend
        self.proc = None
        self.lock = asyncio.Lock()
        self.timer = None
        self.clients = set()
        self.closed = False

    def touch(self):
        if self.closed:
            return
        if self.timer:
            self.timer.cancel()
        self.timer = asyncio.get_running_loop().call_later(self.idle, self.expire)

    def expire(self):
        self.timer = None
        asyncio.create_task(self.sleep())

    async def sleep(self, force=False):
        async with self.lock:
            # A new message may have reset the timer while we waited for the lock.
            if not force and self.timer is not None:
                return
            for writer in tuple(self.clients):
                writer.close()
            p = self.proc
            self.proc = None
            if p and p.returncode is None:
                try:
                    p.terminate()
                except ProcessLookupError:
                    pass
                try:
                    await asyncio.wait_for(p.wait(), 5)
                except asyncio.TimeoutError:
                    p.kill()
                    await p.wait()
                print('[休眠] 推理进程已退出，等待游戏连接', flush=True)

    async def connect_backend(self):
        async with self.lock:
            if self.closed:
                raise OSError('relay closed')
            if self.proc is None or self.proc.returncode is not None:
                print('[唤醒] 正在加载 PyTorch 和模型...', flush=True)
                env = dict(os.environ, OMP_NUM_THREADS='2', OPENBLAS_NUM_THREADS='2')
                # Do not attach to an unrelated process on the private port.
                try:
                    _, w = await asyncio.open_connection(HOST, self.backend)
                except OSError:
                    pass
                else:
                    w.close()
                    await w.wait_closed()
                    raise OSError(f'内部端口 {self.backend} 已被占用')
                self.proc = await asyncio.create_subprocess_exec(*self.command, env=env)
            loop = asyncio.get_running_loop()
            deadline = loop.time() + 15
            while loop.time() < deadline:
                if self.proc.returncode is not None:
                    raise OSError(f'推理进程已退出: {self.proc.returncode}')
                try:
                    pair = await asyncio.open_connection(HOST, self.backend)
                    self.touch()
                    return pair
                except OSError:
                    await asyncio.sleep(0.1)
            raise OSError('推理服务启动超时')

    async def handle(self, reader, writer):
        self.clients.add(writer)
        upstream = None
        tasks = []
        try:
            # A bare TCP probe does not load torch; wait for real client data.
            first = await asyncio.wait_for(reader.read(65536), self.idle)
            if not first:
                return
            self.touch()
            remote, upstream = await self.connect_backend()
            upstream.write(first)
            await upstream.drain()
            async def copy(src, dst):
                while data := await src.read(65536):
                    self.touch()
                    dst.write(data)
                    await dst.drain()
            tasks = [asyncio.create_task(copy(reader, upstream)),
                     asyncio.create_task(copy(remote, writer))]
            await asyncio.wait(tasks, return_when=asyncio.FIRST_COMPLETED)
        except (OSError, asyncio.TimeoutError) as e:
            if str(e):
                print('[连接]', e, flush=True)
        finally:
            for t in tasks:
                t.cancel()
            if tasks:
                await asyncio.gather(*tasks, return_exceptions=True)
            self.clients.discard(writer)
            for w in (writer, upstream):
                if w is not None:
                    w.close()
                    try:
                        await w.wait_closed()
                    except OSError:
                        pass

    async def close(self):
        self.closed = True
        if self.timer:
            self.timer.cancel()
            self.timer = None
        await self.sleep(force=True)

async def main():
    os.chdir(ROOT)
    cmd = [sys.executable, '-B', 'server/advisor_server.py', '--host', HOST,
           '--port', str(BACKEND), '--device', 'cpu', '--models-dir', 'models',
           '--vocab-dir', 'vocab', '--parent-pid', str(os.getpid())]
    relay = Relay(cmd)
    server = await asyncio.start_server(relay.handle, HOST, PORT)
    print(f'[待机] {HOST}:{PORT} | 空闲 {IDLE} 秒自动关闭推理进程', flush=True)
    try:
        async with server:
            await server.serve_forever()
    finally:
        await relay.close()

if __name__ == '__main__':
    try:
        asyncio.run(main())
    except KeyboardInterrupt:
        print('\n已停止自动待机服务')

SPIRE_RELAY_EOF
  mv "$BOX/relay.py.tmp.$$" "$HOME/spire_idle.py" || exit 1
fi
run() {
  if ! command -v python >/dev/null; then echo '请先选择 1 安装环境。'; return 1; fi
  python -B "$BOX/manager.py" "$1"
}
install_env() {
  echo '只安装 Termux 依赖和兼容推理服务端，不下载角色模型或 MOD。'
  echo '建议预留至少 2 GiB。网络需能访问 Termux 软件源和 GitHub。'
  echo '已有酒馆等项目请先备份并关闭正在运行的服务；Termux 软件包升级可能影响其他项目。'
  read -r -p '确认继续？[y/N] ' answer
  case "$answer" in y|Y) ;; *) return 0;; esac
  if command -v python >/dev/null; then
    # Check ports without sending game protocol bytes (won't load torch).
    python -c 'import socket,sys; socks=[socket.socket() for _ in range(2)]; [s.settimeout(.3) for s in socks]; sys.exit(any(s.connect_ex(("127.0.0.1",p))==0 for s,p in zip(socks,(47800,47801))))' || { echo 'AI 端口已占用或检测失败，请先停止服务。'; return 1; }
  fi
  local missing=0 p
  for p in python python-pip git curl python-numpy python-torch; do
    dpkg-query -W -f='${Status}' "$p" 2>/dev/null | grep -q '^install ok installed$' || missing=1
  done
  if [ "$missing" = 0 ] && curl --version >/dev/null 2>&1 && python -c 'import pyexpat,torch,numpy; print(torch.rand(2,3))'; then
    echo '复用已验证的 Python 环境，不更新软件包。'
  else
    if [ "$missing" = 1 ] || ! curl --version >/dev/null 2>&1 || ! python -c 'import pyexpat' >/dev/null 2>&1; then
      echo '需要同步 Termux 软件包版本。请阅读升级清单后确认。'
      echo '若提示配置文件 Y/I/N/O/D/Z，程序正在等待输入，不是卡住。新环境未自定义配置可选 Y；旧环境请先检查差异。'
      apt update && apt full-upgrade && apt install python python-pip git curl python-numpy python-torch || return 1
    fi
    python -m pip install --progress-bar off typing_extensions sympy networkx jinja2 fsspec filelock setuptools || return 1
    python -c 'import pyexpat,torch,numpy; print(torch.__version__); print(torch.rand(2,3))' || return 1
  fi
  curl --version >/dev/null || { echo 'curl 仍无法运行，请查看 README 排障。'; return 1; }
  run install
}
if [ "${1:-}" = --start ]; then
  run start
  exit $?
fi
if [ -f "$BOX/update-check.enabled" ] && command -v python >/dev/null; then
  run quick-check
  read -r -p '按回车进入菜单…' ignored || exit 0
fi
while true; do
  clear 2>/dev/null || true
  printf '\033[1;36m%s\033[0m\n' '══════════════════════════════════' '  ⚔  SpireBox · 安卓 AI 爬塔工具箱' '          v1.3.3 公测版' '══════════════════════════════════'
  printf '%s\n' '初始兼容组合：游戏 v0.114.0 / MOD v1.7.4 / 模型 v2.2' '本地推理 · 空闲 60 秒释放模型 · 非官方' ''
  printf '\033[1;32m%s\033[0m\n' '【 基础安装 】'
  printf '%s\n' ' 1. 一键安装基础运行环境（首次必选）' ' 2. 在线安装全部六角色（完整安装）' ' 3. 在线安装自选角色（按需安装）' ' 4. 网盘离线模型包导入（网速慢时选）' ''
  printf '\033[1;36m%s\033[0m\n' '【 AI 服务 】'
  printf '%s\n' ' 5. 一键启动（后台自动待机）' ' 6. 一键停止' ' 7. 运行状态与日志' ' 8. 查看内存占用' ''
  printf '\033[1;36m%s\033[0m\n' '【 模型与工具 】'
  printf '%s\n' ' 9. 角色安装状态' '10. 模型完整性校验' '11. 单独下载 MOD' '12. 环境诊断' '13. 安装使用教程' '14. 自启动设置' ''
  printf '\033[1;33m%s\033[0m\n' '【 版本管理 】'
  printf '%s\n' '15. 检查上游更新' '16. 成套兼容更新' '17. 更新 SpireBox' '18. 历史版本回退' '19. 自动检查更新设置' '' '【 卸载与清理 】' '20. 卸载与清理管理' '' ' 0. 退出菜单（不停止 AI）' '══════════════════════════════════'
  read -r -p '请输入选项 [0-20]：' n || exit 0
  case "$n" in
    1) install_env;; 2) run download;; 3) run download-custom;; 4) run import-models;; 5) run start;; 6) run stop;; 7) run status;; 8) run memory;; 9) run model-status;; 10) run model-verify;; 11) run mod;; 12) run doctor;; 14) run autostart;; 15) run updates;; 16) run bundle-update;; 17) run self-update;; 18) run rollback;; 19) run update-settings;; 20) run cleanup; code=$?; if [ "$code" = 20 ]; then exit 0; fi;;
    13) printf '%s\n' '首次：先选 1 安装环境，再选 2/3/4 安装模型，然后选 11 下载 MOD。' '网盘下载专区：https://github.com/lib935059-create/SpireBox#离线模型下载专区' '启动器：https://github.com/ModinMobileSTS/Sts2MobileLauncher' 'MOD：https://github.com/YuuLuo/spire-advisor/releases/tag/v1.7.4' '模型：https://github.com/YuuLuo/spirenet/releases/tag/v2.2' '游戏必须使用键鼠模式；先选 5 启动 AI，再开游戏。只玩已安装模型对应的角色。' '后续输入 spire-box 打开菜单，选 5 启动，选 6 停止。' '后台被 Android 清理或手机重启后需重新启动；选 14 可设置新终端自启。' '默认不修改启动配置；不自动申请唤醒锁。' '游戏配置如有需要：127.0.0.1:47800，auto_manage_server=false。' '仅支持合法拥有的游戏；请自行在启动器导入。';;
    0) exit 0;; *) echo '无效选项';;
  esac
  read -r -p '按回车继续…' ignored || exit 0
done
