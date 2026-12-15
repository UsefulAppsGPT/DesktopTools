package cz.desktoptools.pocket;

import android.content.Context;
import android.content.pm.*;
import android.os.Build;
import org.json.*;
import javax.net.ssl.HttpsURLConnection;
import java.net.*;
import java.io.*;
import java.nio.charset.StandardCharsets;

/** Explicit checks only; metadata only; never downloads or installs an APK. */
final class PocketUpdater {
    static final class Release {
        final String version,url,sha,notes; final long code,size;
        Release(JSONObject o)throws Exception {
            if(integer(o,"schemaVersion")!=1||!UpdateRules.PACKAGE.equals(o.getString("app"))||!"stable".equals(o.getString("channel")))throw new IOException("Nesprávný manifest Pocketu.");
            JSONObject r=o.getJSONObject("release");version=r.getString("version");url=r.getString("url");sha=r.getString("sha256");code=integer(r,"versionCode");size=integer(r,"sizeBytes");
            if(!UpdateRules.assetAllowed(version,url)||!UpdateRules.hash(sha)||!UpdateRules.size(size)||code<1||code>2100000000L)throw new IOException("Manifest obsahuje neplatné údaje.");
            JSONArray a=r.optJSONArray("changes");StringBuilder b=new StringBuilder();if(a!=null)for(int i=0;i<Math.min(a.length(),12);i++){String s=a.optString(i,"");if(s.length()>400)s=s.substring(0,400);b.append("• ").append(s).append('\n');}notes=b.toString();
        }
    }
    private static long integer(JSONObject o,String key)throws Exception {
        Object value=o.get(key); if(!(value instanceof Integer)&&!(value instanceof Long))throw new IOException("Neplatné celé číslo: "+key); return ((Number)value).longValue();
    }
    private static HttpsURLConnection connect()throws Exception{
        HttpsURLConnection c=(HttpsURLConnection)new URL(UpdateRules.FEED).openConnection();c.setInstanceFollowRedirects(false);c.setConnectTimeout(15000);c.setReadTimeout(20000);c.setRequestProperty("Accept-Encoding","identity");c.setRequestProperty("User-Agent","CameraKit-Pocket-updater");return c;
    }
    static Release check()throws Exception{
        HttpsURLConnection c=connect();
        try{int status=c.getResponseCode();if(status==404)throw new IOException("Aktualizační kanál ještě nebyl publikován.");if(status!=200)throw new IOException("Kontrola aktualizací selhala (HTTP "+status+").");
            try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[4096];int n;long started=android.os.SystemClock.elapsedRealtime();while((n=in.read(b))!=-1){if(android.os.SystemClock.elapsedRealtime()-started>60000L||Thread.currentThread().isInterrupted())throw new IOException("Kontrola vypršela.");if(out.size()+n>UpdateRules.MAX_FEED)throw new IOException("Příliš velký manifest.");out.write(b,0,n);}JSONObject manifest=new JSONObject(new String(out.toByteArray(),StandardCharsets.UTF_8)); if(integer(manifest,"schemaVersion")!=1||!UpdateRules.PACKAGE.equals(manifest.getString("app"))||!"stable".equals(manifest.getString("channel")))throw new IOException("Nesprávný manifest Pocketu."); if(manifest.has("release")&&manifest.isNull("release"))return null; return new Release(manifest);}
        }finally{c.disconnect();}
    }
    static long code(PackageInfo p){return Build.VERSION.SDK_INT>=28?p.getLongVersionCode():p.versionCode;}
    static PackageInfo installed(Context c)throws Exception{return c.getPackageManager().getPackageInfo(c.getPackageName(),0);}
    static boolean debug(PackageInfo p){return p.applicationInfo==null||(p.applicationInfo.flags&ApplicationInfo.FLAG_DEBUGGABLE)!=0;}
}
