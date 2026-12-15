package cz.desktoptools.pocket;
public final class BatchRules {
    private BatchRules(){}
    public static boolean validTitle(String s){return s!=null&&!s.trim().isEmpty()&&s.codePointCount(0,s.length())<=100&&!s.contains("<")&&!s.contains(">");}
    public static boolean next(boolean accepted,boolean cancelled,boolean visible,boolean hasQueue){return accepted&&!cancelled&&visible&&hasQueue;}
}
