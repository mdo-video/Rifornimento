package com.mdovideo.rifornimento;
import android.content.Context;
import btools.router.*;
import java.io.*;
import java.util.*;
import org.json.JSONObject;

/** BRouter 1.7.10 engine, compiled into Rifornimento. */
final class EmbeddedRouting {
    static final String VERSION="1.7.10", PROFILE="car-fast";
    private static final Object LOCK=new Object();
    static File segments(Context c){return new File(c.getFilesDir(),"routing/segments4");}
    static boolean segmentName(String s){return s!=null&&s.matches("[EW][0-9]{1,3}_[NS][0-9]{1,2}\\.rd5");}
    static File[] maps(Context c){File[] files=segments(c).listFiles(new FilenameFilter(){public boolean accept(File d,String n){return segmentName(n)&&new File(d,n).isFile()&&new File(d,n).length()>0;}});return files==null?new File[0]:files;}
    static String tile(TripLogic.Point p){int x=(int)Math.floor(p.lng/5)*5,y=(int)Math.floor(p.lat/5)*5;return (x<0?"W":"E")+Math.abs(x)+"_"+(y<0?"S":"N")+Math.abs(y)+".rd5";}
    private static File profiles(Context c,String profile)throws IOException{
        File dir=new File(c.getFilesDir(),"routing/profiles-"+VERSION);
        if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException("BRouter: spazio profili non disponibile.");
        for(String name:new String[]{"lookups.dat",profile+".brf"}){
            File dest=new File(dir,name);
            if(dest.isFile()&&dest.length()>0)continue;
            File tmp=File.createTempFile("profile-",".tmp",dir);
            try{
                try(InputStream in=c.getAssets().open("brouter/"+name);OutputStream out=new FileOutputStream(tmp)){byte[] buf=new byte[8192];int n;while((n=in.read(buf))!=-1)out.write(buf,0,n);}
                if(!tmp.renameTo(dest))throw new IOException("BRouter: profilo non salvato.");
            }finally{tmp.delete();}
        }
        return dir;
    }
    static JSONObject leg(Context c,TripLogic.Point a,TripLogic.Point b,String routeProfile)throws Exception{
        if(!Arrays.asList("car-fast","car-eco","car-fast-avoid-tolls").contains(routeProfile))throw new IOException("Profilo non supportato");
        synchronized(LOCK){
            if(Thread.currentThread().isInterrupted())throw new InterruptedException();
            File dir=segments(c);
            for(TripLogic.Point p:new TripLogic.Point[]{a,b})if(!new File(dir,tile(p)).isFile()||new File(dir,tile(p)).length()<1024)throw RoutingFailure.missing(tile(p));
            File profile=new File(profiles(c,routeProfile),routeProfile+".brf");
            Runtime runtime=Runtime.getRuntime();
            int memory=(int)Math.max(24,Math.min(96,runtime.maxMemory()/1024/1024/3));
            try{return run(dir,profile,a,b,memory);}
            catch(RoutingFailure first){
                if(first.kind!=RoutingFailure.MEMORY||Thread.currentThread().isInterrupted())throw first;
                long free=runtime.maxMemory()-(runtime.totalMemory()-runtime.freeMemory());
                int next=RoutingFailure.retryMemory(memory,runtime.maxMemory(),free);
                if(next==memory)throw first;
                android.util.Log.i("Rifornimento","BRouter: retry memory "+memory+" -> "+next+" MB");
                return run(dir,profile,a,b,next);
            }
        }
    }
    private static JSONObject run(File dir,File profile,TripLogic.Point a,TripLogic.Point b,int memory)throws Exception{
            RoutingContext rc=new RoutingContext();rc.localFunction=profile.getAbsolutePath();rc.memoryclass=memory;
            RoutingParamCollector collector=new RoutingParamCollector();
            List<OsmNodeNamed> waypoints=collector.readPositions(new double[]{a.lng,b.lng},new double[]{a.lat,b.lat});
            Map<String,String> params=new HashMap<String,String>();params.put("timode","0");collector.setParams(rc,waypoints,params);
            final RoutingEngine engine=new RoutingEngine(null,null,dir,waypoints,rc);engine.quite=true;
            final Thread caller=Thread.currentThread();
            final java.util.concurrent.atomic.AtomicBoolean done=new java.util.concurrent.atomic.AtomicBoolean(false);
            Thread monitor=new Thread(new Runnable(){public void run(){while(!done.get()){if(caller.isInterrupted()){engine.terminate();return;}try{Thread.sleep(150);}catch(InterruptedException e){return;}}}},"routing-cancel");monitor.setDaemon(true);monitor.start();
            try{
                engine.doRun(120000);
                if(caller.isInterrupted())throw new InterruptedException();
                OsmTrack track=engine.getFoundTrack();
                if(engine.getErrorMessage()!=null||track==null)throw RoutingFailure.classify(engine.getErrorMessage());
                return BRouterRouting.convert(new FormatJson(rc).format(track));
            }finally{done.set(true);monitor.interrupt();}
    }
}
