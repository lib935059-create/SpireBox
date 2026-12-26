from pathlib import Path
import io,struct,hashlib,zipfile
from build_shell import compile_shell
from cryptography.hazmat.primitives.serialization import pkcs12,Encoding,PublicFormat
from cryptography.hazmat.primitives import hashes
from cryptography.hazmat.primitives.asymmetric import padding
from cryptography import x509
Z=zipfile.ZipFile
def u(n):return struct.pack('<I',n)
def q(n):return struct.pack('<Q',n)
def read(d,i):return struct.unpack_from('<I',d,i)[0]
def lp(d):return u(len(d))+d
def digest(parts):
 blocks=[]
 for part in parts:
  for offset in range(0,len(part),1048576):
   blocks.append(hashlib.sha256(b'\xa5'+lp(part[offset:offset+1048576])).digest())
 return hashlib.sha256(b'\x5a'+u(len(blocks))+b''.join(blocks)).digest()
def section(d):
 e=d.rfind(b'PK\x05\x06');c=read(d,e+16)
 return d[:c],d[c:e],d[e:]
def sign():
 key,cert,_=pkcs12.load_key_and_certificates(Path("test.p12").read_bytes(),Path('pass').read_bytes().strip())
 pub=cert.public_key().public_bytes(Encoding.DER,PublicFormat.SubjectPublicKeyInfo)
 head,cd,end=section(Path("unsigned221.apk").read_bytes())
 dg=digest((head,cd,end))
 pairs=b''
 for ver in (2,3):
  algo=u(0x103)
  sdk=u(24)+u(0x7fffffff) if ver==3 else b''
  attrs=b'' if ver==3 else lp(u(0xbeeff00d)+u(3))
  signed=lp(lp(algo+lp(dg)))+lp(lp(cert.public_bytes(Encoding.DER)))+sdk+lp(attrs)
  sig=key.sign(signed,padding.PKCS1v15(),hashes.SHA256())
  val=lp(lp(lp(signed)+sdk+lp(lp(algo+lp(sig)))+lp(pub)))
  body=u(0xf05368c0 if ver==3 else 0x7109871a)+val
  pairs+=q(len(body))+body
 pad=(-len(pairs)-44)%4096
 pairs+=q(pad+4)+u(0x42726577)+bytes(pad)
 size=q(len(pairs)+24)
 block=size+pairs+size+b'APK Sig Block 42'
 Path("SpireBox-2.2.1-arm64.apk").write_bytes(head+block+cd+end[:16]+u(len(head)+len(block))+end[20:])
def verify(path):
 head,cd,end=section(Path(path).read_bytes())
 assert head.endswith(b'APK Sig Block 42')
 start=len(head)-8-struct.unpack_from('<Q',head,len(head)-24)[0]
 dg=digest((head[:start],cd,end[:16]+u(start)+end[20:]))
 def take(b):return b[4:read(b,0)+4],b[read(b,0)+4:]
 pairs=head[start+8:-24]
 seen=[]
 while pairs:
  length=struct.unpack_from('<Q',pairs)[0]
  kind=read(pairs,8)
  data,pairs=pairs[12:length+8],pairs[length+8:]
  if kind==0x42726577:continue
  assert kind in (0xf05368c0,0x7109871a)
  signer=take(take(data)[0])[0]
  signed,tail=take(signer)
  if kind==0xf05368c0:tail=tail[8:]
  sigs,key=take(tail)
  sig=take(sigs)[0]
  assert read(sig,0)==0x103
  digs,rest=take(signed)
  assert take(digs)[0]==u(0x103)+lp(dg)
  cert=x509.load_der_x509_certificate(take(take(rest)[0])[0])
  assert take(key)[0]==cert.public_key().public_bytes(Encoding.DER,PublicFormat.SubjectPublicKeyInfo)
  cert.public_key().verify(take(sig[4:])[0],signed,padding.PKCS1v15(),hashes.SHA256())
  seen.append(cert.fingerprint(hashes.SHA256()))
 assert len(seen)==2 and seen[0]==seen[1]
 return seen[0]
def update_manifest(data):
 old='2.1.3-pilot'.encode('utf-16le')
 code=b'\x08\x00\x00\x10'+u(206)
 if old not in data or data.count(code)!=1:
  raise ValueError("Expected the 2.1.3 Pilot manifest and versionCode 206")
 return data.replace('2.1.3'.encode('utf-16le'),'2.2.1'.encode('utf-16le')).replace(code,code[:4]+u(209))

def bundle():
 shell=compile_shell("SpireBox-2.1.3-Pilot-arm64.apk")
 with Z("SpireBox-2.1.3-Pilot-arm64.apk") as old,Z("unsigned221.apk","w") as apk:
  for entry in old.infolist():
   n=entry.filename;data=old.read(n)
   if n=='AndroidManifest.xml':data=update_manifest(data)
   if n=='classes.dex':data=shell
   if n=='assets/sb_engine.py':data=Path('dual/live-apk/assets/sb_engine.py').read_bytes()
   if n=='assets/app.html':data=Path('dual/live-apk/assets/app.html').read_bytes()
   if n in ['assets/CommunicationMod-template.jar','assets/sts1live.bin']:
    buf=io.BytesIO()
    with Z(io.BytesIO(data)) as z,Z(buf,'w',8) as w:
     root=Path('py' if n.endswith('bin') else 'modclasses')
     for name in z.namelist():
      path=root/name
      if path.is_file():w.write(path,name)
      else:w.writestr(name,z.read(name))
     if n.endswith('.jar'):
      for f in root.rglob('*.class'):
       name=f.relative_to(root).as_posix()
       if name not in z.namelist():w.write(f,name)
     else:w.write('py/ledger.py','ledger.py')
    data=buf.getvalue()
   entry.extra=b''
   if not entry.compress_type:
    alignment=16384 if n.endswith('.so') else 4
    extra=(-(apk.fp.tell()+30+len(n.encode())+4))%alignment
    entry.extra=struct.pack('<HH',0xaaaa,extra)+bytes(extra)
   apk.writestr(entry,data,compresslevel=4)
if __name__=='__main__':
 old=verify('SpireBox-2.1.3-Pilot-arm64.apk')
 bundle();sign()
 assert old==verify('SpireBox-2.2.1-arm64.apk')
 with Z('SpireBox-2.2.1-arm64.apk') as z:
  assert not z.testzip()
  for f in z.infolist():
   if not f.compress_type:assert (f.header_offset+30+len(f.filename)+len(f.extra))%(16384 if f.filename.endswith('.so') else 4)==0
 print("Same certificate, APK v2/v3 signatures, content digests, ZIP CRC, alignment verified")
