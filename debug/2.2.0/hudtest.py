from pathlib import Path
import sys,tempfile,json,time,subprocess,zipfile,io
sys.path.insert(0,"py")
from pilot import *
from sb_engine import FreshStates
def check_action(screen,cmd):
 gs={'floor':12,'screen_type':screen}
 if cmd.startswith("play"):gs["combat_state"]={"hand":[{"uuid":"abc-012"}]}
 rec={"marks":[dict(cmd=cmd)],"options":[dict(action=1)],"mark_actions":[1]}
 return marker({'game_state':gs},rec)
with tempfile.TemporaryDirectory() as t:
 d=Path(t)
 jar=d/'mod.jar'
 with zipfile.ZipFile('SpireBox-2.2.1-arm64.apk') as z:jar.write_bytes(z.read('assets/CommunicationMod-template.jar'))
 files={'com/badlogic/gdx/Application':'public interface Application{void postRunnable(Runnable r);}',
 'com/badlogic/gdx/Gdx':'public class Gdx{public static Application app=Runnable::run;}',
 'basemod/interfaces/ISubscriber' :'public interface ISubscriber{}',
 'basemod/BaseMod':'public class BaseMod{public static int n; public static void subscribe(basemod.interfaces.ISubscriber o){n++;}}',
 'selfsts/bridge/Advisor':'public class Advisor implements basemod.interfaces.ISubscriber {public static boolean autoplay=true,hintsShown=false;static void initialize(){}}',
 'selfsts/bridge/HudOverlay':'public class HudOverlay implements basemod.interfaces.ISubscriber {static boolean accept(String json){System.out.println(json);return true;}}',
 'communicationmod/loopback/Test':'''public class Test{public static void main(String[] a){ HintChannel h=new HintChannel();for(String cmd:a)h.show(cmd);if(basemod.BaseMod.n!=2||selfsts.bridge.Advisor.autoplay||!selfsts.bridge.Advisor.hintsShown)throw new AssertionError();}}'''}
 for k,v in files.items():
  f=d/(k+'.java');f.parent.mkdir(parents=True,exist_ok=True);f.write_text('package '+k.rsplit('/',1)[0].replace('/','.')+';'+v)
 subprocess.run(['java','-m','jdk.compiler/com.sun.tools.javac.Main','-cp',str(jar),'-d',t,*map(str,d.rglob('*.java'))],check=True)
 args=[check_action("CARD_REWARD","choose 1"),check_action("MAP","choose 0"),check_action("NONE","play 1 0")]
 rows=subprocess.check_output(['java','-cp',t+':'+str(jar),'communicationmod.loopback.Test',*args,args[-1],'0~~~clear~','0~~~start~','0~~~play 1\nend~'],text=True)
 out=[json.loads(x)['adv'] for x in rows.splitlines()]
 assert len(out)==5 and out[0]['screen']=='CARD_REWARD' and out[1]['screen']=='MAP' and out[2]['hand']==['abc-012'] and out[3]['seq']==out[2]['seq'] and out[4]['marks']==[]
 print('Packaged Java HUD + simulated game callbacks: registration once, card reward, map, hand, refresh, clear, reject malformed PASS')
 sid='f'*36;peer='a'*36
 root=d/'files'/'sts1-live-v5';path=root/'runs'/sid/'control';path.parent.mkdir(parents=True)
 prefs=d/'shared_prefs'/'live-restart.xml';prefs.parent.mkdir()
 prefs.write_text('<map><int name="count" value="1" /></map>')
 run=(123,20,True,12)
 p=Pilot(path);p.ready=True;p.floor=12;path.write_text('2')
 lease=Continuity(root,sid);lease.bind(peer,run,p);lease.touch(p)
 for i in range(8):
  new=Continuity(root,'b'*36)
  ctrl=path.parent/('m'+str(i))
  other=Pilot(ctrl);other.ready=i!=1;other.floor=12
  if i==4:new.restart=False
  if i==5:path.write_text("0")
  if i==6:
   path.write_text('2');data=json.loads(new.file.read_text());data['ts']-=50;new.file.write_text(json.dumps(data))
  new.bind(peer if i!=2 else 'c'*36,run if i!=3 else (222,20,True,12),other)
  new.restore(other)
  assert other.mode()==(2 if i==0 else 0),i
 print('Recovery continuity: same-run restore and manual, expired, unverified, changed peer or seed refusal PASS')
