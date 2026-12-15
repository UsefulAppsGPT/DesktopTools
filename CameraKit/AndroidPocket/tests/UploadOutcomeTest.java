import cz.desktoptools.pocket.UploadOutcome;
public class UploadOutcomeTest {
 static int n;
 static void check(boolean b){n++;if(!b)throw new AssertionError("check "+n);}
 public static void main(String[] args){
  String id="0123456789abcdef0123456789abcdef", other="1123456789abcdef0123456789abcdef", link="https://youtu.be/AbCdEf_123-";
  check(UploadOutcome.validId(id));check(!UploadOutcome.validId(null));check(!UploadOutcome.validId("../x"));
  check(UploadOutcome.accepted("unlisted",link));check(!UploadOutcome.accepted("public",link));check(!UploadOutcome.accepted("private",link));check(!UploadOutcome.accepted("unknown",link));check(!UploadOutcome.accepted(null,link));check(!UploadOutcome.accepted("unlisted",null));check(!UploadOutcome.accepted("unlisted",link+"?x=1"));check(!UploadOutcome.accepted("unlisted","https://youtu.be.evil.example/AbCdEf_123-"));
  check(UploadOutcome.mayApply(id,id,"",link));check(UploadOutcome.mayApply(id,id,link,link));check(!UploadOutcome.mayApply(id,other,"",link));check(!UploadOutcome.mayApply(id,id,"https://youtu.be/BbCdEf_123-",link));check(!UploadOutcome.mayApply(null,id,"",link));
  check(UploadOutcome.percent(0,100)==0);check(UploadOutcome.percent(50,100)==50);check(UploadOutcome.percent(4_000_000_000L,5_000_000_000L)==80);check(UploadOutcome.percent(-2,100)==0);check(UploadOutcome.percent(110,100)==100);check(UploadOutcome.percent(100,0)==0);check(UploadOutcome.percent(Long.MAX_VALUE,Long.MAX_VALUE)==100);
  System.out.println("UploadOutcome: "+n+" checks passed");
 }
}
