package io.spirebox.mobile;
import android.content.Context;
import android.content.SharedPreferences;
import java.security.SecureRandom;

// Single install-local key, never stored in UI JS or diagnostics. Export same key
// until explicit revocation; AndroidManifest disables backup.
final class PairStore {
    private final SharedPreferences p;
    PairStore(Context c){p=c.getSharedPreferences("sts1-private-pair-v3",Context.MODE_PRIVATE);}
    String load(){String s=p.getString("key","");return valid(s)?s:null;}
    static boolean valid(String s){return s!=null&&s.matches("[0-9a-f]{64}");}
    static String generate(){byte[] bits=new byte[32];new SecureRandom().nextBytes(bits);StringBuilder sb=new StringBuilder();for(byte b:bits)sb.append(String.format(java.util.Locale.ROOT,"%02x",b&255));return sb.toString();}
    boolean save(String key){return valid(key)&&p.edit().putString("key",key).commit();}
    boolean revoke(){return p.edit().clear().commit();}
}
