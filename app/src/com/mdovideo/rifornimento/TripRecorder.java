package com.mdovideo.rifornimento;
import java.io.*;
import java.nio.file.*;
import java.util.*;

/** Automatic OBD trip log. One open trip per directory (vehicle), saved at every sample.
 *  A trip closes after more than 120 s without running engine or movement. Unknown values stay unknown. */
final class TripRecorder {
    static final long MERGE_MS=120000L, MAX_STEP_MS=20000L;
    static final class Trip {
        long start,end,drivingMs,idleMs,fuelMs,lastAt;
        double km,litres,maxKmh,lastKmh=-1,lastRate=-1;
        double litresOrNaN(){return fuelMs>0?litres:Double.NaN;}
        /** True only if fuel flow covered at least 95% of the measured time. */
        boolean fuelComplete(){return fuelMs>0&&fuelMs>=(drivingMs+idleMs)*.95;}
        double lPer100(){return fuelComplete()&&km>=.1?litres/km*100:Double.NaN;}
        String line(){return start+";"+end+";"+drivingMs+";"+idleMs+";"+fuelMs+";"+lastAt+";"+km+";"+litres+";"+maxKmh+";"+lastKmh+";"+lastRate;}
        static Trip parse(String s){
            try{String[] p=s.trim().split(";");Trip t=new Trip();
                t.start=Long.parseLong(p[0]);t.end=Long.parseLong(p[1]);t.drivingMs=Long.parseLong(p[2]);t.idleMs=Long.parseLong(p[3]);t.fuelMs=Long.parseLong(p[4]);t.lastAt=Long.parseLong(p[5]);
                t.km=Double.parseDouble(p[6]);t.litres=Double.parseDouble(p[7]);t.maxKmh=Double.parseDouble(p[8]);t.lastKmh=Double.parseDouble(p[9]);t.lastRate=Double.parseDouble(p[10]);return t;
            }catch(RuntimeException e){return null;}
        }
    }
    private final Path open,done;
    TripRecorder(File dir){dir.mkdirs();open=new File(dir,"open.csv").toPath();done=new File(dir,"trips.csv").toPath();}
    Trip current(){
        try{return Files.exists(open)?Trip.parse(new String(Files.readAllBytes(open),"UTF-8")):null;}catch(IOException e){return null;}
    }
    /** speed km/h, rpm, rate L/h (PID 5E): pass null when not available. */
    void add(long at,Double speed,Double rpm,Double rate)throws IOException{
        Trip t=current();
        if(t!=null&&at-t.end>MERGE_MS){close();t=null;}
        double v=speed!=null&&speed>=0&&speed<=250?speed:-1;
        double r=rate!=null&&rate>=0&&rate<=100?rate:-1;
        boolean running=v>0||(rpm!=null&&rpm>0);
        if(t==null){if(!running)return;t=new Trip();t.start=t.end=at;}
        else{
            long dt=at-t.lastAt;
            if(dt<=0)return;
            if(dt<=MAX_STEP_MS){
                if(v>=0&&t.lastKmh>=0){
                    t.km+=(v+t.lastKmh)/2*dt/3600000.0;
                    if(v>0||t.lastKmh>0)t.drivingMs+=dt;else if(running)t.idleMs+=dt;
                    if(r>=0&&t.lastRate>=0){t.litres+=(r+t.lastRate)/2*dt/3600000.0;t.fuelMs+=dt;}
                }
            }
        }
        t.lastAt=at;t.lastKmh=v;t.lastRate=r;t.maxKmh=Math.max(t.maxKmh,v);
        if(running)t.end=at;
        Path tmp=open.resolveSibling("open.tmp");
        Files.write(tmp,t.line().getBytes("UTF-8"));
        Files.move(tmp,open,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);
    }
    private void close()throws IOException{
        Trip t=current();
        if(t!=null&&t.km>=.1&&!history().stream().anyMatch(x->x.start==t.start))
            Files.write(done,(t.line()+"\n").getBytes("UTF-8"),StandardOpenOption.CREATE,StandardOpenOption.APPEND);
        Files.deleteIfExists(open);
    }
    void delete(long start)throws IOException{
        StringBuilder keep=new StringBuilder();
        for(Trip t:history())if(t.start!=start)keep.append(t.line()).append('\n');
        Files.write(done,keep.toString().getBytes("UTF-8"));
        Trip o=current();if(o!=null&&o.start==start)Files.delete(open);
    }
    List<Trip> history()throws IOException{
        List<Trip> list=new ArrayList<>();
        if(Files.exists(done))for(String s:Files.readAllLines(done)){Trip t=Trip.parse(s);if(t!=null)list.add(t);}
        return list;
    }
}
