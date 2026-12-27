"""Repack the unmodified offline Python runtime into a single APK deflate stream."""
from io import BytesIO
from zipfile import ZipFile,ZipInfo
import hashlib, zlib,sys
from pathlib import Path

def core(apk):
    with ZipFile(apk) as z: old=z.read("assets/core.bin")
    target=BytesIO()
    with ZipFile(BytesIO(old)) as src, ZipFile(target,'w') as out:
        for f in src.infolist():
            item=ZipInfo(f.filename,(2024,1,1,0,0,0))
            item.create_system=3
            item.external_attr=0o600<<16
            out.writestr(item,src.read(f))
    return target.getvalue()
def raw(b):
    comp=zlib.compressobj(7,zlib.DEFLATED,-15)
    return comp.compress(b)+comp.flush()
if __name__=='__main__':
    b=core(sys.argv[1]); c=raw(b)
    Path(sys.argv[2]).write_bytes(c)
    print(zlib.ZLIB_RUNTIME_VERSION,len(b),len(c),hashlib.sha256(c).hexdigest())
