"""Read-only, offline Apotheosis W and V tracker. No socket besides the paired HUD."""
from pathlib import Path
import math, json, hashlib, threading
import numpy as np
from sts_bridge.net import Net
from sts_bridge import wtrack

class PagedTable:
    """Compute the same float32 embeddings as Net.assemble_weight, in pages of 32 rows."""
    BLOCK=32
    CHUNK=256
    def __init__(self,spec,a,d):
        self.d=d
        ple={k:np.asarray(a['encoder.tables.ple_'+k],np.float32) for k in spec['ple']}
        codes={k:ple[k] @ np.asarray(a[p],np.float32) for k,p in spec['code_param'].items()}
        rows=spec['rows']
        self.segment=np.empty(rows,np.int16)
        self.parts=[]
        lo=1
        for seg in spec['segments']:
            param=np.asarray(a[seg['param']],np.float32)
            kind=seg['kind']
            if kind=='cat': left,right=param,None
            elif kind=='flag': left,right=param[None],None
            elif kind=='num':
                cls=seg['cls']
                left,right=(codes[cls],param.T) if cls in codes else (ple[cls],param)
            else: raise ValueError('unknown embedding segment')
            self.segment[lo:lo+len(left)]=len(self.parts)
            self.parts.append((lo,left,right))
            lo+=len(left)
        if lo!=rows:raise ValueError('wrong embedding table size')
        self.slots=np.empty(rows,np.int32)
        self.cache=np.empty((self.CHUNK*self.BLOCK+1,d),np.float32)
        self.cache[0]=0
        self.indices=np.arange(len(self.cache),dtype=np.int32)
        self._reset()
    def _reset(self):
        self.slots.fill(-1)
        self.slots[0]=0
        self.next=1
    def _read(self,ids):
        loc=self.slots[ids]
        empty=loc<0
        if not empty.any():return self.cache[loc]
        missing=np.unique(ids[empty])
        if self.next+len(missing)*self.BLOCK>len(self.cache):
            self._reset()
            missing=np.unique(ids)
        for r in missing:
            if self.slots[r]>=0:continue
            lo,left,right=self.parts[self.segment[r]]
            start=((int(r)-lo)//self.BLOCK)*self.BLOCK
            values=left[start:start+self.BLOCK]
            if right is not None:values=values@right
            end=self.next+len(values)
            self.cache[self.next:end]=values
            self.slots[lo+start:lo+start+len(values)]=self.indices[self.next:end]
            self.next=end
        return self.cache[self.slots[ids]]
    def __getitem__(self,ids):
        ids=np.asarray(ids)
        flat=ids.reshape(-1)
        if flat.size<=self.CHUNK:
            return self._read(flat).reshape(ids.shape+(self.d,))
        out=np.empty((flat.size,self.d),np.float32)
        for i in range(0,flat.size,self.CHUNK):
            out[i:i+self.CHUNK]=self._read(flat[i:i+self.CHUNK])
        return out.reshape(ids.shape+(self.d,))

class Pool:
    """A decision never needs both models. Only one unquantized file occupies the shared buffer."""
    names={'map_screen':'w_p3c10','turn_start':'v_c10'}
    def __init__(self,path,schema):
        self.base=path
        self.schema=schema
        # Link reads a display toggle on its own thread. Never free a buffer being read.
        self.lock=threading.RLock()
        self.checked=set()
        self.release()
    def release(self):
        self.role=self.model=self.buf=None
    def load(self,role):
        if self.role==role:return self.model
        self.model=self.role=None
        path=self.base/self.names[role]
        try:
            problem=wtrack.refusal(path,role)
            if problem:raise ValueError(problem)
            cfg=json.loads((path/'agent.json').read_text())
            problem=Net.schema_problem(cfg,self.schema)
            if problem:raise ValueError(problem)
            meta=cfg['mobile_v1']
            n=meta['nbytes']
            if n!=58118528:raise ValueError('unexpected W/V buffer size')
            if self.buf is None:self.buf=np.empty(n,dtype=np.uint8)
            with (path/'agent.bin').open('rb') as f:
                if f.readinto(self.buf)!=n or f.read(1):raise ValueError('incomplete W/V data')
            if role not in self.checked:
                if hashlib.sha256(memoryview(self.buf)).hexdigest()!=meta['sha256']:raise ValueError('bad W/V checksum')
                self.checked.add(role)
            arrays={}
            pos=0
            for key,desc in sorted(cfg['arrays'].items()):
                pos=(pos+63)&~63
                shape=tuple(desc['shape'])
                order='F' if key.endswith('.weight') and len(shape)==2 else 'C'
                dt=np.dtype(desc['dtype'])
                if dt.kind not in 'fi':raise ValueError('bad W/V dtype')
                arr=np.ndarray(shape,dtype=dt,buffer=self.buf,offset=pos,order=order)
                arrays[key]=arr
                pos+=arr.nbytes
            if pos!=n:raise ValueError('W/V layout mismatch')
            self.model=Net(cfg,arrays,table_factory=PagedTable)
            self.role=role
            return self.model
        except Exception:
            self.release()
            raise

class Slot:
    # Copy just the input layout from the verified pi3c10. Do not retain the preflight policy.
    _table=Net._table
    map_screen=Net.map_screen
    def __init__(self,pool,role,layout):
        self.pool=pool
        self.role=role
        self.col,self.shapes,self.verb,self.lay_verb,self.enum=layout
    def forward(self,obs,mask,stack):
        _,z=self.pool.load(self.role).forward(obs,mask,stack=stack)
        if not math.isfinite(float(z)):raise ValueError('invalid W/V output')
        return None,z

class MobileTrack(wtrack.WTrack):
    enabled=False
    in_fight=False
    def _turn_start(self,sc):
        self.in_fight=int(sc[self.col_turn])>0
        return super()._turn_start(sc)
    def decision(self,sh):
        with self.net.pool.lock:
            if not self.enabled:
                # Track the turn boundary while hidden so enabling mid-turn never scores a later hand.
                try:self._turn_start(np.asarray(sh.observation()['scalars']).reshape(-1))
                except Exception:pass
                return None
            p=super().decision(sh)
            if self.failed:self.net.pool.release()
            return p

    def finish(self,result):
        with self.net.pool.lock:
            try:super().finish(result)
            finally:self.net.pool.release()

class WinSession:
    def __init__(self,models,schema,policy):
        self.layout=(policy.col,policy.shapes,policy.verb,policy.lay_verb.copy(),policy.enum)
        self.pool=Pool(Path(models),schema)
        self.track=None
        self.supported=self.enabled=False
    def begin(self,job,enabled,asc,heart):
        with self.pool.lock:
            self.pool.release()
            self.track=None
            self.supported=enabled is not None
            self.enabled=bool(enabled)
            self.asc,self.heart=int(asc),int(heart)
            if self.supported:
                job.update(w_model=str(self.pool.base/'w_p3c10'),v_model=str(self.pool.base/'v_c10'))

    def from_job(self,job,sh,link):
        with self.pool.lock:
            w,v=(Slot(self.pool,k,self.layout) for k in ('map_screen','turn_start'))
            t=MobileTrack(w,None,None,link.log,vnet=v)
            t.col_turn=int(w.col["scalars"]["turn"])
            t.enabled=self.enabled
            self.track=t
            return t

    def enable(self,on):
        with self.pool.lock:
            if not self.supported or bool(on)==self.enabled:return
            self.enabled=bool(on)
            if self.track:
                self.track.enabled=self.enabled
                if not on:self.track.points.clear()
            if not on:self.pool.release()

    def field(self):
        with self.pool.lock:
            if not self.supported:return ''
            tr=self.track
            header='|W1:'
            if not self.enabled:kind='X'
            elif not tr or tr.failed:kind='E'
            elif tr.vnet is None and tr.in_fight:kind='D'
            elif not tr.points:kind='W'
            else:kind={'map':'M','turn':'T'}.get(tr.points[-1]['kind'],'W')
            prefix=header+kind+':%d:%d:'%(self.asc,self.heart)
            if kind not in ('M','T'):return prefix+'0:0:-'
            p=tr.points[-1]
            series=','.join(str(round(q['p']*1000)) for q in tr.points[-64:])
            return prefix+'%d:%d:%s'%(p['floor'],p.get('turn',0),series)
