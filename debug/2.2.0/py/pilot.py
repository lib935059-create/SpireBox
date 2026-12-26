def identity(gs):
    seed,level=gs.get("seed"),gs.get("ascension_level")
    mod=gs.get("selfsts") or {}
    heart=mod.get("final_act")
    if gs.get("class")!="IRONCLAD":raise ValueError("当前模型仅支持铁甲战士")
    if type(seed)!=int or not -(1<<63)<=seed<1<<63 or type(level)!=int or not 0<=level<=20 or type(heart)!=bool or mod.get("version")!=26:
        raise ValueError("游戏身份或难度字段异常")
    return seed,level,heart

class Pilot:
    def __init__(self,path):
        self.path=path
        self.ready=False
        self.floor=None
        self.combat=False
        self.hint=""
        self.screen=None
    def mode(self):
        try:raw=self.path.read_text()
        except OSError:return 0
        return int(raw) if raw in ("1","2") else 0
    def mode_name(self):
        return ("手动辅助","自动战斗","全程托管")[self.mode()]
    def observe(self,gs):
        self.floor=gs.get("floor")
        self.combat=gs.get("room_phase")=="COMBAT" and isinstance(gs.get("combat_state"),dict) and gs.get("screen_type") not in ("CARD_REWARD","COMBAT_REWARD","MAP","SHOP_SCREEN","EVENT")
        key=(self.floor,gs.get("screen_type"),gs.get("choice_list"),gs.get("combat_state"))
        if self.screen!=key:self.hint=""
        self.screen=key
    def auto(self):
        m=self.mode()
        return m==2 or (m==1 and self.combat)
    def permits(self,cmd):
        return self.auto() and cmd.split()[0].lower() not in ("start","load","quit","exit")
    def info(self):
        return dict(floor=self.floor,mode=self.mode(),hint=self.hint,synced=self.ready)

import json,re,time
from pathlib import Path

def marker(msg,rec):
    if not rec or not rec.get("marks") or not rec.get("options"):return ""
    if rec.get("mark_actions",[None])[0]!=rec["options"][0].get("action"):return ""
    gs=msg.get("game_state") or {}
    mark=rec["marks"][0]
    cmd=mark.get("cmd","").strip().lower()
    cards=[c.get("uuid") or "" for c in (gs.get("combat_state") or {}).get("hand",[])]
    fields=[str(gs.get("floor")),gs.get("screen_type") or "",",".join(cards),cmd,mark.get("uuid") or ""]
    return "~".join(fields) if all(re.fullmatch("[A-Za-z0-9 _,.-]{0,840}",v) for v in fields) else ""

class Continuity:
    """Only rejoin the same live process, game and floor. Never replay pending actions."""
    def __init__(self,root,session):
        self.file=root/"pilot-resume.json"
        self.session=session
        self.expected=None
        self.pending=None
        self.last=None
        self.at=0.
        self.restart=False
        try:
            prefs=(root.parent.parent/"shared_prefs"/"live-restart.xml").read_text()
            self.restart=bool(re.search(r'<int\s+name="count"\s+value="[1-3]"',prefs))
        except OSError:pass
    def bind(self,peer,run,pilot):
        self.expected=[peer,*run]
        self.pending=None
        try:
            d=json.loads(self.file.read_text())
            if (peer and (d['sid']==self.session or self.restart) and d['run']==self.expected and
                0<=time.monotonic()-d['ts']<35 and d['mode'] in (1,2)):
                if d['sid']!=self.session:
                    if not re.fullmatch('[0-9a-f-]{36}',d['sid']):return
                    old=self.file.parent/'runs'/d['sid']/'control'
                    if old.read_text()!=str(d['mode']):return
                self.pending=d
        except (OSError,KeyError,TypeError,ValueError):pass
        self.restart=False
    def restore(self,pilot):
        d,self.pending=self.pending,None
        if d and pilot.ready and pilot.floor==self.expected[-1] and time.monotonic()-d['ts']<35:
            try:
                with pilot.path.open('x') as f:f.write(str(d['mode']))
                return True
            except OSError:pass
    def touch(self,pilot,force=False):
        if not self.expected or not self.expected[0] or not pilot.ready:return
        now=time.monotonic()
        self.expected[-1]=pilot.floor
        key=(pilot.mode(),pilot.floor)
        if not force and self.last==key and now-self.at<3:return
        self.last,self.at=key,now
        tmp=self.file.with_suffix('.tmp')
        try:
            tmp.write_text(json.dumps(dict(ts=now,sid=self.session,mode=key[0],run=self.expected)))
            tmp.replace(self.file)
        except OSError:pass
    def close(self):
        try:self.file.unlink(missing_ok=True)
        except OSError:pass
