package com.mdovideo.rifornimento;
import java.net.URL;
public class PhotoNetworkTest{
    public static void main(String[] args)throws Exception{
        for(String url:new String[]{"https://thumb.wikimedia.org/wikipedia/commons/thumb/a/a.jpg/330px-a.jpg","https://upload.wikimedia.org/wikipedia/commons/a/a.jpg","https://commons.wikimedia.org/w/api.php","https://it.wikipedia.org/w/api.php"})
            if(!PhotoNetwork.allowed(new URL(url)))throw new AssertionError(url);
        for(String url:new String[]{"http://thumb.wikimedia.org/a","https://thumb.wikimedia.org.evil.example/a","https://evil.example/a","https://user@thumb.wikimedia.org/a","https://thumb.wikimedia.org:8443/a"})
            if(PhotoNetwork.allowed(new URL(url)))throw new AssertionError(url);
        System.out.println("Wikimedia domains and secure redirect policy OK");
    }
}
