from pathlib import Path
import json,io,sys,subprocess,tempfile,socket,zipfile,os
sys.path.insert(0,'py')
from pilot import Pilot,identity
from sb_engine import FreshStates
import sts1_socket as wire
def state(a,h):
    return dict(seed=-456,ascension_level=a,selfsts=dict(version=26,final_act=h),floor=17,rng={},**{"class":"IRONCLAD"})
def line(gs):return json.dumps({"in_game":True,"game_state":gs})+"\n"
for a in range(21):
 for h in (True,False):
    g=state(a,h)
    x=FreshStates(io.StringIO(line(g)+line(dict(g,seed=123))),0)
    assert x.readline() and x.ascension==a and x.heart==h and x.expected_seed==-456
    try:x.readline();raise AssertionError()
    except ValueError:pass
for k,v in [('class','SILENT'),('seed',False),('ascension_level',21),('ascension_level',-1),('selfsts',{})]:
 try:identity(dict(state(1,False),**{k:v}));raise AssertionError()
 except ValueError:pass
print("42 difficulty/final-act combinations, changed seed and invalid states PASS")
with tempfile.TemporaryDirectory() as d:
 path=Path(d)/"control"; p=Pilot(path)
 for m in range(3):
    path.write_text(str(m))
    for combat in [True,False]:
        p.observe(dict(g,room_phase="COMBAT" if combat else "COMPLETE",combat_state={}))
        assert p.permits("play 1")==bool(m==2 or combat and m==1)
        assert not p.permits("start ironclad")
    p.observe(dict(g,room_phase="COMBAT",combat_state={},screen_type="CARD_REWARD"))
    assert p.permits("choose 0")==bool(m==2)
 path.unlink()
 assert not p.permits('end') and not p.permits('gold')
 print('mode switch, reward boundary, manual deny PASS')
 apk=zipfile.ZipFile('SpireBox-2.2.0-arm64.apk')
 assert not apk.testzip()
 jar=Path(d)/'mod.jar';jar.write_bytes(apk.read("assets/CommunicationMod-template.jar"))
 payload=zipfile.ZipFile(io.BytesIO(apk.read("assets/sts1live.bin")))
 for f in ['sb_engine.py','pilot.py','sts_bridge/agent.py','sts1_socket.py']:
    assert payload.read(f)==(Path('py')/f).read_bytes()
    compile(payload.read(f),f,'exec')
 subprocess.run(['java','-m','jdk.compiler/com.sun.tools.javac.Main','-source','8','-target','8','-proc:none','-nowarn','-cp',str(jar),'-d',d,'dual/transport-work/tests/HarnessClient.java','PathTest.java'],check=True)
 cp=d+':'+str(jar)
 subprocess.run(['java','-cp',cp,'communicationmod.loopback.PathTest'],check=True)
 token=Path(d)/'token';key=wire.token_file(token)
 with socket.socket() as server:
    server.setsockopt(socket.SOL_SOCKET,socket.SO_REUSEADDR,1)
    server.bind(('127.0.0.1',47801));server.listen();server.settimeout(5)
    proc=subprocess.Popen(['java','-Dspirebox.tokenFile='+str(token),'-cp',cp,'HarnessClient'],stdin=subprocess.PIPE,stdout=subprocess.PIPE)
    with server.accept()[0] as c:
        wire.authenticate(c,bytes.fromhex(key),ascension=0,final_act=False,seed="123")
        c.sendall(b'ready\n')
        assert proc.stdout.readline()==b'ready\n'
        raw=line(state(20,True)).encode();proc.stdin.write(raw);proc.stdin.flush()
        assert c.makefile('rb').readline()==raw
        c.sendall(b'state\n')
        assert proc.stdout.readline()==b'state\n'
        proc.stdin.close();assert proc.wait(5)==0
 print("APK, packaged V6 Java ↔ Python loopback PASS")
subprocess.run(['node','ui-check.js'],check=True)
