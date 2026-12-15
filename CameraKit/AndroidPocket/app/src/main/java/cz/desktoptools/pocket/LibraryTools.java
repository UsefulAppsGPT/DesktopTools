package cz.desktoptools.pocket;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.text.Normalizer;
import java.util.Locale;
public final class LibraryTools {
    private LibraryTools() {}
    public static String fold(String s){return Normalizer.normalize(s==null?"":s,Normalizer.Form.NFD).replaceAll("\\p{M}+","").toLowerCase(Locale.ROOT);}
    public static boolean matches(String text,String query){String h=fold(text);for(String w:fold(query).trim().split("\\s+"))if(!h.contains(w))return false;return true;}
    public static long durationSeconds(String s){try{String[] a=s.split(":",-1);if(a.length!=3||!a[0].matches("[0-9]+")||!a[1].matches("[0-9]{2}")||!a[2].matches("[0-9]{2}"))return -1;long h=Long.parseLong(a[0]),m=Long.parseLong(a[1]),sec=Long.parseLong(a[2]);if(m>=60||sec>=60)return -1;return Math.addExact(Math.multiplyExact(h,3600),m*60+sec);}catch(Exception e){return -1;}}
    public static double sizeGB(String s){try{if(!s.matches("[0-9]+(?:\\.[0-9]+)? GB"))return -1;double v=Double.parseDouble(s.substring(0,s.length()-3));return Double.isFinite(v)?v:-1;}catch(Exception e){return -1;}}
    public static String expiryLabel(String expiry,LocalDate today){if(expiry==null||expiry.isEmpty())return "Platnost neznámá";try{long n=ChronoUnit.DAYS.between(today,LocalDate.parse(expiry));if(n<0)return "Vypršelo podle data";if(n==0)return "Končí dnes podle data";return "Zbývá "+n+(n==1?" den":n>=2&&n<=4?" dny":" dní")+" podle data";}catch(Exception e){return "Platnost neznámá";}}
    public static String resolution(String width,String height,String rotation){try{int w=Integer.parseInt(width),h=Integer.parseInt(height);if(w<=0||h<=0||w>32768||h>32768)return "";if("90".equals(rotation)||"270".equals(rotation)){int t=w;w=h;h=t;}return w+" × "+h;}catch(Exception e){return "";}}
}
