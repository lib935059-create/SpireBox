set -eu
java -m jdk.compiler/com.sun.tools.javac.Main -source 8 -target 8 -nowarn -d modclasses dual/transport-work/src/communicationmod/loopback/*.java
python3 test_dashboard.py
python3 test_wait.py
python3 pack220.py
python3 tests220.py
python3 hudtest.py
python3 flow213.py
SB_STS1_RESTORED=1 python3 flow213.py
python3 test_control.py
python3 test_bar.py
python3 - <<'PYTHON'
from hashlib import file_digest
from pathlib import Path
apk = Path('SpireBox-2.2.1-arm64.apk')
with apk.open('rb') as stream:
    print(file_digest(stream, 'sha256').hexdigest(), apk.name)
PYTHON
