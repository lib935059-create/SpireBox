"""Fail a settings-only release if it changes a model, MOD, library or other asset."""
from pathlib import Path
import sys
from zipfile import ZipFile

root=Path(__file__).resolve().parents[1]
with ZipFile(sys.argv[1]) as old,ZipFile(sys.argv[2]) as current:
    if current.namelist()!=old.namelist() or current.testzip() is not None:
        raise ValueError("Unexpected APK entries or bad CRC")
    updated={name for name in current.namelist() if current.read(name)!=old.read(name)}
    if updated!={"AndroidManifest.xml","classes.dex","assets/app.html"}:
        raise ValueError(f"Unexpected changes {updated}")
    if current.read("assets/app.html")!=(root/"assets/app.html").read_bytes():
        raise ValueError("Packaged dashboard differs from tracked HTML")
    dex=current.read("classes.dex")
    for item in (b"sts1-live-vD",b".installed230",b"sts1-private-pair-v3",
                 b"deviceFamily",b"guideChoice",b"returnToGuide",b"SpireBox-231"):
        if item not in dex:
            raise ValueError(f"Missing expected identifier {item}")
    print("Unchanged APK entries",len(current.namelist())-len(updated))
