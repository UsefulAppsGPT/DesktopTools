package cz.desktoptools.pocket;
import java.time.LocalDate;
import java.util.Locale;
import java.util.regex.*;
public final class VideoMetadata {
    private static final Pattern NAME=Pattern.compile("^(?:DJI_|screen[-_]|VID[-_]|video[-_])(\\d{4})(\\d{2})(\\d{2})(?=[_\\-T.0-9]|$)",Pattern.CASE_INSENSITIVE);
    public static String date(String name,String fallback){if(name==null)return fallback;Matcher m=NAME.matcher(name);if(m.find())try{return LocalDate.parse(m.group(1)+"-"+m.group(2)+"-"+m.group(3)).toString();}catch(Exception ignored){}return fallback;}
    /** Prefer a recognized camera filename; otherwise accept a valid embedded calendar date. */
    public static String recordedDate(String name,String embedded,String fallback){
        String named=date(name,"");if(!named.isEmpty())return named;
        if(embedded!=null){Matcher m=Pattern.compile("^(\\d{4})-?(\\d{2})-?(\\d{2})(?=T|$)").matcher(embedded.trim());if(m.find())try{LocalDate d=LocalDate.parse(m.group(1)+"-"+m.group(2)+"-"+m.group(3));if(d.getYear()>=1970)return d.toString();}catch(Exception ignored){}}
        return fallback;
    }
    public static String duration(String millis){try{long n=Long.parseLong(millis);if(n<0)return "";long seconds=n/1000;return String.format(Locale.ROOT,"%d:%02d:%02d",seconds/3600,(seconds/60)%60,seconds%60);}catch(Exception e){return "";}}
}
