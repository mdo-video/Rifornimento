package com.mdovideo.rifornimento;
import java.net.URL;
import java.util.Locale;
final class PhotoNetwork {
    static boolean allowed(URL url){
        if(!"https".equals(url.getProtocol())||url.getUserInfo()!=null||(url.getPort()!=-1&&url.getPort()!=443))return false;
        String host=url.getHost().toLowerCase(Locale.ROOT);
        return host.equals("commons.wikimedia.org")||host.equals("upload.wikimedia.org")||host.equals("thumb.wikimedia.org")||host.equals("it.wikipedia.org")||host.equals("en.wikipedia.org");
    }
}
