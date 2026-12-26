"""Bounded, local-only last-run diagnostic. No raw game messages, paths, keys or device metadata."""
from pathlib import Path
import json,re

def clean(value, limit=350):
    if isinstance(value,(bool,int,float)) or value is None:return value
    if not isinstance(value,str):return None
    s=value[:10000]
    # Remove token-shaped values (including HMAC material) and obvious credentials.
    s=re.sub(r"(?i)\b[0-9a-f]{64,}\b","[redacted-hex]",s)
    s=re.sub(r"(?i)\b(?:SB_PAIR_KEY|pair[_ -]?key|token|password|secret|authorization|bearer)\b\s*[:= ]\s*[^\s,;]+","[redacted-auth]",s)
    # A game seed is useful for reproducibility; absolute filesystem paths are not.
    s=re.sub(r"(?i)(?:https?://|content://|file://)[^\s,\"'<>]+","[redacted-url]",s)
    s=re.sub(r'(?<![\w])(?:[A-Za-z]:[\\/]|/)(?:[^\s\"\'<>:,;{}\[\]()/]+[\\/])+[^\s\"\'<>:,;{}\[\]()]+','[redacted-path]',s)
    return s[:limit]

def tail(path, cap):
    try:
        with path.open("rb") as f:
            f.seek(0,2);n=f.tell();f.seek(max(0,n-cap));raw=f.read(cap)
        if n>cap:raw=raw.partition(b"\n")[2]
        return raw.decode("utf-8","replace").splitlines()
    except OSError:return []

def read_small_json(path, maxbytes=2097152):
    try:
        if path.stat().st_size>maxbytes:return None
        with path.open("r",encoding="utf-8") as f:return json.load(f)
    except (OSError,ValueError):return None

def pick(d,keys):
    if not isinstance(d,dict):return {}
    return {k:clean(d[k]) for k in keys if k in d and (isinstance(d[k],(str,bool,int,float)) or d[k] is None)}

def differences(d):
    summary={}
    if not isinstance(d,dict):return summary
    for k in ("differences","diffs","diff","mismatches","differing"):
        v=d.get(k)
        if isinstance(v,str):summary[k]=[clean(v,300)]
        elif isinstance(v,list):
            summary[k]=[clean(item,300) if isinstance(item,str) else
                        pick(item,("path","field","kind","reason","expected","actual","engine","game","shadow","replica","message","why"))
                        for item in v[:4] if isinstance(item,(str,dict))]
    return summary

def state_hint(fr):
    if not isinstance(fr,dict):return {}
    st=fr.get("game_state")
    if not isinstance(st,dict):return {}
    out=pick(st,("screen_type","screen_name","room_phase","floor","act","ascension_level","class","current_hp","max_hp"))
    br=st.get("selfsts")
    if isinstance(br,dict):out.update({"bridge_"+k:v for k,v in pick(br,("version","final_act")).items()})
    return out

def extract(result,run,final_message,reader_errors):
    report={"scope":"local_sts1_run_diagnostic_v1","summary":clean(final_message,500),
            "reader_errors":[clean(x,180) for x in reader_errors if x][:3]}
    if isinstance(result,dict):
        report["result"]=pick(result,("ok","why","class","outcome","engine_kind","input","command","seed",
                    "decisions","inputs","inputs_applied","floor","act","hp","mod","final_act","heart_killed"))
        for name in ("hazards","resyncs"):
            if isinstance(result.get(name),list):report["result"][name+"_count"]=len(result[name])
        if isinstance(result.get("trace"),str) and result["trace"].splitlines():report["result"]["last_exception_line"]=clean(result["trace"].splitlines()[-1],300)
        if differences(result):report["difference_summary"]=differences(result)
    # Parse only a bounded amount of the message record. Keep last command and
    # allowed game metadata, never raw payloads / deck, RNG or save snapshots.
    last_cmd=None;last_state=None;last_screen=None
    for line in tail(run/"messages.ndjson",65536):
        try:m=json.loads(line)
        except ValueError:continue
        if not isinstance(m,dict):continue
        to=m.get("to_game")
        if isinstance(to,str):last_cmd=clean(to,200)
        elif isinstance(to,dict):
            c=to.get("command") or to.get("input")
            if isinstance(c,str):last_cmd=clean(c,200)
        fr=m.get("from_game")
        if isinstance(fr,dict):
            hint=state_hint(fr)
            if hint:
                last_state=hint
                if "screen_type" in last_state:last_screen=last_state["screen_type"]
    if last_cmd is not None:report["last_command"]=last_cmd
    if last_state:report["last_state"]=last_state
    if last_screen:report["last_screen"]=last_screen
    # Upstream normally stores divergence.json. Extract only bounded summary
    # fields / first scalar differences; do not export whole game state.
    for name in ("divergence.json","mismatch.json"):
        d=read_small_json(run/name)
        if not isinstance(d,dict):continue
        summary=pick(d,("why","reason","class","kind","command","input","floor","engine_kind"))
        summary.update(differences(d))
        report["difference_summary"]={**report.get("difference_summary",{}),**summary}
        hint=state_hint(d.get("game_message"))
        if hint:
            report["last_state"]=hint
            if "screen_type" in hint:report["last_screen"]=hint["screen_type"]
        break
    # Agent.log lines can explain which shadow comparison failed. Filter out raw
    # game-state JSON, job dumps and oversized lines, retain limited text.
    lines=[]
    for line in tail(run/"agent.log",32768)[-24:]:
        if len(line)>800 or any(term in line.casefold() for term in ("sb_pair_key","pair token","job.json","from_game","game_state")):continue
        # Don't expose complete JSON payload dumps.
        if line.count("{")>2 or line.count("[")>10:continue
        lines.append(clean(line,220))
    report["recent_agent_lines"]=lines[-10:]
    # Hard cap of ~10KiB even with weird UTF-8 text, never output giant logs.
    if len(json.dumps(report,ensure_ascii=False).encode())>12000:report.pop("recent_agent_lines",None)
    return report
