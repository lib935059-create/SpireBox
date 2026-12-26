"""Run the packaged control path with simulated native model and socket failures."""
import os,sys,json,types,tempfile,io
from pathlib import Path
sys.path.insert(0,'py')
import sb_engine,sts1_socket as sock
def module(name,**kw):
 m=types.ModuleType(name);m.__dict__.update(kw);sys.modules[name]=m;return m
class Link:
 def send(self,command):commands.append(command)
 def _take(self,it):return it
 def recv(self):return self._take(json.loads(self.src.readline()))
class Advisor:
 def recommend(self,*a):return dict(options=[dict(label='防御',action=1)],marks=[dict(cmd='play 1')],mark_actions=[1])
class Requests:pass
def shadow(job,link):
 assert job['ascension']==11 and job['final_act'] and job['seed_long']==17 and job['attach']
 assert agent.attach_run(job,link)[0]['game_state']['selfsts']['autoplay'] is False
 link.canon_request({'canon':{'seq':1}})
 agent.pilot_ready()
 Advisor().recommend(None,{'game_state':{'floor':23,'screen_type':'NONE'}},None,None,None)
 link.send('wait 3')
 assert json.loads((root/'status.json').read_text())['hint']=='防御'
 for cmd in ['end','gold','play 1','start ironclad 0 A']:
    try:link.send(cmd);raise AssertionError()
    except ValueError:pass
 (root/'runs'/'session'/'control').write_text('1')
 link.send('play 1')
 assert link.src.readline()==''
 (Path(job['out'])/'result.json').write_text(json.dumps({'ok':False,'why':'the game closed stdin'}))
 return 1
def serve(j,key,status,*,accepted_timeout):
 waits.append(accepted_timeout)
 status('connected')
 link=Link()
 gs=dict(seed=17,ascension_level=11,floor=23,rng={},room_phase='COMBAT',combat_state={},selfsts=dict(version=26,final_act=True),**{'class':'IRONCLAD'})
 raw=json.dumps(dict(in_game=True,game_state=gs))+'\n'
 link.src=sock.BoundedStates(io.BytesIO(raw.encode()))
 return agent.run_shadow(json.loads(j.read_text()),link)
module('sts_env',VecEnv=lambda *a,**k:types.SimpleNamespace(schema=lambda:types.SimpleNamespace(schema_hash='36779264876bcb1b')))
module('sts_env._native',EngineEpisode=object,EnvEpisode=object,canonical_fields_json=lambda:(Path('dual/transport-work/canonical_fields.json').read_text(),sock.CANON_FIELDS_DIGEST))
agent=module('agent',Link=Link,run_shadow=shadow)
module('sts_bridge',agent=agent,recover=module('recover',Requests=Requests),advisor=module('advisor',Advisor=Advisor))
module('sts_bridge.net',Net=types.SimpleNamespace(load=lambda *a,**kw:None))
module('sts_bridge.seeds',get_string=str)
commands=[];waits=[]
sock.serve_once=serve
with tempfile.TemporaryDirectory() as d:
 root=Path(d)
 os.environ.update(SB_ROOT=d,SB_SESSION='session',SB_PAIR_KEY='a'*64)
 sb_engine.time.sleep=lambda n:None
 sb_engine.run()
 print(json.loads((root/'status.json').read_text())['message'])
 assert waits==([120] if os.getenv("SB_STS1_RESTORED")=="1" else [None])+[120]*3,waits
 assert commands==['spirebox-canon 1','spirebox-hint 23~NONE~~play 1~','wait 3','spirebox-hint 0~~~clear~','play 1']*4,commands
 print("Simulated runner: live A11 attach, manual advice and command denial, combat, 3 disconnect retries into manual PASS")
