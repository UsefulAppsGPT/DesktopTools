package cz.desktoptools.pocket;
import java.net.URI;
import java.util.regex.*;
public final class UploadProtocol {
    public static final int CHUNK=4*1024*1024;
    public static final long MAX=256_000_000_000L;
    public static boolean validSession(String url){
        try{URI u=new URI(url);String h=u.getHost();return "https".equals(u.getScheme())&&u.getRawUserInfo()==null&&u.getPort()==-1&&u.getRawFragment()==null&&("www.googleapis.com".equals(h)||"youtube.googleapis.com".equals(h))&&"/upload/youtube/v3/videos".equals(u.getRawPath())&&u.getRawQuery()!=null&&u.getRawQuery().matches("(?:[^&]+&)*upload_id=[A-Za-z0-9_%.-]+(?:&[^&]+)*");}catch(Exception e){return false;}
    }
    public static long nextOffset(String range,long total){
        if(total<=0||total>MAX)throw new IllegalArgumentException("size");
        if(range==null||range.isEmpty())return 0;
        Matcher m=Pattern.compile("bytes=0-([0-9]{1,18})").matcher(range);
        if(!m.matches())throw new IllegalArgumentException("range");
        long n=Long.parseLong(m.group(1));if(n>=total)throw new IllegalArgumentException("range");return n+1;
    }
    public static String videoLink(String id){if(id==null||!id.matches("[A-Za-z0-9_-]{11}"))throw new IllegalArgumentException("id");return "https://youtu.be/"+id;}
    private UploadProtocol(){}
}
