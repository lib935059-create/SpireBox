"""Offline functional checks for the embedded model manager; no torch/network."""
import hashlib
import io
import os
import re
import subprocess
import tempfile
import zipfile
from pathlib import Path
from types import SimpleNamespace
from unittest.mock import patch

src = (Path(__file__).resolve().parents[1] / "spire-box.sh").read_text()
code = re.search(r"<<'SPIRE_MANAGER_EOF'\n(.*?)\nSPIRE_MANAGER_EOF\n", src, re.S).group(1)
with tempfile.TemporaryDirectory() as home:
    with patch.dict(os.environ, HOME=home):
        ns = {"__name__": "spirebox_test"}
        exec(compile(code, "manager", "exec"), ns)
        root = ns["ROOT"]
        (root/"server").mkdir(parents=True)
        (root/"server/advisor_server.py").touch()
        (root/"vocab").mkdir()
        folder = ns["model_folder"]()
        names = ns["MODELS"]
        payload = {n: ("test model "+n).encode() for n in names}
        ns["HASHES"] = tuple(hashlib.sha256(payload[n]).hexdigest() for n in names)
        ns["require_idle"] = lambda: None
        with patch("builtins.input", return_value="1，3 3"):
            assert ns["selected_models"]() == [names[0], names[2]]
        with patch("builtins.input", return_value="0"):
            assert ns["selected_models"]() == []
        with patch("builtins.input", return_value="7"):
            try:
                ns["selected_models"]()
            except ValueError:
                pass
            else:
                raise AssertionError("invalid role accepted")
        downloads = Path(home)/"storage/downloads"
        downloads.mkdir(parents=True)
        (downloads/names[0]).write_bytes(payload[names[0]])
        with zipfile.ZipFile(downloads/"models.zip","w") as z:
            z.writestr("nested/"+names[2], payload[names[2]])
            z.writestr(names[1], b"bad checksum")
            z.writestr("../never-extract.txt", b"unsafe path")
        with patch("builtins.input", side_effect=["2","1 2"]):
            ns["import_models"]()
        assert (folder/names[0]).read_bytes()==payload[names[0]]
        assert (folder/names[2]).read_bytes()==payload[names[2]]
        assert not (folder/names[1]).exists()
        assert not (root/"never-extract.txt").exists()
        assert not list(folder.glob(".import-*"))
        (downloads/names[0]).write_bytes(b"bad")
        with patch("builtins.input", side_effect=["2","1"]):
            ns["import_models"]()
        assert (folder/names[0]).read_bytes()==payload[names[0]]
        # Discover nested public netdisk directories, deduplicate aliased roots.
        shared=Path(home)/"storage/shared"
        shared.mkdir()
        (shared/"Download").symlink_to(downloads,target_is_directory=True)
        quark=shared/"Quark"/"netdisk"/"download"/"6个角色分开模型"
        quark.mkdir(parents=True)
        (quark/names[3]).write_bytes(payload[names[3]])
        (quark/"unrelated.pt").write_bytes(b"not a model")
        with zipfile.ZipFile(quark/"other.zip","w") as z:
            z.writestr("notes.txt","not a model archive")
        (downloads/"alias").symlink_to(quark,target_is_directory=True)
        discovered,limited=ns["discover_model_sources"]()
        assert set(discovered)=={downloads/names[0],downloads/"models.zip",quark/names[3]}
        assert not limited
        assert ns["discover_model_sources"](str(quark/names[3]))[0]==[quark/names[3]]
        # Exercise actual embedded JavaScript with a mocked native picker and local upload transport.
        html=ns["PICKER_HTML"]
        assert 'type="file" webkitdirectory multiple' in html
        js=html.split("<script>",1)[1].split("</script>",1)[0]
        node_test=r"""
const vm=require('node:vm'), assert=require('node:assert/strict'), fs=require('node:fs');
const script=fs.readFileSync(0,'utf8');
function setup(supported=true){
 const elements=Object.fromEntries(['files','directory','send','finish','log','progress','selected','dirnote'].map(id=>[id,{files:[],value:'',disabled:false,textContent:''}]));
 if(supported)elements.directory.webkitdirectory=true;
 const uploaded=[];
 class XHR{
  constructor(){this.upload={};}
  open(){}
  setRequestHeader(){}
  send(file){uploaded.push(file.name);this.status=200;this.responseText='OK';this.onload();}
 }
 vm.runInNewContext(script,{document:{getElementById:id=>elements[id]},location:{pathname:'/test'},XMLHttpRequest:XHR});
 return {e:elements,uploaded};
}
(async()=>{
 let {e,uploaded}=setup();
 assert.equal(e.send.disabled,true);
 e.directory.files=[{name:'one.pt',webkitRelativePath:'models/one.pt'},{name:'two.ZIP',webkitRelativePath:'models/sub/two.ZIP'},{name:'readme.txt',webkitRelativePath:'models/readme.txt'}];
 e.directory.onchange();
 assert.equal(e.send.disabled,false);
 assert.match(e.selected.textContent,/2 个候选文件/);
 await e.send.onclick();
 assert.deepEqual(uploaded,['one.pt','two.ZIP']);
 e.files.files=[{name:'manual.pt'}];e.files.onchange();
 await e.send.onclick();
 assert.deepEqual(uploaded,['one.pt','two.ZIP','manual.pt']);
 e.directory.files=[{name:'fake.pt',webkitRelativePath:''}];e.directory.onchange();
 assert.equal(e.send.disabled,true);
 assert.match(e.selected.textContent,/未返回完整文件夹/);
 e.directory.files=[{name:'readme.txt',webkitRelativePath:'models/readme.txt'}];e.directory.onchange();
 assert.equal(e.send.disabled,true);
 const unsupported=setup(false).e;
 assert.equal(unsupported.directory.disabled,true);
 assert.match(unsupported.dirnote.textContent,/不支持/);
 console.log('Native folder picker JavaScript tests passed.');
})().catch(err=>{console.error(err);process.exitCode=1;});
"""
        subprocess.run(["node","-e",node_test],input=js,text=True,check=True)
        # Real HTTP requests on loopback simulate browser upload; nothing leaves this machine.
        import threading
        import urllib.request
        import urllib.error
        errors=[]
        threads=[]
        def browser_client(url):
            def post(path,body):
                req=urllib.request.Request(url+path,data=body,method="POST",headers={"Content-Type":"application/octet-stream"})
                with urllib.request.urlopen(req,timeout=10) as response:
                    return response.read().decode()
            try:
                with urllib.request.urlopen(url,timeout=10) as response:
                    assert 'type="file" multiple' in response.read().decode()
                try:
                    post("/import",b"wrong model")
                except urllib.error.HTTPError as e:
                    assert e.code==422
                else:
                    raise AssertionError("untrusted model accepted")
                assert post("/import",payload[names[3]]).startswith("1 ")
                pack=io.BytesIO()
                with zipfile.ZipFile(pack,"w") as z:
                    z.writestr("nested/"+names[4],payload[names[4]])
                    z.writestr("../private.txt",b"ignore")
                assert post("/import",pack.getvalue()).startswith("1 ")
                assert not (root/"private.txt").exists()
                assert (folder/names[3]).read_bytes()==payload[names[3]]
                assert (folder/names[4]).read_bytes()==payload[names[4]]
            except BaseException as exc:
                errors.append(exc)
            finally:
                try:
                    post("/finish",b"")
                except BaseException as exc:
                    errors.append(exc)
        def fake_opener(args,**kwargs):
            t=threading.Thread(target=browser_client,args=(args[1],),daemon=True)
            threads.append(t)
            t.start()
            return SimpleNamespace(returncode=0)
        with patch.object(ns["shutil"],"which",return_value="/fake/termux-open-url"),patch.object(ns["subprocess"],"run",side_effect=fake_opener):
            ns["browser_import"](folder)
        for t in threads:
            t.join(timeout=10)
        assert not errors,errors
        assert not list(folder.glob(".picker-*"))
        assert not list(folder.glob(".import-*"))
        # Restore initial state for the pre-existing resume/selection tests.
        (folder/names[3]).unlink()
        (folder/names[4]).unlink()
        dest = folder/names[1]
        part = dest.with_name(dest.name+".part")
        part.write_bytes(payload[names[1]][:4])
        with patch.object(ns["subprocess"],"run",return_value=SimpleNamespace(returncode=18,stdout="200")):
            try:
                ns["model_download"]("https://example.invalid/model",dest,ns["HASHES"][1])
            except subprocess.CalledProcessError:
                pass
            else:
                raise AssertionError("network failure accepted")
        assert part.read_bytes()==payload[names[1]][:4] and not dest.exists()
        def resume(args,**kwargs):
            assert "-C" in args
            part.write_bytes(payload[names[1]])
            return SimpleNamespace(returncode=0,stdout="206")
        with patch.object(ns["subprocess"],"run",side_effect=resume):
            ns["model_download"]("https://example.invalid/model",dest,ns["HASHES"][1])
        assert dest.read_bytes()==payload[names[1]] and not part.exists()
        # A fully downloaded partial can be installed without any network.
        dest2=folder/names[3]
        dest2.with_name(dest2.name+".part").write_bytes(payload[names[3]])
        with patch.object(ns["subprocess"],"run",side_effect=AssertionError("unexpected network")):
            ns["model_download"]("https://example.invalid/model",dest2,ns["HASHES"][3])
        assert dest2.read_bytes()==payload[names[3]]
        # Custom download must not fetch unselected roles or re-fetch verified files.
        with patch("builtins.input", return_value="1 5"):
            def fake_download(url,dest,expected):
                assert dest.name==names[4]
                dest.write_bytes(payload[dest.name])
            with patch.dict(ns, model_download=fake_download):
                ns["download"](True)
        assert (folder/names[4]).is_file()
        assert not (folder/names[5]).exists()
        # Destructive operations only run inside a temporary test HOME.
        unknown=folder/"unrelated.pt"
        unknown.write_bytes(b"keep")
        (folder/names[5]).symlink_to(unknown)
        with patch("builtins.input",side_effect=["1","1","y","NO"]):
            ns["cleanup_menu"]()
        assert (folder/names[0]).is_file()
        with patch("builtins.input",side_effect=["1","1","y","DELETE"]):
            ns["cleanup_menu"]()
        assert not (folder/names[0]).exists() and (folder/names[1]).exists()
        partial=folder/(names[0]+".part")
        partial.write_bytes(b"partial")
        with patch("builtins.input",side_effect=["3","y","DELETE"]):
            ns["cleanup_menu"]()
        assert not partial.exists()
        backup=Path(home)/"spire-old-20261207-203433/spire-advisor/models"
        backup.mkdir(parents=True)
        (backup/names[0]).write_bytes(b"old")
        (backup/"unrelated.pt").write_bytes(b"keep")
        external=Path(home)/"spire-models-backup-123"
        external.symlink_to(downloads,target_is_directory=True)
        with patch("builtins.input",side_effect=["4","y","DELETE"]):
            ns["cleanup_menu"]()
        assert not (backup/names[0]).exists() and (backup/"unrelated.pt").exists()
        assert (downloads/names[0]).exists()
        with patch("builtins.input",side_effect=["2","y","DELETE"]):
            ns["cleanup_menu"]()
        assert unknown.exists() and (folder/names[5]).is_symlink()
        assert not (folder/names[1]).exists()
        # Active services block deletion before confirmation.
        def refuse():
            raise ValueError("busy")
        with patch.dict(ns,require_idle=refuse), patch("builtins.input",return_value="2"):
            try:
                ns["cleanup_menu"]()
            except ValueError:
                pass
            else:
                raise AssertionError("busy cleanup accepted")
        prefix=Path(home)/"prefix"
        (prefix/"bin").mkdir(parents=True)
        launcher=prefix/"bin/spire-box"
        launcher.write_text(src)
        tavern=Path(home)/"SillyTavern"
        tavern.mkdir()
        (tavern/"keep").touch()
        rc=Path(home)/".bashrc"
        rc.write_text(ns["AUTO_BLOCK"]+"\n# tavern settings\n")
        (ns["UPDATE_DIR"]).mkdir(parents=True,exist_ok=True)
        (ns["UPDATE_DIR"]/"keep").touch()
        with patch.dict(os.environ,PREFIX=str(prefix)):
            with patch.object(ns["subprocess"],"run",return_value=SimpleNamespace(returncode=0,stdout="https://github.com/YuuLuo/spire-advisor.git\n")),patch("builtins.input",side_effect=["y","UNINSTALL"]):
                try:
                    ns["uninstall_box"]()
                except SystemExit as exc:
                    assert exc.code==20
                else:
                    raise AssertionError("uninstall should close menu")
        assert not root.exists() and not launcher.exists()
        assert (tavern/"keep").exists() and (downloads/names[0]).exists()
        assert (backup/"unrelated.pt").exists() and (ns["UPDATE_DIR"]/"keep").exists()
        assert "# tavern settings" in rc.read_text() and ns["AUTO_BEGIN"] not in rc.read_text()
print("Model management and guarded cleanup tests passed.")

# Simulate slow cold starts using a virtual clock (no actual 45-second wait).
import asyncio
import warnings
with warnings.catch_warnings():
    warnings.simplefilter("error", SyntaxWarning)
    warnings.simplefilter("error", DeprecationWarning)
    compile(code, "manager", "exec")
relay_code = re.search(r"<<'SPIRE_RELAY_EOF'\n(.*?)\nSPIRE_RELAY_EOF\n", src, re.S).group(1)
relay_ns = {"__name__": "relay_test"}
exec(compile(relay_code, "relay", "exec"), relay_ns)
assert relay_ns["STARTUP_TIMEOUT"] == 45
assert relay_ns["IDLE"] == 60

async def cold_start(ready_at):
    clock = [0.0]
    async def connect(*args):
        if clock[0] < ready_at:
            raise OSError("not ready")
        return ("reader", "writer")
    async def sleep(seconds):
        clock[0] += seconds
    relay = relay_ns["Relay"]([])
    relay.proc = SimpleNamespace(returncode=None)
    touched = []
    relay.touch = lambda: touched.append(clock[0])
    fake_asyncio = SimpleNamespace(
        get_running_loop=lambda: SimpleNamespace(time=lambda: clock[0]),
        open_connection=connect,
        sleep=sleep,
    )
    with patch.dict(relay_ns, asyncio=fake_asyncio):
        if ready_at < 45:
            assert await relay.connect_backend() == ("reader", "writer")
            assert touched and ready_at <= touched[0] < 45
        else:
            try:
                await relay.connect_backend()
            except OSError as exc:
                assert "45" in str(exc)
                assert 45 <= clock[0] < 45.2
                assert not touched
            else:
                raise AssertionError("expected startup timeout")

asyncio.run(cold_start(30))
asyncio.run(cold_start(44))
asyncio.run(cold_start(50))
print("Cold start timeout and JavaScript escape checks passed.")

# Regression: existing generated relays used to survive launcher updates unchanged.
relay_shell = src[src.index('cat > "$BOX/relay.py.tmp.$$"'):src.index('\nrun() {',src.index('cat > "$BOX/relay.py.tmp.$$"'))]
with tempfile.TemporaryDirectory() as home:
    h=Path(home)
    box=h/".spire-toolbox"
    box.mkdir()
    relay=h/"spire_idle.py"
    env=dict(os.environ,HOME=home,BOX=str(box))
    def sync():
        return subprocess.run(["bash","-c",relay_shell],env=env,check=True,capture_output=True,text=True)
    sync()
    expected=relay.read_text()
    assert "STARTUP_TIMEOUT = 45" in expected
    old=expected.replace("STARTUP_TIMEOUT = 45","STARTUP_TIMEOUT = 15")
    relay.write_text(old)
    sync()
    assert relay.read_text()==expected
    assert (box/"relay.previous.py").read_text()==old
    sync()
    assert (box/"relay.previous.py").read_text()==old
    relay.write_text("# unrelated personal script\n")
    sync()
    assert relay.read_text()=="# unrelated personal script\n"
    relay.unlink()
    target=h/"personal.py"
    target.write_text(old)
    relay.symlink_to(target)
    sync()
    assert relay.is_symlink() and target.read_text()==old
    assert not list(box.glob("relay.py.tmp.*"))
print("Relay upgrade and ownership protection checks passed.")
