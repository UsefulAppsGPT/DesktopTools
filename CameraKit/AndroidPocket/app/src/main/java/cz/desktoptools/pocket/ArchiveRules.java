package cz.desktoptools.pocket;
import java.io.*;
import java.security.*;
import java.time.*;
import java.util.*;
public final class ArchiveRules {
    private ArchiveRules(){}
    public static String safeName(String value){String s=value==null?"video.mp4":value.replaceAll("[^\\p{L}\\p{N}._ -]","_").trim();if(s.isEmpty()||s.equals(".")||s.equals(".."))s="video.mp4";return s.length()>120?s.substring(0,120):s;}
    public static Map<String,Integer> days(Collection<String> dates){Map<String,Integer> counts=new TreeMap<>(Collections.reverseOrder());for(String s:dates){try{String key=LocalDate.parse(s).toString();counts.merge(key,1,Integer::sum);}catch(RuntimeException ignored){}}return counts;}
    public static String copy(InputStream in,OutputStream out,long expected)throws IOException{
        if(in==null||out==null)throw new IOException("Missing stream");
        try{MessageDigest md=MessageDigest.getInstance("SHA-256");byte[] buf=new byte[128*1024];long total=0;int n;while((n=in.read(buf))!=-1){if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();if(n==0)continue;out.write(buf,0,n);md.update(buf,0,n);total+=n;}out.flush();if(total==0||(expected>=0&&total!=expected))throw new IOException("Incomplete copy");StringBuilder s=new StringBuilder();for(byte b:md.digest())s.append(String.format(Locale.ROOT,"%02x",b&255));return s.toString();}catch(NoSuchAlgorithmException e){throw new IOException(e);}
    }
}
