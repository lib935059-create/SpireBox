"""Create an APK transport delta after signing and verifying locally."""
import hashlib, json, sys
from pathlib import Path
from zipfile import ZipFile
from build import offset
from assemble_release import verified,BASE_SHA,TARGET
from core_repack import core,raw

def sha(b):
    return hashlib.sha256(b).hexdigest()

def create(base,apk,target,chunk):
    target.mkdir(parents=True,exist_ok=True)
    b=verified(base.read_bytes(),BASE_SHA)
    a=apk.read_bytes()
    library=raw(core(base))
    pos=0
    blocks=[]
    patch=bytearray()
    with ZipFile(apk) as new, ZipFile(base) as old:
        for f in sorted(new.infolist(),key=lambda f:f.header_offset):
            start=offset(a,f)
            end=start+f.compress_size
            if f.filename=='assets/core.bin':
                verified(a[start:end],sha(library))
                key,src='core',0
            elif f.filename in old.NameToInfo:
                other=old.getinfo(f.filename)
                key,src='base',offset(b,other)
                if f.compress_size!=other.compress_size or a[start:end]!=b[src:src+other.compress_size]:
                    continue
            else:
                continue
            if end<=start: continue
            patch.extend(a[pos:start])
            blocks.append((start,end,key,src))
            pos=end
    patch.extend(a[pos:])
    hashes=[]
    for i in range(0,len(patch),chunk):
        part=patch[i:i+chunk]
        (target/f'part-{len(hashes):02d}.bin').write_bytes(part)
        hashes.append(sha(part))
    doc=dict(name=TARGET,revision=1,base=BASE_SHA,sha256=sha(a),size=len(a),core=sha(library),parts=hashes,ranges=blocks)
    (target/'publish.json').write_text(json.dumps(doc,separators=(',',':'))+'\n')
    print("Transport size",len(patch),"parts",len(hashes),"ranges",len(blocks))

if __name__=='__main__':
    create(Path(sys.argv[1]),Path(sys.argv[2]),Path(sys.argv[3]),int(sys.argv[4]) if len(sys.argv)>4 else 524288)
