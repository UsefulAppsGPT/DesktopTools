package cz.desktoptools.pocket;
import java.io.*;
import java.security.*;
import java.util.Locale;
/** Local-only helpers. A hash match compares bytes, not visual similarity. */
public final class CableRules {
    private CableRules() {}
    public static boolean candidate(String name,String mime){
        if(name==null)return false;
        String n=name.toLowerCase(Locale.ROOT);
        if(!(n.endsWith(".mp4")||n.endsWith(".mov")||n.endsWith(".m4v")))return false;
        return mime==null||mime.isEmpty()||mime.equals("application/octet-stream")||mime.startsWith("video/");
    }
    public static boolean videoMime(String mime){return mime!=null&&mime.startsWith("video/");}
    public static String hash(InputStream in)throws IOException{
        if(in==null)throw new IOException("Missing stream");
        try{MessageDigest md=MessageDigest.getInstance("SHA-256");byte[] buf=new byte[128*1024];long total=0;int n;while((n=in.read(buf))!=-1){if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();if(n>0){md.update(buf,0,n);total+=n;}}if(total==0)throw new IOException("Empty file");StringBuilder s=new StringBuilder();for(byte b:md.digest())s.append(String.format(Locale.ROOT,"%02x",b&255));return s.toString();}catch(NoSuchAlgorithmException e){throw new IOException(e);}
    }
}
