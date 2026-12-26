"""Local bridge regression tests. No APK, Android SDK, pairing key or device needed."""
import subprocess
import tempfile
from pathlib import Path
from build_shell import notify_id

source = Path('dual/live-apk/src/MainActivity.java').read_text()
action = source[source.index('    void action('):]
# Compile the real command branches, in dispatch order, with in-memory substitutes
# for the Android settings screen, service intent and read-only session file.
def between(text, start, end):
    left = text.index(start)
    return text[left:text.index(end, left + len(start))]

routing = (between(action, '    void action(', '        if("selectMode"') +
           between(action, '        if("tower"', '        if(("report"') +
           between(action, '        if("mode"', '        if("mini"') + '}')
assert action.index('if("battery"') < action.index('if(Sts1LiveService.busy(this)||pending1())')
assert action.count('if("mode".equals(op)') == 1
assert 'openMeter(' not in source
assert 'ACTION_APPLICATION_DETAILS_SETTINGS' in source
assert 'Uri.fromParts("package",getPackageName(),null)' in source
assert 'prefs.getBoolean(GUIDE_SEEN,false)' in source

code = r"""
import java.io.*;
import java.util.Locale;
class BridgeTest {
    static class Build {static String BRAND,MANUFACTURER;}
    static boolean busy=true,connected=true,synced=true;
    static String sid="aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee";
    static class Sts1LiveService {
        static boolean busy(Object c){return busy;}
        static File home(Object c){return new File(".");}
        static int control(Object c,String s,int i){assert s.equals(sid);return i;}
    }
    static class FileInputStream {FileInputStream(File f){}}
    static class EngineService {static String read(Object f){return "";}}
    static class JSONObject {
        JSONObject(String ignored){}
        String optString(String k){assert k.equals("session");return sid;}
        boolean optBoolean(String k){return k.equals("connected")?connected:k.equals("synced")&&synced;}
    }
    int tower=1,last=-1,opens=0;
    String progress="",startSession1="";
    BridgeTest prefs=this, plan=this;
    boolean seen;
    BridgeTest edit(){return this;}
    BridgeTest putBoolean(String k,boolean v){assert k.equals(GUIDE_SEEN);seen=v;return this;}
    BridgeTest putInt(String k,int v){assert k.equals("tower");return this;}
    void apply(){}
    boolean active(){return busy;}
    boolean requested(){return false;}
    void startService(int i){last=i;}
    void openBatterySettings(){opens++;}
    void say(String s){}
""" + between(source,'    private static final String GUIDE_SEEN','    private void openBatterySettings') + routing + r"""
    public static void main(String[] args)throws Exception{
        BridgeTest t=new BridgeTest();
        for(String b:new String[]{"vivo","iQOO","other"}){
            Build.BRAND=b;Build.MANUFACTURER="other";assert t.isVivo()!=b.equals("other");
        }
        t.action("guideSeen",0);assert t.seen&&t.opens==0;
        t.action("battery",0);assert t.opens==1&&t.last==-1;
        for(int i:new int[]{2,0,1}){
            t.action("mode",i);assert t.last==i&&t.tower==1;
        }
        t.action("tower",2);assert t.tower==1;
        t.last=-1;t.action("mode",3);t.action("mode",-1);assert t.last==-1;
        synced=false;t.action("mode",1);assert t.last==-1;
        t.action("mode",0);assert t.last==0;
        connected=false;synced=true;t.action("mode",2);assert t.last==0;
        connected=true;t.startSession1="stale";t.action("mode",2);assert t.last==0;
        t.startSession1="";busy=false;t.action("mode",1);assert t.last==0;
        t.action("tower",2);assert t.tower==2;
        busy=true;t.action("mode",1);assert t.last==0&&t.tower==2;
        t.action("battery",0);assert t.opens==2;
        System.out.println("Java bridge command dispatch and session checks PASS");
    }
}
"""
with tempfile.TemporaryDirectory() as temp:
    test = Path(temp) / 'BridgeTest.java'
    test.write_text(code, encoding='utf-8')
    subprocess.run(['java', '-ea', str(test)], check=True)
for entry in ['drawable/notify', 'io.spirebox.mobile:drawable/notify']:
    assert notify_id('resource 0x7f020001 '+entry+' PUBLIC') == '0x7f020001'
for bad in ['', 'resource 0x7f020001 drawable/notify_alt',
            'resource 0x7f020001 drawable/notify\nresource 0x7f020002 drawable/notify']:
    try:
        notify_id(bad)
    except RuntimeError:
        continue
    raise AssertionError('Missing or ambiguous icon was accepted')
print("Pilot resource ID extraction PASS")
