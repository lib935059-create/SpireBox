set -eu
java -m jdk.compiler/com.sun.tools.javac.Main -source 8 -target 8 -nowarn -d modclasses dual/transport-work/src/communicationmod/loopback/*.java
python pack220.py
python tests220.py
python hudtest.py
python flow213.py
python test_control.py
python test_bar.py
sha256sum SpireBox-2.2.0-arm64.apk
