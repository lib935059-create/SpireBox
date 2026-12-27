"""Reproduce a signed release without putting a private key or a second APK in Git."""
from pathlib import Path
import hashlib
import json
import sys


BASE_SHA="8630f321636ffcc74beb6a5ad9a1804a43da2d3ea7613e335ac0fcdc1d692ca2"
TARGET="SpireBox-2.3.1-arm64.apk"

def verified(data,sha):
    if hashlib.sha256(data).hexdigest()!=sha:
        raise ValueError("SHA-256 mismatch")
    return data

def assemble(base,manifest):
    spec=json.loads(manifest.read_text())
    if spec['name']!=TARGET or spec['base']!=BASE_SHA:
        raise ValueError("Unexpected release")
    streams={'base':verified(base.read_bytes(),BASE_SHA)}
    patch=bytearray()
    for i,sha in enumerate(spec['parts']):
        patch.extend(verified((manifest.parent/f'part-{i:02d}.bin').read_bytes(),sha))
    pos=0
    out=bytearray()
    for start,end,key,src in spec['ranges']:
        gap=start-len(out)
        if gap<0 or start>=end or src<0 or src+end-start>len(streams[key]):
            raise ValueError("Invalid range")
        out.extend(patch[pos:pos+gap])
        pos+=gap
        out.extend(streams[key][src:src+end-start])
    out.extend(patch[pos:])
    if len(out)!=spec['size']:
        raise ValueError("Length mismatch")
    Path(TARGET).write_bytes(verified(out,spec['sha256']))
    print(spec['sha256'],TARGET)

if __name__=='__main__':
    assemble(Path(sys.argv[1]),Path(sys.argv[2]))
