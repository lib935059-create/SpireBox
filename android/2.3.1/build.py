"""Build the unsigned package from the app shell and unmodified binary dependencies."""
import hashlib, struct, sys, copy
from pathlib import Path
from zipfile import ZipFile,ZipInfo,ZIP_DEFLATED

ROOT=Path(__file__).resolve().parent
BASE_SHA='8630f321636ffcc74beb6a5ad9a1804a43da2d3ea7613e335ac0fcdc1d692ca2'
STAMP=(2026,12,27,0,0,0)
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


def package(base,build):
    data=base.read_bytes()
    if hashlib.sha256(data).hexdigest()!=BASE_SHA:
        raise ValueError("Expected the signed 2.3.0 package")
    with ZipFile(build/'linked.apk') as linked:
        manifest=linked.read('AndroidManifest.xml')
    changes={'classes.dex':(build/'dex/classes.dex').read_bytes(),'AndroidManifest.xml':manifest,
             'assets/app.html':(ROOT/'assets/app.html').read_bytes()}
    with ZipFile(base) as shared, ZipFile(build/'unsigned.apk','w') as out:
        for item in shared.infolist():
            if item.filename in changes:
                out.writestr(ZipInfo(item.filename,STAMP),changes.pop(item.filename),
                             compress_type=ZIP_DEFLATED,compresslevel=9)
            else:
                reuse(out,data,item)
    if changes:
        raise ValueError("Missing required shell entries")

if __name__=='__main__':
    package(*map(Path,sys.argv[1:]))
