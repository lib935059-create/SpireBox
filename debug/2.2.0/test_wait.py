"""Exercise real loopback deadlines with a synthetic model and paired peer."""
import hashlib, hmac, json, os, secrets, socket, sys, tempfile, threading, time, types
from pathlib import Path
from unittest.mock import patch

sys.path.insert(0, 'py')
import sts1_socket as wire

def check():
    delay=float(os.environ.get('SB_TEST_DELAY','0.12'))
    key=secrets.token_bytes(32)
    ready=threading.Event()
    failures=[]
    events=[]
    def receive(event):
        events.append(event)
        if event=='waiting': ready.set()
    def client():
        try:
            if not ready.wait(4):raise RuntimeError('server did not start')
            time.sleep(delay)
            with socket.create_connection(('127.0.0.1', wire.PORT),timeout=3) as s:
                with s.makefile('rb') as r:
                    proto,tag,challenge,level,heart,seed=r.readline().split()
                    assert tag==b'SERVER' and proto==b'SB-STS1/6'
                    nonce=secrets.token_hex(32).encode()
                    payload=b':'.join((challenge,nonce,level,heart,seed))
                    sign=lambda prefix:hmac.new(key,prefix+payload,hashlib.sha256).hexdigest().encode()
                    s.sendall(b'SB-STS1/6 CLIENT '+nonce+b' '+sign(b'client:')+b'\n')
                    assert r.readline()==b'SB-STS1/6 OK '+sign(b'server:')+b'\n'
        except BaseException as exc:
            failures.append(exc)
            # Wake a listener still blocked on accept if the synthetic peer failed.
            for _ in range(5):
                try:socket.create_connection(('127.0.0.1',wire.PORT),timeout=.2).close()
                except OSError:break

    authenticate=wire.authenticate
    def check_auth(conn, *args, **kwargs):
        authenticate(conn, *args, **kwargs)
        assert conn.gettimeout()==120
    def agent_main():
        return 0
    bridge=types.ModuleType('sts_bridge')
    bridge.agent=types.SimpleNamespace(main=agent_main)
    native=types.SimpleNamespace(EnvEpisode=object,EngineEpisode=object)
    with tempfile.TemporaryDirectory() as temp, patch.dict(sys.modules,{'sts_bridge':bridge,'sts_env._native':native}), \
         patch.object(wire,'authenticate',check_auth), patch.object(wire,'validate_job',lambda path:path), \
         patch.object(wire,'PORT',0):
        job=Path(temp)/'job.json'
        job.write_text(json.dumps(dict(ascension=0,final_act=False,seed='TEST')))
        with socket.socket() as tmp:
            tmp.bind(('127.0.0.1',0))
            wire.PORT=tmp.getsockname()[1]
        try:
            wire.serve_once(job,key.hex(),accepted_timeout=.04)
            raise AssertionError('bounded wait did not expire')
        except TimeoutError:pass
        peer=threading.Thread(target=client,daemon=True)
        peer.start()
        before=time.monotonic()
        assert wire.serve_once(job,key.hex(),accepted_timeout=None,status=receive)==0
        peer.join(5)
        assert not peer.is_alive() and not failures,failures
        assert events==['waiting','connected','closed'],events
        assert time.monotonic()-before>=delay
        print('PASS: bounded reconnect timed out, initial connection after',delay,'s, state timeout still 120 s')
if __name__=='__main__':check()
