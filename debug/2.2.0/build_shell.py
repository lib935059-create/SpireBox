"""Rebuild the Java shell against the SDK; keep resources from the original Pilot APK."""
import os
from pathlib import Path
import re
import subprocess
from tempfile import TemporaryDirectory
from zipfile import ZipFile


def sdk_paths():
    home = os.getenv('ANDROID_HOME') or os.getenv('ANDROID_SDK_ROOT')
    if not home:
        raise RuntimeError('Set ANDROID_HOME to an Android SDK with platform 35+ and build-tools 35+')
    sdk = Path(home)
    platforms = [p for p in (sdk / 'platforms').glob('android-*/android.jar')
                 if p.parent.name[8:].isdigit() and int(p.parent.name[8:]) >= 35]
    tools = [p for p in (sdk / 'build-tools').glob('*')
             if re.fullmatch(r'[0-9]+\.[0-9]+\.[0-9]+', p.name) and int(p.name.split('.')[0]) >= 35]
    if not platforms or not tools:
        raise RuntimeError('Need Android platform 35+ and stable SDK build-tools 35+')
    jar = max(platforms, key=lambda p: int(p.parent.name[8:]))
    bt = max(tools, key=lambda p: tuple(map(int, p.name.split('.'))))
    return jar, bt / ('aapt2.exe' if os.name == 'nt' else 'aapt2'), bt / 'lib' / 'd8.jar'


def notify_id(resources):
    ids = set(re.findall(r'\bresource\s+(0x[0-9a-fA-F]{8})\s+(?:[^\s:]+:)?drawable/notify\b', resources))
    if len(ids) != 1:
        raise RuntimeError('Expected a single drawable/notify in the Pilot resource table')
    return ids.pop()


def compile_shell(base):
    jar, aapt, d8 = sdk_paths()
    for path in [jar, aapt, d8]:
        if not path.is_file():
            raise FileNotFoundError(path)
    with ZipFile(base) as old:
        if [n for n in old.namelist() if re.fullmatch(r'classes\d*\.dex', n)] != ['classes.dex']:
            raise RuntimeError('Unexpected Pilot APK layout')
        raw = old.read('classes.dex')
        for component in (b'MainActivity', b'EngineService', b'Sts1LiveService'):
            if b'Lio/spirebox/mobile/' + component + b';' not in raw:
                raise RuntimeError('Unexpected Pilot Java namespace or entry point')
    dump = subprocess.check_output([aapt, 'dump', 'resources', base], encoding='utf-8')
    icon = notify_id(dump)
    with TemporaryDirectory() as tmp:
        work = Path(tmp)
        classes, dex = work / 'classes', work / 'dex'
        classes.mkdir()
        dex.mkdir()
        res = work / 'R.java'
        res.write_text('package io.spirebox.mobile; final class R { static final class drawable { '
                       'static final int notify = ' + icon + '; } }', encoding='ascii')
        sources = sorted(Path('dual/live-apk/src').glob('*.java'))
        subprocess.run(['java', '-m', 'jdk.compiler/com.sun.tools.javac.Main',
                        '-encoding', 'UTF-8', '-source', '8', '-target', '8', '-proc:none',
                        '-bootclasspath', jar, '-d', classes, res, *sources], check=True)
        subprocess.run(['java', '-cp', d8, 'com.android.tools.r8.D8', '--release',
                        '--lib', jar, '--min-api', '28', '--output', dex,
                        *sorted(classes.rglob('*.class'))], check=True)
        if len(list(dex.glob('*.dex'))) != 1:
            raise RuntimeError('Expected a single DEX')
        data = (dex / 'classes.dex').read_bytes()
        for marker in [b'backgroundGuideSeen', b'SB_STS1_RESTORED', b'sts1-live-v7',
                       b'Lio/spirebox/mobile/MainActivity;', b'SpireBox-209']:
            if marker not in data:
                raise RuntimeError('Rebuilt DEX missing ' + marker.decode())
        return data
