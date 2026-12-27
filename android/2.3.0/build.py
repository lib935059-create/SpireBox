"""Build the unsigned package from the app shell and unmodified binary dependencies."""
import hashlib, io, struct, sys, copy
from pathlib import Path
from zipfile import ZipFile,ZipInfo,ZIP_DEFLATED
from core_repack import core

ROOT=Path(__file__).resolve().parent
BASE_SHA='80ca15bbc8a6be7c043636a1a443577c2bbc6b89a5d90d2904044608c87c8211'
OLD_SHA='d9a61d91edf00759113b5374499de22d3b74ba44472f43cfffbb6b674a4d7c0d'
WEIGHTS={'models/pi3c10/agent.npz','models/w_p3c10/agent.bin','models/v_c10/agent.bin'}
STAMP=(2026,12,27,0,0,0)

def shrink(z,name):
    buf=io.BytesIO()
    live=name=='assets/sts1live.bin'
    with ZipFile(io.BytesIO(z.read(name))) as old, ZipFile(buf,'w') as new:
        for item in old.infolist():
            path=item.filename
            if path in WEIGHTS: continue
            data=(ROOT/'engine'/path).read_bytes() if live and path=='sb_engine.py' else old.read(item)
            new.writestr(ZipInfo(path,STAMP),data,compress_type=ZIP_DEFLATED,compresslevel=9)
        if live:
            new.writestr(ZipInfo('prepare_weights.py',STAMP),(ROOT/'engine/prepare_weights.py').read_bytes(),compress_type=ZIP_DEFLATED,compresslevel=9)
    return buf.getvalue()

def offset(data,f):
    return f.header_offset+30+sum(struct.unpack_from('<HH',data,f.header_offset+26))

def reuse(out,data,item):
    # Preserve the original compressed stream for the shared native libraries.
    start=offset(data,item)
    f=copy.copy(item)
    f.extra=b''
    f.flag_bits=0
    f.header_offset=out.fp.tell()
    out.fp.write(f.FileHeader(False))
    out.fp.write(data[start:start+f.compress_size])
    out.filelist.append(f)
    out.NameToInfo[f.filename]=f
    out.start_dir=out.fp.tell()
    out._didModify=True

def package(base,previous,build):
    data=base.read_bytes()
    if hashlib.sha256(data).hexdigest()!=BASE_SHA or hashlib.sha256(previous.read_bytes()).hexdigest()!=OLD_SHA:
        raise ValueError("Check binary dependencies")
    with ZipFile(build/'linked.apk') as linked:
        manifest=linked.read('AndroidManifest.xml')
    changes={'classes.dex':(build/'dex/classes.dex').read_bytes(),'AndroidManifest.xml':manifest,
             'assets/app.html':(ROOT/'assets/app.html').read_bytes(),
             'assets/sb_engine.py':(ROOT/'assets/sb_engine.py').read_bytes()}
    with ZipFile(base) as shared, ZipFile(previous) as old, ZipFile(build/'unsigned.apk','w') as out:
        for item in old.infolist():
            name=item.filename
            if name.startswith('META-INF/'): continue
            if name=='assets/core.bin':
                if old.read(name)!=shared.read(name): raise ValueError("core mismatch")
                out.writestr(ZipInfo(name,STAMP),core(base),compress_type=ZIP_DEFLATED,compresslevel=7)
                continue
            if name in ('assets/sts1lab.bin','assets/sts1live.bin'):
                payload=shrink(old,name)
            elif name in changes:
                payload=changes[name]
            elif name in shared.NameToInfo and item.CRC==shared.getinfo(name).CRC and shared.read(name)==old.read(name):
                reuse(out,data,shared.getinfo(name))
                continue
            else:
                payload=old.read(item)
            out.writestr(ZipInfo(name,STAMP),payload,compress_type=item.compress_type,compresslevel=9)

if __name__=='__main__':
    package(*map(Path,sys.argv[1:]))
