package cz.desktoptools.pocket;
public final class ResumeRules {
    private ResumeRules(){}
    public static boolean matches(String savedHash,long savedSize,String savedMime,String hash,long size,String mime){return savedHash!=null&&savedHash.matches("[0-9a-f]{64}")&&savedHash.equals(hash)&&savedSize>0&&savedSize<=UploadProtocol.MAX&&savedSize==size&&savedMime!=null&&savedMime.matches("video/[A-Za-z0-9.+-]+")&&savedMime.equals(mime);}
}
