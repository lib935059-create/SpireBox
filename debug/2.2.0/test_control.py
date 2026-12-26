from pathlib import Path
import tempfile,sys,json,io,subprocess,zipfile
sys.path.insert(0,'py')
from ledger import Ledger
from sb_engine import FreshStates
with tempfile.TemporaryDirectory() as d:
 p=Path(d)/'stats'
 for i in range(32):
  l=Ledger(p,str(i));l.finish('VICTORY' if i%2 else 'DEATH',i%21,True,15,3);l.finish('VICTORY',12,False,16,3)
 l=Ledger(p,'x');l.finish('TRUNCATED',2,False,10,9)
 assert len(l.rows)==30 and sum(a[1] for a in l.rows)==15
 print('Ledger rotation, terminal filter, count once PASS')
 g=dict(seed=20,ascension_level=10,floor=15,rng={},selfsts=dict(version=26,final_act=True),**{'class':'IRONCLAD'})
 line=json.dumps(dict(in_game=True,game_state=g))+'\n'
 x=FreshStates(io.StringIO('SBHUD '+'a'*36+'\n'+line+'SBMODE 2\n'+line+'SBMODE 1\n'+line.replace('"seed": 20','"seed": 32')),0)
 calls=[];x.mode_request=calls.append
 x.readline();x.readline()
 try:x.readline();raise AssertionError()
 except ValueError:pass
 assert calls==[2]
 print('Session bound mode switch and rejected changed seed PASS')
 jar=Path(d)/'mod.jar'
 with zipfile.ZipFile('SpireBox-2.2.1-arm64.apk') as z:
  jar.write_bytes(z.read('assets/CommunicationMod-template.jar'))
  assert z.read('assets/sb_engine.py')==Path('dual/live-apk/assets/sb_engine.py').read_bytes()
  assert '2.2.1-pilot'.encode('utf-16le') in z.read('AndroidManifest.xml')
  dex=z.read('classes.dex')
  for field in (b'sts1-live-v7',b'backgroundGuideSeen',b'SB_STS1_RESTORED',b'SpireBox-209'):
   assert field in dex
  assert b'\x08\x00\x00\x10'+(209).to_bytes(4,'little') in z.read('AndroidManifest.xml')
  with zipfile.ZipFile(io.BytesIO(z.read('assets/sts1live.bin'))) as f:assert f.read('ledger.py')==Path('py/ledger.py').read_bytes()
 subprocess.run(['java','-m','jdk.compiler/com.sun.tools.javac.Main','-cp',str(jar),'-d',d,'PocketTest.java'],check=True)
 subprocess.run(['java','-cp',d+':'+str(jar),'communicationmod.loopback.PocketTest'],check=True)
