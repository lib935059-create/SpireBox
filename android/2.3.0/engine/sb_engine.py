"""Embedded single-run STS1 service, without modifying upstream policy/shadow.
Always fail closed: no live native interface, no valid first menu, no game action.
"""
from pathlib import Path
import base64,hashlib,json,os,re,secrets,sys,time
from pilot import category,identity,Continuity,marker

def atomic_json(path, payload):
    tmp=path.with_suffix(".tmp")
    tmp.write_text(json.dumps(payload,ensure_ascii=False),encoding="utf-8")
    tmp.replace(path)

class FreshStates:
    """Bind to the first authenticated Ironclad run and reject identity changes.
    Requires bridge wire v26 on every in-game state; abort on an unexpected menu after start.
    """
    def __init__(self, delegate, expected_seed, ascension=20, heart=True):
        self.peer=None
        self.mode_request=None
        self.win_enabled=self.win_request=None
        self.delegate=delegate
        self.expected_seed=expected_seed
        self.ascension=ascension
        self.heart=heart
        self.first=True
        self.in_run=False
        self.menu_fresh=False
        self.error=None
    def readline(self):
        try:
            line=self.delegate.readline()
            if self.first and not self.peer and re.fullmatch(r"SBHUD [0-9a-f-]{36}(?: W[01])?\n",line):
                header=line.strip().split()
                self.peer=header[1]
                if len(header)==3:self.win_enabled=header[2]=="W1"
                line=self.delegate.readline()
            win_change=None
            if self.in_run and self.peer and self.win_enabled is not None and line in ("SBWIN 0\n","SBWIN 1\n"):
                win_change=line[6]=="1"
                line=self.delegate.readline()
            request=None
            if self.in_run and self.peer and re.fullmatch(r"SBMODE (?:[0-5]|1[0-7])\n",line):
                request=int(line[7:].strip())
                line=self.delegate.readline()
            if not line:
                self.menu_fresh=False
                self.error="Game disconnected"
                return line
            msg=json.loads(line)
            if not isinstance(msg,dict):raise ValueError("Expected game state object")
            self.menu_fresh=(msg.get("in_game") is False and msg.get("ready_for_command") is True and
                isinstance(msg.get("available_commands"),list) and "start" in msg["available_commands"] and "error" not in msg)
            # An explicit error message may not contain menu/run data; stop rather than resync.
            if "error" in msg:
                detail=msg.get("error")
                if isinstance(detail,str) and detail.startswith("SpireBox preflight: "):
                    raise ValueError(detail[:220])
                raise ValueError("Game refused a command")
            if self.first:
                self.first=False
                if not self.menu_fresh and msg.get("in_game") is not True:
                    raise ValueError("First state is not a fresh start menu")
            if msg.get("in_game") is True:
                state=msg.get("game_state") or {}
                run=identity(state)
                if not self.in_run:
                    self.expected_seed,self.ascension,self.heart=run
                bridge=state.get("selfsts") or {}
                if bridge.get("version")!=26 or not isinstance(state.get("rng"),dict):
                    raise ValueError("SelfStsBridge wire v26 required")
                if bridge.get("final_act") is not self.heart:
                    raise ValueError("Unexpected final act mode")
                if state.get("seed")!=self.expected_seed or state.get("ascension_level")!=self.ascension or state.get("class")!="IRONCLAD":
                    raise ValueError("Unexpected run identity")
                self.in_run=True
                if request is not None and self.mode_request:self.mode_request(request)
                if win_change is not None and self.win_request:
                    self.win_enabled=win_change
                    self.win_request(win_change)

            elif self.in_run:
                raise ValueError("Unexpected transition out of run")
            elif msg.get("in_game") is not False:
                raise ValueError("Missing game identity")
            return line
        except Exception as e:
            self.menu_fresh=False
            self.error="Authenticated game state timed out" if isinstance(e,TimeoutError) else str(e)
            raise
def completed_result(result,rc,readers):
    # Any real protocol or state validation failure outranks a later transport
    # close; the adapter closes after upstream returns in all cases.
    result=result if isinstance(result,dict) else {}
    terminal=(rc==0 and result.get("ok") is True and result.get("outcome") in ("DEATH","VICTORY")
        and len(readers)==1 and readers[0].in_run)
    errors=[r.error for r in readers if r.error]
    for error in errors:
        if error!="Game disconnected":raise ValueError(error)
    if terminal:return result["outcome"]
    if result.get("outcome")=="TRUNCATED":
        raise ValueError("模型会话达到规则/步数限制，已停止；不是完整通关。")
    why=result.get("why")
    # Preserve an actionable upstream stop reason even if reader saw EOF after
    # upstream stopped. A literal/known generic socket close remains disconnect.
    if isinstance(why,str) and why.strip() and why.strip().casefold() not in (
            "agent stopped","the game closed stdin","game disconnected","socket closed"):
        raise ValueError(why[:400])
    if "Game disconnected" in errors or why in ("the game closed stdin","Game disconnected","socket closed"):
        raise ValueError("Game disconnected")
    raise ValueError(str(why or "模型会话未确认合法结局")[:400])

def panel(gs,rooms,label,mask):
    from collections import Counter
    def clean(value):
        return re.sub(r"[|;~\x00-\x1f]"," ",str(value))[:25]
    floor=int(gs.get("floor") or 0)
    screen=gs.get("screen_type")
    combat=gs.get("room_phase")=="COMBAT" and screen in (None,"NONE","COMBAT")
    group=category(gs)
    room=gs.get("room_type") or screen or "未知"
    room={"MonsterRoom":"战斗","MonsterRoomElite":"精英","MonsterRoomBoss":"首领","RestRoom":"营火","ShopRoom":"商店","EventRoom":"事件","TreasureRoom":"宝箱"}.get(room,room)
    title=f"{floor} 层 · {clean(room)} · 生命 {gs.get('current_hp','?')}/{gs.get('max_hp','?')}"
    if label:rooms[floor]=f"{floor} 层 · {clean(room)} · {clean(label)}"
    deck=Counter(clean(c.get("name") or c.get("id","?"))+("+" if c.get("upgrades") and "+" not in str(c.get("name")) else "") for c in (gs.get("deck") or []) if isinstance(c,dict))
    rng=[f"{clean(k)} · {int(v[2])}" for k,v in (gs.get("rng") or {}).items() if isinstance(v,list) and len(v)>2 and isinstance(v[2],int)]
    return "|".join([title,clean(label or "等待下一步"),";".join(list(rooms.values())[-9:][::-1]),";".join(f"{k} ×{v}" for k,v in list(deck.items())[:90]),";".join(rng[:25]),str(mask),str(group)])

def run():
    root=Path(os.environ["SB_ROOT"])
    session=os.environ["SB_SESSION"]
    status_file=root/"status.json"
    connected=False
    commands=0
    ascension=0
    heart=False
    out=None;result=None;readers=[];final_message=""
    from diagnostic import extract,clean,read_small_json
    from pilot import Pilot
    pilot=Pilot(root/"runs"/session/"control")
    from ledger import Ledger
    history=Ledger(root.parent/"ironlog.json",session)
    def status(phase,message):
        if pilot.mask() not in (0,1,7):message="自定义托管 · "+message
        if history.rows:
            message+=" ⟦SB⟧"+json.dumps(history.rows,ensure_ascii=False,separators=(",",":"))
        atomic_json(status_file,{"session":session,"phase":phase,"message":message,
            **pilot.info(),"connected":connected,"actions":commands,"ascension":ascension,"heart":heart})
    def safe_error(exc):
        msg=str(exc)
        if msg.startswith("SpireBox preflight: "):
            return "游戏档位检查拒绝："+clean(msg[len("SpireBox preflight: "):],200)
        errors={"Game disconnected":"游戏已断开，AI 已停止。","Authenticated game state timed out":"已配对但长时间未收到游戏状态，AI 已停止。",
          "User activation timed out":"等待您开始自动游玩超时；未发送开局指令。",
          "Fresh game menu changed before user activation":"等待期间游戏菜单已变化；未发送开局指令。",
          "Fresh start menu changed while awaiting explicit activation":"等待期间游戏菜单已变化；未发送开局指令。",
          "First state is not a fresh start menu":"游戏状态不是可新开局的空白主菜单；已阻止动作。",
          "SelfStsBridge wire v26 required":"游戏桥接版本或 RNG 状态不匹配；请确认正确的两个 MOD。",
          "Unexpected run identity":"当前对局种子、难度或角色不匹配，已停止。",
          "Unexpected final act mode":"当前游戏终章解锁状态与所选模式不相符；已停止。",
          "Unexpected transition out of run":"游戏回到了主菜单，AI 已停止。",
          "Game refused a command":"游戏拒绝指令，已停止。",
          "Blocked repeated or unexpected start":"拒绝重复或意外开局。",
          "No validated game state":"收不到有效游戏状态，已停止。"}
        if isinstance(exc,TimeoutError):
            if msg=="等待游戏开局超时":return "已连接游戏，但等待开局超时。请重新启动服务。"
            if readers and readers[0].error=="Authenticated game state timed out":
                return errors[readers[0].error]
            return "等待本机游戏连接超时。请检查紫水晶与配对 MOD，然后手动启动。"
        if msg in errors:return errors[msg]
        return f"{type(exc).__name__}: {clean(msg,350)}"
    try:
        status("checking","正在验证本机塔1原生编码器与模型…")
        import sts_env
        from sts_env._native import EngineEpisode,EnvEpisode,canonical_fields_json
        from sts_bridge.net import Net
        from sts_bridge.seeds import get_string
        import sts1_socket
        from sts_bridge import agent,recover
        schema=sts_env.VecEnv(1,num_threads=1).schema()
        if str(schema.schema_hash)!="36779264876bcb1b":
            raise ValueError("原生编码器 schema 与 v1.8.1 不匹配")
        fields,fields_digest=canonical_fields_json()
        fields_sha=hashlib.sha256(fields.encode("utf-8")).hexdigest()
        if fields_digest!=sts1_socket.CANON_FIELDS_DIGEST or fields_sha!=sts1_socket.CANON_FIELDS_SHA:
            raise ValueError("原生 canonical 字段与配对 MOD 不匹配")
        # Load and verify checkpoint against genuine native schema prior to opening listener.
        model=root/"models"/"pi3c10"
        net=Net.load(model,schema=schema)
        wins=None
        try:
            from prepare_weights import prepare
            from win_mobile import WinSession
            from sts_bridge import wtrack
            if prepare(root/"models",status):
                wins=WinSession(root/"models",schema,net)
                wtrack.from_job=wins.from_job
        except Exception:
            # Optional display must never prevent a confirmed policy from running.
            wins=None
        del net
        import gc
        gc.collect()
        seed=secrets.randbelow((1<<63)-1)+1
        out=root/"runs"/session
        # Clear no other files; Java has created a fresh per-session directory.
        out.mkdir(parents=True,exist_ok=False)
        job={"mode":"shadow","policy":"net","search":"off","character":"ironclad",
            "ascension":ascension,"stop":"none","final_act":heart,"predict":False,
            "seed":get_string(seed),"seed_long":seed,"model":str(model),"out":str(out),
            "fps":30,"pause":0,"delay":0.35,"macro_delay":0.6,
            "refusal_resync":False,"recover":"always",
            "recovery_transport":sts1_socket.RECOVERY_TRANSPORT,
            "canonical_fields_digest":fields_digest,"canonical_fields_sha256":fields_sha}
        j=out/"job.json";atomic_json(j,job)
        key=os.environ.pop("SB_PAIR_KEY")
        if not re.fullmatch(r"[0-9a-f]{64}",key):raise ValueError("配对令牌无效")
        # sts1_socket is the separately tested upstream stdio adapter. Apply guard to its
        # inbound stream only; do not replace or invent any upstream model decisions.
        reader_cls=sts1_socket.BoundedStates
        send=agent.Link.send
        start_count=0
        recovery_since=None
        recovery_requests=0
        last_seq=0
        def check_recovery_deadline():
            if recovery_since is not None and time.monotonic()-recovery_since>100:
                raise ValueError("Canonical recovery exceeded 100 seconds without a verified decision")
        speed=[1]
        latest={}
        rooms={}
        last_hud=[""]
        recommendation=[""]
        def create(stream):
            r=FreshStates(reader_cls(stream),seed,ascension,heart)
            def control_mode(m):
                if pilot.ready and r.peer and m in (3,4,5):
                    speed[0]=m-3
                if pilot.ready and r.peer and (m in (0,1,2) or 10<=m<=17):
                    pilot.set_mask((0,1,7)[m] if m<3 else m-10)
                    last_hud[0]=""
                    status("playing",pilot.mode_name()+" · 已切换")
            def control_win(on):
                if wins is not None:wins.enable(on)
                last_hud[0]=""
            r.win_request=control_win
            r.mode_request=control_mode
            readers.append(r);return r
        sts1_socket.BoundedStates=create
        lease=Continuity(root,session)
        displayed=[-1]
        marks=["",0.0]
        run_shadow=agent.run_shadow
        from sts_bridge import advisor
        recommend=advisor.Advisor.recommend
        def suggest(self,sh,msg,kind,cands,command,eng=None):
            rec=recommend(self,sh,msg,kind,cands,command,eng)
            packet=marker(msg,rec)
            if not packet and rec and rec.get("options"):
                try:
                    opt=rec["options"][0]
                    cmd=command(opt["input"])
                    if cmd:packet=marker(msg,{"marks":[{"cmd":cmd}],"mark_actions":[0],"options":[{"action":0}]})
                except Exception:pass
            marks[:]=[packet or "0~~~clear~",0.]
            if rec and rec.get("options"):
                top=rec["options"][0]
                recommendation[0]=("推荐 %.1f%% "%(top["p"]*100) if "p" in top else "")+str(top.get("label",""))
                pilot.hint=rec["options"][0]["label"][:64]
                status("playing","建议 · "+pilot.hint)
            return rec
        advisor.Advisor.recommend=suggest
        take=agent.Link._take
        def observe(link,item):
            msg=take(link,item)
            if msg and msg.get("in_game"):
                gs=msg["game_state"]
                prior=(pilot.floor,pilot.hint)
                pilot.observe(gs)
                latest["gs"]=gs
                if not pilot.hint:recommendation[0]=""
                if pilot.ready:lease.touch(pilot)
                if pilot.ready and prior!=(pilot.floor,pilot.hint):
                    marks[:]=["",0.]
                    status("playing","正在读取下一步…")
                gs["selfsts"]["autoplay"]=pilot.auto()
                gs["selfsts"]["hints"]=True
                gs["selfsts"]["delay"]=(.9,.35,.12)[speed[0]]
            return msg
        agent.Link._take=observe
        def join(config,link):
            nonlocal start_count,ascension,heart,recovery_since
            status("connected","请在游戏内开始或继续铁甲战士对局")
            for _ in range(1800):
                msg=link.recv()
                if not msg:raise ValueError(readers[0].error or "Game disconnected")
                if msg.get("in_game"):break
                time.sleep(.5)
                send(link,"state")
            else:raise TimeoutError("等待游戏开局超时")
            actual,ascension,heart=identity(msg["game_state"])
            lease.bind(readers[0].peer,(actual,ascension,heart,msg["game_state"].get("floor")),pilot)
            marks[:]=["",0.]
            config.update(seed=get_string(actual) or "0",seed_long=actual,ascension=ascension,final_act=heart,
                attach=True,advisor=True,advisor_win=False)
            # advisor_win evaluates alternative actions. The HUD is current-state W/V only.
            if wins is not None:wins.begin(config,readers[0].win_enabled,ascension,heart)
            atomic_json(j,config)
            agent.attach_run=lambda job,link:(msg,None)
            start_count=1
            status("repairing","正在核对游戏快照，暂不操作")
            return run_shadow(config,link)
        agent.run_shadow=join
        def guarded_send(link, command):
            nonlocal start_count,commands,recovery_since
            check_recovery_deadline()
            if command=="ready":return send(link,command)
            if not readers or readers[0].error or readers[0].first:
                raise ValueError("No validated game state")
            if command!="state" and not re.fullmatch(r"wait [0-9]+",command):
                if not pilot.permits(command) or not readers[0].in_run or not pilot.ready:
                    raise ValueError("已拦截未授权操作，请重新同步")
            if pilot.ready and readers[0].peer and pilot.mode()!=displayed[0]:
                displayed[0]=pilot.mode()
                send(link,"spirebox-mode "+str(displayed[0]))
            if pilot.ready and readers[0].peer and latest:
                gs=latest["gs"]
                act=command!="state" and not command.startswith("wait ")
                label=recommendation[0] or pilot.hint
                target=None
                if act:
                    label={"end":"结束回合","skip":"跳过","proceed":"继续","confirm":"确认","leave":"离开"}.get(command,command)
                    tokens=command.split()
                    if len(tokens)>1 and tokens[1].isdigit():
                        idx=int(tokens[1])
                        hand=(gs.get("combat_state") or {}).get("hand") or []
                        opts=gs.get("choice_list") or []
                        if tokens[0]=="play" and 1<=idx<=len(hand):
                            target=hand[idx-1].get("uuid")
                            label="打出 "+str(hand[idx-1].get("name") or idx)
                        elif tokens[0]=="choose" and idx<len(opts):label="选择 "+str(opts[idx])
                    latest["action"]=(pilot.floor,label)
                elif not label and latest.get("action",(None,))[0]==pilot.floor:
                    label=latest["action"][1]
                try:
                    data=panel(gs,rooms,label,pilot.mask())
                except Exception:
                    data=""
                if data and readers[0].win_enabled is not None:
                    try:
                        data+=wins.field() if wins is not None else "|W1:E:0:0:0:0:-"
                    except Exception:
                        data+="|W1:E:0:0:0:0:-"
                if data and last_hud[0]!=data:
                    send(link,"spirebox-mode hud b64:"+base64.b64encode(data.encode("utf-8")).decode("ascii"))
                    last_hud[0]=data
                if pilot.auto() and act:
                    packet=marker({"game_state":gs},{"marks":[{"cmd":command,"uuid":target}],"mark_actions":[0],"options":[{"action":0}]})
                    if packet:
                        send(link,"spirebox-hint "+packet)
                        time.sleep((.23,.12,.045)[speed[0]])
                        if not pilot.permits(command):raise ValueError("控制模式已切换")
                    marks[:]=["",0.]
                elif not pilot.auto() and marks[0] and time.monotonic()-marks[1]>1:
                    send(link,"spirebox-hint "+marks[0])
                    marks[1]=time.monotonic()
            result=send(link,command)
            if readers[0].in_run and command not in ("state","ready") and not command.startswith("wait"):
                commands+=1
                recovery_since=None  # only a new game action after upstream validation ends recovery
                status("playing",pilot.mode_name()+" · 已发送动作")
            elif command.startswith("start "):
                status("starting_run","已发送新开局指令，等待游戏确认。")
            return result
        agent.Link.send=guarded_send
        def report_ready():
            nonlocal recovery_since
            recovery_since=None
            displayed[0]=-1
            pilot.ready=True
            resumed=lease.restore(pilot)
            lease.touch(pilot,force=True)
            status("playing",("同局恢复 · " if resumed else "对局已同步 · ")+pilot.mode_name())
        agent.pilot_ready=report_ready
        def forced(x):
            marks[:]=["",0.]
            pilot.hint={"end":"结束回合","gold":"领取金币"}.get(x,x)
            status("playing","请手动操作 · "+pilot.hint)
        agent.pilot_forced=forced
        # Use upstream recover.Requests and its validation/adoption logic. The wire
        # is a reserved read-only control word over the same authenticated socket;
        # no UDP, no game command, no bypass of comparison. The receiver triggers
        # the existing SelfStsBridge CanonReply in its normal state-generation path.
        requests_init=recover.Requests.__init__
        def session_requests(requests,*args,**kwargs):
            requests_init(requests,*args,**kwargs)
            requests.seq=secrets.randbits(48)  # persistent JVM answered seq won't replay next session
        recover.Requests.__init__=session_requests
        def canon_request(link,payload):
            nonlocal last_seq,recovery_since,recovery_requests
            marks[:]=["",0.]
            pilot.ready=False
            pilot.hint=""
            check_recovery_deadline()
            if start_count!=1 or not readers or readers[0].first or not readers[0].in_run or readers[0].error:
                raise ValueError("No validated fresh run for canonical recovery")
            if type(payload) is not dict or set(payload)!={"canon"} or type(payload["canon"]) is not dict or set(payload["canon"])!={"seq"}:
                raise ValueError("Invalid canonical recovery request")
            seq=payload["canon"]["seq"]
            if type(seq) is not int or not 0<seq<=999999999999999 or seq<last_seq:
                raise ValueError("Invalid canonical recovery sequence")
            if seq!=last_seq:
                recovery_requests+=1
                if recovery_requests>256:
                    raise ValueError("Canonical recovery safety limit reached (256 requests)")
            last_seq=seq
            if recovery_since is None:
                recovery_since=time.monotonic()
            # Use original Link.send (not guarded_send) to avoid counting a
            # read-only metadata request as a game action. Requests.tick can retry
            # the same sequence, and the upstream Link records each command.
            send(link,f"spirebox-canon {seq}")
            status("repairing","游戏状态不同，正在安全读取实际状态并核验…")
            return True
        agent.Link.canon_request=canon_request
        restored=lease.restart
        phase_text={"waiting":"等待紫水晶连接。首次连接不限时，不玩时请停止服务。",
                    "pair_rejected":"收到连接，但认证失败。请检查是否启用了旧版或非本机配对 MOD；仍在等待正确连接。",
                    "connected":"配对认证成功，等待当前游戏状态。",
                    "closed":"连接已关闭，核对结果中…"}
        def wire_status(p):
            nonlocal connected
            connected=p=="connected"
            status(p,phase_text.get(p,str(p)))
        control=pilot.path
        for attempt in range(4):
            if attempt:
                speed[0]=1
                latest.clear()
                rooms.clear()
                displayed[0]=-1
                last_hud[0]=recommendation[0]=""
                marks[:]=["",0.]
                out=root/"runs"/(session+"-retry"+str(attempt))
                out.mkdir(parents=True,exist_ok=False)
                control.unlink(missing_ok=True)
                pilot=Pilot(control)
                readers.clear()
                start_count=commands=recovery_requests=last_seq=0
                recovery_since=None
                result=None
                connected=False
                status("recovering","连接中断，正在重新配对 · "+str(attempt)+"/3")
                time.sleep(2**attempt)
                j=out/"job.json"
                atomic_json(j,dict(job,out=str(out)))
                gc.collect()
            try:
                # Only an explicit first launch may wait indefinitely. The user can
                # stop it from the dashboard or notification, even during accept().
                bounded=restored or attempt>0
                if bounded:phase_text["waiting"]="等待游戏重新连接（最多 120 秒）"
                rc=sts1_socket.serve_once(j,key,status=wire_status,accepted_timeout=120 if bounded else None)
                result=read_small_json(out/"result.json")
                outcome=completed_result(result,rc,readers)
                break
            except (OSError,ValueError) as exc:
                if attempt==3 or not readers or readers[0].error not in ("Game disconnected","Authenticated game state timed out") or not readers[0].in_run:
                    raise
                if result and result.get("class") not in (None,"attach","manual") and "closed stdin" not in str(result.get("why","")):
                    raise
                control.unlink(missing_ok=True)
                atomic_json(out/"diagnostic.json",extract(result or {},out,str(exc),[readers[0].error]))
        final_message="已收到本次对局的合法终态（"+("胜利" if outcome=="VICTORY" else "失败")+"）。请以实际游戏结果为准。"
        history.finish(outcome,ascension,heart,pilot.floor,commands)
        status("ended",final_message)
    except Exception as e:
        connected=False
        final_message=safe_error(e)
        status("error",final_message)
    finally:
        if "lease" in locals():lease.close()
        if out is not None and out.is_dir():
            try:
                atomic_json(out/"diagnostic.json",extract(result or read_small_json(out/"result.json"),out,final_message,[r.error for r in readers]))
            except (OSError,ValueError,TypeError):
                # Diagnostics failure must never change the guard or re-enable AI.
                pass
