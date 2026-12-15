package cz.desktoptools.pocket;
/** Pure validation for the hand-off from the transfer service to the catalog. */
public final class UploadOutcome {
    public static boolean validId(String id){return id!=null&&id.matches("[0-9a-f]{32}");}
    public static boolean accepted(String visibility,String link){return "unlisted".equals(visibility)&&link!=null&&link.matches("https://youtu\\.be/[A-Za-z0-9_-]{11}");}
    public static boolean mayApply(String id,String expected,String current,String link){return validId(id)&&id.equals(expected)&&accepted("unlisted",link)&&(current==null||current.isEmpty()||current.equals(link));}
    public static int percent(long done,long total){return total<=0?0:(int)Math.max(0,Math.min(100,100.0*done/total));}
    private UploadOutcome(){}
}
