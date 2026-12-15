import cz.desktoptools.pocket.*;
public class ResumeRulesTest {
 public static void main(String[] args){String h="a".repeat(64),b="b".repeat(64);String m="video/mp4";boolean[] a={ResumeRules.matches(h,8,m,h,8,m),!ResumeRules.matches(h,8,m,b,8,m),!ResumeRules.matches(h,8,m,h,9,m),!ResumeRules.matches(h,8,m,h,8,"video/quicktime"),!ResumeRules.matches("bad",8,m,"bad",8,m),!ResumeRules.matches(h,0,m,h,0,m),!ResumeRules.matches(h,8,"text/plain",h,8,"text/plain"),!ResumeRules.matches(h,UploadProtocol.MAX+1,m,h,UploadProtocol.MAX+1,m)};for(boolean x:a)if(!x)throw new AssertionError();System.out.println(a.length+" resume checks passed");}
}
