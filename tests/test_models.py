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
        with patch("builtins.input", return_value="1 2"):
            ns["import_models"]()
        assert (folder/names[0]).read_bytes()==payload[names[0]]
        assert (folder/names[2]).read_bytes()==payload[names[2]]
        assert not (folder/names[1]).exists()
        assert not (root/"never-extract.txt").exists()
        assert not list(folder.glob(".import-*"))
        (downloads/names[0]).write_bytes(b"bad")
        with patch("builtins.input", return_value="1"):
            ns["import_models"]()
        assert (folder/names[0]).read_bytes()==payload[names[0]]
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
print("Selective installation, offline import, checksum and resume checks passed.")
