package cz.desktoptools.pocket;

import java.net.URI;
import java.util.*;
import java.util.regex.*;

/** No network access. Accept legacy web and current Infomaniak download links. */
public final class TransferLinks {
    private static final Pattern URL=Pattern.compile("https://[^\\s<>\\\"']+",Pattern.CASE_INSENSITIVE);
    private static final Pattern PATH=Pattern.compile("/d(?:l)?/[A-Za-z0-9_-]{1,200}/?");
    public static String swiss(String raw){
        if(raw==null||raw.length()>2048)return "";
        try{
            URI u=new URI(raw.trim()); String h=u.getHost();
            if(!"https".equalsIgnoreCase(u.getScheme())||h==null||u.getRawUserInfo()!=null||u.getPort()!=-1||u.getRawQuery()!=null||u.getRawFragment()!=null)return "";
            boolean mobile=h.equalsIgnoreCase("swisstransfer.infomaniak.com");
            if(!mobile&&!h.equalsIgnoreCase("swisstransfer.com")&&!h.equalsIgnoreCase("www.swisstransfer.com"))return "";
            if(u.getRawPath()==null||!PATH.matcher(u.getRawPath()).matches())return "";
            String path=u.getRawPath(); if(path.endsWith("/"))path=path.substring(0,path.length()-1);
            if(mobile&&!path.startsWith("/dl/"))return "";
            return (mobile?"https://swisstransfer.infomaniak.com":"https://www.swisstransfer.com")+path;
        }catch(Exception e){return "";}
    }
    public static String youtube(String raw){
        if(raw==null||raw.length()>2048)return "";
        try{URI u=new URI(raw.trim());String h=u.getHost(),p=u.getRawPath(),id="";
            if(!"https".equalsIgnoreCase(u.getScheme())||h==null||u.getRawUserInfo()!=null||u.getPort()!=-1||p==null)return "";
            if(h.equalsIgnoreCase("youtu.be"))id=p.startsWith("/")?p.substring(1):"";
            else if(h.equalsIgnoreCase("youtube.com")||h.equalsIgnoreCase("www.youtube.com")||h.equalsIgnoreCase("m.youtube.com")){
                if(p.equals("/watch")&&u.getRawQuery()!=null){for(String q:u.getRawQuery().split("&"))if(q.startsWith("v=")){if(!id.isEmpty())return "";id=q.substring(2);}}
                else if(p.startsWith("/shorts/"))id=p.substring(8);
            }
            return id.matches("[A-Za-z0-9_-]{11}")?"https://youtu.be/"+id:"";
        }catch(Exception e){return "";}
    }
    public static List<String> fromText(String text){
        Set<String> out=new LinkedHashSet<>(); if(text==null||text.length()>16384)return new ArrayList<>();
        Matcher m=URL.matcher(text);while(m.find()&&out.size()<20){String s=swiss(m.group().replaceFirst("[.,;:!?)}\\]]+$",""));if(!s.isEmpty())out.add(s);}
        return new ArrayList<>(out);
    }
}
