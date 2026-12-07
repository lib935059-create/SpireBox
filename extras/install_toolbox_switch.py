#!/usr/bin/env python3
"""Private Termux toolbox selector. Does not modify either toolbox itself."""
import os
from pathlib import Path
import shlex
import shutil
import stat
import subprocess
import sys
import tempfile
import time

HOME = Path.home()
PREFIX = Path(os.environ.get('PREFIX', '/nonexistent'))
BASH = PREFIX / 'bin/bash'
DIR = HOME / '.personal-toolbox'
MENU = DIR / 'menu.sh'
CMD = PREFIX / 'bin/toolbox-switch'
MODE = HOME / '.spire-toolbox/autostart.mode'
NAMES = ('ANGLER_TOOLBOX_AUTOSTART', 'SPIREBOX_AUTOSTART', 'PERSONAL_TOOLBOX_AUTOSTART')
MARK = NAMES[-1]
HOOK = '''# BEGIN PERSONAL_TOOLBOX_AUTOSTART
if [ -n "${BASH_VERSION:-}" ] && [ -z "${TMUX:-}" ] && [ -z "${PERSONAL_TOOLBOX_SESSION_GUARD:-}" ]; then
    case $- in
        *i*)
            export PERSONAL_TOOLBOX_SESSION_GUARD=1
            export ANGLER_SESSION_GUARD=1 SPIREBOX_SESSION_GUARD=1
            if [ -x "${PREFIX:-}/bin/toolbox-switch" ]; then
                "$PREFIX/bin/toolbox-switch"
            fi
            ;;
    esac
fi
# END PERSONAL_TOOLBOX_AUTOSTART
'''.encode()
MENU_BODY = r'''# PERSONAL_TOOLBOX_SWITCH_V1
export PERSONAL_TOOLBOX_SESSION_GUARD=1 ANGLER_SESSION_GUARD=1 SPIREBOX_SESSION_GUARD=1
pause() { read -r -p '按回车返回总菜单…' _ || exit 0; }
while true; do
  clear 2>/dev/null || true
  printf '\033[1;36m%s\033[0m\n' '══════════════════════════════════' '      ✦  个人工具箱 · v1.0' '══════════════════════════════════'
  printf '\033[1;35m%s\033[0m\n' ' 1. 🎣 钓鱼佬的工具箱（酒馆）'
  printf '\033[1;32m%s\033[0m\n' ' 2. ⚔  SpireBox（AI 爬塔）'
  printf '%s\n' ' 3. 启动 AI 后台自动待机' '' ' 0. 返回 Termux 命令行' '══════════════════════════════════'
  read -r -p '请选择 [0-3]：' opt || exit 0
  case "$opt" in
    1) if [ -f "$HOME/angler_toolbox.sh" ]; then
         bash "$HOME/angler_toolbox.sh" --skip-init
       else echo '未找到酒馆工具箱。'; pause; fi ;;
    2) if [ -x "$PREFIX/bin/spire-box" ]; then
         "$PREFIX/bin/spire-box"
       else echo '未找到 SpireBox。'; pause; fi ;;
    3) if [ -x "$PREFIX/bin/spire-box" ]; then
         "$PREFIX/bin/spire-box" --start
       else echo '未找到 SpireBox。'; fi
       pause ;;
    0) exit 0 ;;
    *) echo '无效选项'; pause ;;
  esac
done
'''

def strip(data, name):
    lines = data.splitlines(keepends=True)
    begin = ('# BEGIN '+name).encode()
    end = ('# END '+name).encode()
    a = [i for i,x in enumerate(lines) if x.rstrip(b'\r\n') == begin]
    b = [i for i,x in enumerate(lines) if x.rstrip(b'\r\n') == end]
    if not a and not b:
        return data
    if len(a)!=1 or len(b)!=1 or a[0]>=b[0]:
        raise ValueError('自启动标记重复或不完整：'+name)
    return b''.join(lines[:a[0]]+lines[b[0]+1:])

def regular(p):
    if p.is_symlink() or (p.exists() and not p.is_file()):
        raise ValueError('为保护文件，未修改非普通文件：'+str(p))

def read(p):
    regular(p)
    return p.read_bytes() if p.exists() else None

def atomic(p,data,mode):
    if data is None:
        p.unlink(missing_ok=True)
        return
    p.parent.mkdir(parents=True,exist_ok=True)
    fd,tmp=tempfile.mkstemp(prefix='.toolbox-switch-',dir=p.parent)
    try:
        with os.fdopen(fd,'wb') as f:
            f.write(data)
        os.chmod(tmp,mode)
        os.replace(tmp,p)
    finally:
        if os.path.exists(tmp): os.unlink(tmp)

def checked_shell(data):
    subprocess.run([str(BASH),'-n'],input=data,check=True)

def main():
    if not BASH.is_file():
        raise ValueError('请在 Termux 的 Bash 环境中运行。')
    disable = sys.argv[1:] == ['--disable']
    if sys.argv[1:] not in ([],['--disable']):
        raise ValueError('仅支持安装或 --disable 关闭总菜单自启。')
    if not disable and (not (HOME/'angler_toolbox.sh').is_file() or not (PREFIX/'bin/spire-box').is_file()):
        raise ValueError('没有找到两个已安装的工具箱，未修改配置。')
    if DIR.is_symlink(): raise ValueError('个人工具箱目录为符号链接，已取消。')
    profiles=[HOME/n for n in ('.bash_profile','.bash_login','.profile')]
    login=next((p for p in profiles if p.exists() or p.is_symlink()),profiles[0])
    rc=HOME/'.bashrc'
    targets={rc,login}
    changes={}
    for p in [rc]+profiles:
        before=read(p)
        if before is None and (disable or p not in targets): continue
        after=before or b''
        for name in ([MARK] if disable else NAMES):
            after=strip(after,name)
        if not disable and p in targets:
            # Place at the end; the guard prevents duplicate menu if login sources .bashrc.
            after=after+(b'' if not after or after.endswith(b'\n') else b'\n')+HOOK
        if after!=before:
            checked_shell(after)
            changes[p]=(before,after,stat.S_IMODE(p.stat().st_mode) if p.exists() else 0o600)
    if not disable:
        mode=read(MODE)
        if mode is not None: changes[MODE]=(mode,None,stat.S_IMODE(MODE.stat().st_mode))
        shebang=('#!'+str(BASH)+'\n').encode()
        for p,data in ((MENU,shebang+MENU_BODY.encode()),(CMD,shebang+(' # PERSONAL_TOOLBOX_SWITCH_V1\nexec '+shlex.quote(str(BASH))+' "$HOME/.personal-toolbox/menu.sh" "$@"\n').encode())):
            before=read(p)
            if before is not None and b'PERSONAL_TOOLBOX_SWITCH_V1' not in before:
                raise ValueError('已有其他同名工具，为保护文件未覆盖：'+str(p))
            checked_shell(data)
            changes[p]=(before,data,stat.S_IMODE(p.stat().st_mode) if p.exists() else 0o700)
    # Back up all touched files first, including old individual autostart settings.
    DIR.mkdir(mode=0o700,exist_ok=True)
    backup=DIR/'backups'/str(time.time_ns())
    backup.mkdir(mode=0o700,parents=True)
    for i,(p,(before,after,mode)) in enumerate(changes.items()):
        if before is not None: atomic(backup/(str(i)+'-'+p.name),before,0o600)
        with (backup/'manifest.txt').open('a') as f:
            f.write(f'{i}\t{p}\t{mode:o}\t'+('existed' if before is not None else 'new')+'\n')
    applied=[]
    try:
        for p,(before,after,mode) in changes.items():
            atomic(p,after,0o700 if p in (MENU,CMD) else mode)
            applied.append(p)
    except BaseException:
        for p in reversed(applied):
            before,_,mode=changes[p]
            atomic(p,before,mode)
        raise
    print('原配置备份：',backup)
    if disable:
        print('已关闭总菜单自启；两个工具箱仍可手动打开。原来各自的自启保持关闭。')
    else:
        print('个人工具箱安装成功！新建 Termux 终端会话时自动显示总菜单。')
        print('旧的 Bash 菜单自启已关闭；不会停止当前 AI 或酒馆进程。')
        print('立即体验：toolbox-switch')

if __name__=='__main__':
    try: main()
    except (OSError,ValueError,subprocess.CalledProcessError) as e:
        sys.exit('操作未完成：'+str(e))
