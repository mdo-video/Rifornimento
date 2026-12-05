package com.mdovideo.rifornimento;
import java.io.*;
import java.net.*;
import java.security.*;
import java.util.Locale;
final class ReleaseIntegrity {
    static boolean tag(String s){return s!=null&&s.matches("v[0-9]{1,9}(?:\\.[0-9]{1,9}){1,5}");}
    static boolean digest(String s){return s!=null&&s.matches("sha256:[0-9a-f]{64}");}
    static boolean asset(String url,String version){
        return tag(version)&&("https://github.com/mdo-video/Rifornimento/releases/download/"+version+"/Rifornimento.apk").equals(url);
    }
    static boolean downloadHost(URL url){
        String h=url.getHost().toLowerCase(Locale.ROOT);
        return "https".equals(url.getProtocol())&&url.getUserInfo()==null&&(url.getPort()==-1||url.getPort()==443)
            &&(h.equals("github.com")||h.equals("release-assets.githubusercontent.com")||h.equals("objects.githubusercontent.com")||h.equals("github-releases.githubusercontent.com"));
    }
    static String sha256(File f)throws IOException{
        try{
            MessageDigest md=MessageDigest.getInstance("SHA-256");
            try(InputStream in=new FileInputStream(f)){byte[] buf=new byte[65536];int n;while((n=in.read(buf))!=-1)md.update(buf,0,n);}
            StringBuilder hex=new StringBuilder("sha256:");for(byte n:md.digest())hex.append(String.format(Locale.ROOT,"%02x",n&255));return hex.toString();
        }catch(NoSuchAlgorithmException e){throw new IOException(e);}
    }
    static boolean matches(File file,String expected,long size)throws IOException{
        return digest(expected)&&size>0&&file.isFile()&&file.length()==size&&expected.equals(sha256(file));
    }
}
