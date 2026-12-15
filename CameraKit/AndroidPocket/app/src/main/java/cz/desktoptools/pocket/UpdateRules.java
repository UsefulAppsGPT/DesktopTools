package cz.desktoptools.pocket;

import java.net.URI;
import java.util.*;

/** Policy shared by the updater and JDK-only tests. */
public final class UpdateRules {
    private UpdateRules() {}
    public static final String PACKAGE = "cz.desktoptools.pocket";
    public static final String RELEASES_PAGE = "https://github.com/UsefulAppsGPT/DesktopTools/releases";
    public static final String FEED = "https://raw.githubusercontent.com/UsefulAppsGPT/DesktopTools/main/updates/pocket/stable.json";
    public static final long MAX_APK = 100L * 1024 * 1024;
    public static final int MAX_FEED = 64 * 1024;
    public static final String ASSET_PREFIX = "https://github.com/UsefulAppsGPT/DesktopTools/releases/download/";
    private static final Set<String> CDN = Collections.unmodifiableSet(new HashSet<>(Arrays.asList("release-assets.githubusercontent.com", "objects.githubusercontent.com", "github-releases.githubusercontent.com")));
    public static boolean versionName(String s) { return s != null && s.matches("[0-9]{1,5}\\.[0-9]{1,5}(\\.[0-9]{1,5})?"); }
    public static boolean newVersion(long installed,long candidate) {return installed > 0 && candidate > installed && candidate <= 2100000000L;}
    public static boolean size(long n){return n>0 && n<=MAX_APK;}
    public static boolean hash(String h){return h!=null && h.matches("[a-fA-F0-9]{64}");}
    public static String asset(String version) {if(!versionName(version))throw new IllegalArgumentException("Neplatná verze");return ASSET_PREFIX+"Pocket-v"+version+"/CameraKit-Pocket.apk";}
    public static boolean assetAllowed(String version,String url){return versionName(version)&&asset(version).equals(url);}
    public static boolean redirectAllowed(String url){try{URI u=new URI(url);return "https".equals(u.getScheme())&&u.getHost()!=null&&CDN.contains(u.getHost())&&u.getUserInfo()==null&&u.getPort()==-1&&u.getFragment()==null&&u.getRawPath()!=null&&u.getRawPath().length()>1;}catch(Exception e){return false;}}
    public static boolean sameSigner(Set<String> a,Set<String> b){return a!=null&&b!=null&&!a.isEmpty()&&a.equals(b);}
    public static boolean verified(String expected,String actual,long size,long bytes){return hash(expected)&&hash(actual)&&size(size)&&size==bytes&&expected.equalsIgnoreCase(actual);}
}
