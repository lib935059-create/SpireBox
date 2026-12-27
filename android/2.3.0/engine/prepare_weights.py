"""Install pinned NumPy data only. Keep 2.2.8's exact layout and reusable RAM buffer."""
from pathlib import Path
import os, json, hashlib
import numpy as np

FILES = {
    'w_p3c10':(51116438,'ada7f1b2aa89c7a0f372dacf009a5b7210c752bd063176decd56af7b41f828e0','地图估值'),
    'v_c10':(51112750,'9931d046bd5697b9e247a0b8a2473b7d5de78d3720b35dd230c6f2e714daaffb','战斗估值')
}

def prepare(folder,status):
    base=Path(folder)
    for name,(expected,checksum,label) in FILES.items():
        dest=base/name
        raw=dest/'agent.npz'
        cache=dest/'agent.bin'
        tmp=dest/'agent.bin.part'
        meta=json.loads((dest/'agent.json').read_text(encoding='utf-8'))
        info=meta['mobile_v1']
        tmp.unlink(missing_ok=True)
        if not raw.is_file():
            if not cache.is_file() or cache.stat().st_size!=info['nbytes']:return False
            continue # Pool checks the digest before first inference.
        status('checking','正在准备'+label+'，首次加载稍慢…')
        if raw.stat().st_size!=expected:raise ValueError('wrong export length')
        with raw.open('rb') as f:
            if hashlib.file_digest(f,'sha256').hexdigest()!=checksum:raise ValueError('unexpected NPZ digest')
        digest=hashlib.sha256()
        try:
            with np.load(raw,allow_pickle=False) as z,tmp.open('wb') as out:
                if set(z.files)!=set(meta['arrays']):raise ValueError('wrong set of tensors')
                for k,spec in sorted(meta['arrays'].items()):
                    a=z[k]
                    if list(a.shape)!=spec['shape'] or a.dtype!=np.dtype(spec['dtype']) or a.dtype.kind not in 'fi':
                        raise ValueError('wrong tensor metadata')
                    pad=bytes(-out.tell()%64)
                    data=a.tobytes(order='F' if k.endswith('.weight') and a.ndim==2 else 'C')
                    out.write(pad);out.write(data)
                    digest.update(pad);digest.update(data)
                    del a,data
                if out.tell()!=info['nbytes'] or digest.hexdigest()!=info['sha256']:
                    raise ValueError('conversion mismatch')
                out.flush();os.fsync(out.fileno())
            os.replace(tmp,cache)
            raw.unlink()
        finally:
            tmp.unlink(missing_ok=True)
    return True
