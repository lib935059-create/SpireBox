"""Single-session local CommunicationMod transport. Run in its own isolated service process.
No game-state translation and no access to STS2. Upstream sts_bridge does the work.
"""
import argparse
import hashlib
import hmac
import json
import os
from pathlib import Path
import re
import secrets
import socket
import sys
import time

PORT = 47801
PREFIX = b"SB-STS1/6 "
TOKEN_RE = re.compile(r"[0-9a-f]{64}")
MAX_STATE = 8 * 1024 * 1024
RECOVERY_TRANSPORT = "authenticated-canon-v1"
CANON_FIELDS_DIGEST = "0x4b9152661de77e4c"
CANON_FIELDS_SHA = "0604b4325eef45626a9210212bf4745d73fbdb5cabbaa68b92b46fb3645464b9"

def token_file(path):
    """Generate one private 256-bit key; refuse overwrite (re-pair explicitly)."""
    path=Path(path)
    key=secrets.token_hex(32)
    fd=os.open(path, os.O_CREAT|os.O_EXCL|os.O_WRONLY, 0o600)
    with os.fdopen(fd,"w",encoding="ascii") as file:
        file.write(key+"\n")
    return key

def proof(key, message):
    return hmac.new(key, message, hashlib.sha256).hexdigest().encode("ascii")

def authenticate(conn, key, *, ascension, final_act, seed):
    """Mutual proof binds both fresh nonces and exact requested run mode/seed."""
    conn.settimeout(5)
    n=secrets.token_hex(32).encode("ascii")
    mode=f"{ascension} {int(final_act)} {seed}".encode("ascii")
    conn.sendall(PREFIX+b"SERVER "+n+b" "+mode+b"\n")
    buf=bytearray()
    for _ in range(512):
        char=conn.recv(1)
        if not char:
            raise EOFError("pairing closed")
        if char==b"\n":
            break
        buf.extend(char)
    else:
        raise ValueError("oversized pairing")
    m=re.fullmatch(rb"SB-STS1/6 CLIENT ([0-9a-f]{64}) ([0-9a-f]{64})", buf)
    params=n+b":"+m[1]+b":"+mode.replace(b" ",b":") if m else b""
    if not m or not hmac.compare_digest(m[2],proof(key,b"client:"+params)):
        raise ValueError("pairing failed: upgrade or re-pair the game Mod")
    conn.sendall(PREFIX+b"OK "+proof(key,b"server:"+params)+b"\n")
    conn.settimeout(120)

class BoundedStates:
    """Link reads newline JSON from stdin; cap each state before parsing it."""
    def __init__(self, stream):
        self.stream=stream
    def readline(self):
        line=self.stream.readline(MAX_STATE+1)
        if len(line)>MAX_STATE or (line and not line.endswith(b"\n")):
            raise ValueError("oversized or truncated game state")
        return line.decode("utf-8",errors="strict")

def validate_job(path):
    path=Path(path).resolve()
    job=json.loads(path.read_text())
    if not (
      job.get("mode")=="shadow"
      and job.get("policy")=="net"
      and job.get("search")=="off"
      and job.get("character","ironclad")=="ironclad"
      and type(job.get("ascension")) is int and 0<=job["ascension"]<=20
      and job.get("stop")=="none"
      and type(job.get("final_act")) is bool
      and isinstance(job.get("seed"),str) and re.fullmatch(r"[A-Z0-9]{1,20}",job["seed"])
      and job.get("predict") is False
      and Path(job["model"]).name=="pi3c10"
      and job.get("recover")=="always"
      and job.get("recovery_transport")==RECOVERY_TRANSPORT
      and job.get("canonical_fields_digest")==CANON_FIELDS_DIGEST
      and job.get("canonical_fields_sha256")==CANON_FIELDS_SHA
      and not any(job.get(key) for key in ("attach","resume","advisor","actions","rng_fix","w_model","v_model",
                  "canon_port","recover_check","recover_adopt_every","refusal_resync"))
    ):
        raise ValueError("only explicit fresh Ironclad pi3c10 A0–A20 / greedy authenticated canonical jobs supported")
    from sts_env._native import canonical_fields_json
    fields,digest=canonical_fields_json()
    if digest!=CANON_FIELDS_DIGEST or hashlib.sha256(fields.encode("utf-8")).hexdigest()!=CANON_FIELDS_SHA:
        raise ValueError("canonical fields schema mismatch")
    from sts_bridge.seeds import get_long
    if get_long(job["seed"])!=job.get("seed_long"):
        raise ValueError("run seed mismatch")
    # No paths are accepted from the peer. Verify the exact v1.8.1 pi3c10 export
    # even when this transport is used outside the APK's own validated importer.
    model=Path(job["model"]).resolve()
    for name, expected in (
        ("agent.json", "226ba17115712bf5419be34117cd9790858f21f42f86ebe576f33b794f029cfd"),
        ("agent.npz", "c2013b6a9f78f9ae303b4f5d781064c20a7915caa0cbe88c8f6d22eff7f91a65"),
    ):
        with (model/name).open("rb") as stream:
            if hashlib.file_digest(stream, "sha256").hexdigest()!=expected:
                raise ValueError("wrong pi3c10 export: "+name)
    Path(job["out"]).mkdir(parents=True,exist_ok=True)
    return path

def serve_once(job_path, key_hex, *, status=lambda *args: None, accepted_timeout=120):
    """Bind only 127.0.0.1. Host/app must supply own validated pi3c10 files.
    accepted_timeout=None is reserved for the initial user-started Android wait.
    This affects accept() only. Authentication and in-game I/O remain bounded.
    No worker subprocess required, so an embedded Python service can use this.
    This function exclusively owns stdio during the run; invoke in a dedicated process.
    """
    job_path=validate_job(job_path)
    job=json.loads(job_path.read_text())
    if not TOKEN_RE.fullmatch(key_hex):
        raise ValueError("token must be lowercase hex of 32 random bytes")
    key=bytes.fromhex(key_hex)
    from sts_bridge import agent
    # Don't start socket or game actions without loading runtime successfully.
    from sts_env._native import EngineEpisode, EnvEpisode  # noqa F401
    with socket.socket(socket.AF_INET,socket.SOCK_STREAM) as server:
        server.setsockopt(socket.SOL_SOCKET,socket.SO_REUSEADDR,1)
        server.bind(("127.0.0.1",PORT))
        server.listen(1)
        status("waiting")
        deadline=None if accepted_timeout is None else time.monotonic()+accepted_timeout
        rejected=0
        # Only one authenticated connection consumes this explicitly started
        # service. Stale/unauthenticated probes cannot start a run.
        while True:
            remaining=None if deadline is None else deadline-time.monotonic()
            if remaining is not None and remaining<=0:
                raise TimeoutError("No authenticated game connection before deadline")
            server.settimeout(remaining)
            conn,_=server.accept()
            try:
                authenticate(conn,key,ascension=job["ascension"],final_act=job["final_act"],seed=job["seed"])
                break
            except (ValueError,EOFError,OSError):
                conn.close()
                status("pair_rejected")
                rejected+=1
                if rejected>=5:
                    raise ValueError("Repeated pairing failures; update game Mod or re-pair")
        with conn:
            status("connected")
            inp=conn.makefile("rb")
            out=conn.makefile("w",encoding="utf-8",newline="\n",buffering=1)
            previous=(sys.stdin,sys.stdout,sys.argv)
            try:
                sys.stdin=BoundedStates(inp)
                sys.stdout=out
                sys.argv=["sts_bridge.agent",str(job_path)]
                return agent.main()
            finally:
                try:
                    conn.shutdown(socket.SHUT_RDWR)
                except OSError:
                    pass
                sys.stdin,sys.stdout,sys.argv=previous
                try: out.close()
                except OSError: pass
                inp.close()
                status("closed")

def main():
    p=argparse.ArgumentParser()
    p.add_argument("job")
    p.add_argument("--token-file",required=True,type=Path)
    args=p.parse_args()
    key=args.token_file.read_text(encoding="ascii").strip()
    return serve_once(args.job,key,status=lambda value:print("transport: "+value,file=sys.stderr,flush=True))

if __name__=="__main__":
    raise SystemExit(main())
