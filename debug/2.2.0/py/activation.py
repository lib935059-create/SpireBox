"""One-time, session-scoped user authorization before any fresh-run START."""
from pathlib import Path
import os,stat,time

MARKER="activate.user"

def await_user(out,session,reader,status,timeout=90):
    marker=Path(out)/MARKER
    expected=(session+"\n").encode("ascii")
    def ensure_fresh():
        if reader.error:raise ValueError(reader.error)
        if reader.in_run or not reader.menu_fresh:
            reader.error="Fresh game menu changed before user activation"
            raise ValueError(reader.error)
    def fail(message):
        if not reader.error:reader.error=message
        raise ValueError(reader.error)
    ensure_fresh()
    if marker.exists() or marker.is_symlink():
        fail("Activation marker existed before user authorization")
    status("awaiting_user","游戏已认证。请在控制台、小窗或通知点击开始自动（90秒内）。")
    deadline=time.monotonic()+timeout
    while True:
        ensure_fresh()
        try:
            fd=os.open(marker,os.O_RDONLY|os.O_NOFOLLOW|os.O_NONBLOCK)
        except FileNotFoundError:
            fd=None
        except OSError:
            fail("Invalid activation marker")
        if fd is not None:
            try:
                if not stat.S_ISREG(os.fstat(fd).st_mode):fail("Invalid activation marker")
                value=os.read(fd,len(expected)+1)
            finally:os.close(fd)
            if value!=expected:fail("Invalid activation marker")
            ensure_fresh()
            try:marker.unlink()
            except OSError:fail("Cannot consume activation marker")
            ensure_fresh()
            return
        if time.monotonic()>=deadline:fail("User activation timed out")
        time.sleep(0.1)
