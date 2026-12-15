import cz.desktoptools.pocket.UpdateRules;
import java.util.*;
public class UpdateRulesTest {
 static int n;
 static void check(boolean b){n++;if(!b)throw new AssertionError("check "+n);}
 public static void main(String[] args){
  check(UpdateRules.versionName("1.0"));check(UpdateRules.versionName("1.0.2"));check(!UpdateRules.versionName("1.0-dev"));check(!UpdateRules.versionName("../1.0"));check(!UpdateRules.versionName(null));check(!UpdateRules.versionName("1"));
  check(UpdateRules.newVersion(11,12));check(!UpdateRules.newVersion(11,11));check(!UpdateRules.newVersion(11,10));check(!UpdateRules.newVersion(11,Long.MAX_VALUE));check(!UpdateRules.newVersion(0,12));
  String url=UpdateRules.asset("1.0");check(UpdateRules.assetAllowed("1.0",url));check(!UpdateRules.assetAllowed("1.0",url+"?a=1"));check(!UpdateRules.assetAllowed("1.1",url));check(!UpdateRules.assetAllowed("1.0",url.replace("UsefulAppsGPT","other")));check(!UpdateRules.assetAllowed("1.0",url.replace("https:","http:")));check(!UpdateRules.assetAllowed("1.0",url.replace("github.com","github.com.evil.test")));
  check(UpdateRules.redirectAllowed("https://release-assets.githubusercontent.com/a?token=abc"));check(UpdateRules.redirectAllowed("https://objects.githubusercontent.com/a"));check(!UpdateRules.redirectAllowed("https://release-assets.githubusercontent.com.evil.test/a"));check(!UpdateRules.redirectAllowed("http://objects.githubusercontent.com/a"));check(!UpdateRules.redirectAllowed("https://evil@objects.githubusercontent.com/a"));check(!UpdateRules.redirectAllowed("https://objects.githubusercontent.com:443/a"));check(!UpdateRules.redirectAllowed("https://objects.githubusercontent.com/a#x"));check(!UpdateRules.redirectAllowed(null));check(!UpdateRules.redirectAllowed("https://127.0.0.1/a"));
  check(UpdateRules.size(1));check(UpdateRules.size(UpdateRules.MAX_APK));check(!UpdateRules.size(UpdateRules.MAX_APK+1));check(!UpdateRules.size(0));check(!UpdateRules.size(-1));
  String h="a".repeat(64),other="b".repeat(64);check(UpdateRules.hash(h));check(!UpdateRules.hash("g".repeat(64)));check(!UpdateRules.hash(null));check(!UpdateRules.hash(h.substring(1)));check(UpdateRules.verified(h,h.toUpperCase(Locale.ROOT),30,30));check(!UpdateRules.verified(h,other,30,30));check(!UpdateRules.verified(h,h,30,31));check(!UpdateRules.verified(h,h,0,0));
  check(UpdateRules.sameSigner(Set.of(h),Set.of(h)));check(!UpdateRules.sameSigner(Set.of(h),Set.of(other)));check(!UpdateRules.sameSigner(Set.of(h),Set.of(h,other)));check(!UpdateRules.sameSigner(Set.of(),Set.of()));check(!UpdateRules.sameSigner(null,Set.of(h)));
  System.out.println("UpdateRules: "+n+" checks passed");
 }
}
