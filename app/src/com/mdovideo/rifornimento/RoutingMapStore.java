package com.mdovideo.rifornimento;
import android.content.Context;
import btools.mapaccess.PhysicalFile;
import java.io.*;
import java.net.*;
import java.util.*;

final class RoutingMapStore {
    static final String SOURCE="https://brouter.de/brouter/segments4/";
    static final long MAX_FILE=600L*1024*1024, MARGIN=32L*1024*1024;
    static final String[] ITALY={"E5_N35.rd5","E5_N40.rd5","E5_N45.rd5","E10_N35.rd5","E10_N40.rd5","E10_N45.rd5","E15_N35.rd5","E15_N40.rd5"};
    static final String[] NORTH={"E5_N40.rd5","E5_N45.rd5","E10_N40.rd5","E10_N45.rd5"};
    static final String[] CENTER={"E10_N40.rd5","E10_N45.rd5","E15_N40.rd5"};
    static final String[] SOUTH={"E10_N35.rd5","E10_N40.rd5","E15_N35.rd5","E15_N40.rd5"};
    static final String[] ISLANDS={"E5_N35.rd5","E5_N40.rd5","E10_N35.rd5","E10_N40.rd5","E15_N35.rd5"};
    interface Progress {void bytes(long n,long total);}
    static File dir(Context c)throws IOException{File d=EmbeddedRouting.segments(c);if(!d.isDirectory()&&!d.mkdirs())throw new IOException("Spazio mappe non disponibile");return d;}
    static long revision(Context c){return c.getSharedPreferences("trip_private",Context.MODE_PRIVATE).getLong("routing_maps_revision",0);}
    static synchronized void changed(Context c){c.getSharedPreferences("trip_private",Context.MODE_PRIVATE).edit().putLong("routing_maps_revision",revision(c)+1).commit();}
    static void validate(File f)throws IOException{
        if(f.length()<1024||PhysicalFile.checkVersionIntegrity(f)!=11)throw new IOException("Mappa non compatibile con BRouter 1.7.10 (lookup 11)");
        if(PhysicalFile.checkFileIntegrity(f)!=null)throw new IOException("Mappa danneggiata");
    }
    static void save(Context c,File temp,String name)throws IOException{
        validate(temp);
        if(Thread.currentThread().isInterrupted())throw new InterruptedIOException("Operazione annullata");
        if(!temp.renameTo(new File(dir(c),name)))throw new IOException("Salvataggio non riuscito");
        changed(c);
    }
    static void download(Context c,String name,Progress progress)throws Exception{
        if(!Arrays.asList(ITALY).contains(name))throw new IOException("Zona non supportata");
        if(Thread.currentThread().isInterrupted())throw new InterruptedException();
        File d=dir(c);File temp=File.createTempFile("download-",".tmp",d);
        HttpURLConnection conn=null;
        try{
            conn=(HttpURLConnection)new URL(SOURCE+name).openConnection();
            conn.setInstanceFollowRedirects(false);conn.setConnectTimeout(15000);conn.setReadTimeout(20000);
            conn.setRequestProperty("User-Agent","Rifornimento/1.65 (+https://github.com/mdo-video/Rifornimento)");
            conn.setRequestProperty("Accept-Encoding","identity");
            int code=conn.getResponseCode();
            if(code==429||code==503)throw new IOException("Server temporaneamente occupato; riprova più tardi");
            if(code!=200)throw new IOException("Download non disponibile (HTTP "+code+")");
            long expected=conn.getContentLengthLong();
            if(expected==0||expected>MAX_FILE)throw new IOException("Dimensione mappa non valida");
            if(d.getUsableSpace()<MARGIN+Math.max(0,expected))throw new IOException("Spazio libero insufficiente");
            long total=0,last=0;
            try(InputStream in=conn.getInputStream();FileOutputStream out=new FileOutputStream(temp)){
                byte[] buf=new byte[65536];int n;
                while((n=in.read(buf))!=-1){
                    if(Thread.currentThread().isInterrupted())throw new InterruptedException();
                    total+=n;if(total>MAX_FILE||d.getUsableSpace()<MARGIN)throw new IOException("Spazio o dimensione limite");
                    out.write(buf,0,n);long now=android.os.SystemClock.elapsedRealtime();
                    if(now-last>250){progress.bytes(total,expected);last=now;}
                }
                out.getFD().sync();
            }
            if(expected>0&&total!=expected)throw new IOException("Download incompleto");
            progress.bytes(total,total);save(c,temp,name);
        }finally{if(conn!=null)conn.disconnect();temp.delete();}
    }
    static boolean remove(Context c,String name){if(!EmbeddedRouting.segmentName(name))return false;File f=new File(EmbeddedRouting.segments(c),name);if(!f.delete())return false;changed(c);return true;}
}
