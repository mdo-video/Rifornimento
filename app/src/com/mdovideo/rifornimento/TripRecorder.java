package com.mdovideo.rifornimento;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/** One local trip per vehicle. No extrapolation across missing samples or disconnections. */
final class TripRecorder {
    static final long MERGE_MS=120000L, MAX_STEP_MS=20000L, PLOT_MS=5000L;
    static final class Trip {
        long start,end,drivingMs,idleMs,fuelMs,lastAt,estimatedMs,observedMs,lastPlot;
        double km,litres,maxKmh=-1,lastKmh=-1,lastRate=-1,reference=-1,price=-1,lastOdo=-1;
        double maxRpm=-1,rpmSum; long rpmMs;
        int lastSource, fuel=-1;
        boolean gap, referenceUsed, distancePartial, lastRunning;
        double litresOrNaN(){return fuelMs>0?litres:Double.NaN;}
        boolean fuelComplete(){return fuelMs>0&&observedMs>0&&fuelMs>=observedMs*.95;}
        boolean estimated(){return estimatedMs>0||referenceUsed;}
        double lPer100(){return fuelComplete()&&km>=.1?litres/km*100:Double.NaN;}
        boolean referenceOnly(){return !fuelComplete()&&reference>0&&km>0;}
        double reportLitres(){return referenceOnly()?km*reference/100:fuelComplete()?litres:Double.NaN;}
        double reportAverage(){return km>=.1?reportLitres()/km*100:Double.NaN;}
        double cost(){return price>0?reportLitres()*price:Double.NaN;}
        String fuelLabel(){return referenceOnly()?"Stima da distanza e consumo di riferimento":!fuelComplete()?"Carburante non completo":referenceUsed?"Stima mista · riferimento km":estimated()?"Stima mista · MAF":"Misurato da centralina";}
        double averageSpeed(){return drivingMs>0?km*3600000/drivingMs:Double.NaN;}
        String line(){return start+";"+end+";"+drivingMs+";"+idleMs+";"+fuelMs+";"+lastAt+";"+km+";"+litres+";"+maxKmh+";"+lastKmh+";"+lastRate+";"+estimatedMs+";"+observedMs+";"+lastPlot+";"+reference+";"+price+";"+lastOdo+";"+maxRpm+";"+rpmSum+";"+rpmMs+";"+lastSource+";"+fuel+";"+gap+";"+referenceUsed+";"+distancePartial+";"+lastRunning;}
        static Trip parse(String s){
            try{
                String[] p=s.trim().split(";");Trip t=new Trip();
                t.start=Long.parseLong(p[0]);t.end=Long.parseLong(p[1]);t.drivingMs=Long.parseLong(p[2]);t.idleMs=Long.parseLong(p[3]);t.fuelMs=Long.parseLong(p[4]);t.lastAt=Long.parseLong(p[5]);
                t.km=Double.parseDouble(p[6]);t.litres=Double.parseDouble(p[7]);t.maxKmh=Double.parseDouble(p[8]);t.lastKmh=Double.parseDouble(p[9]);t.lastRate=Double.parseDouble(p[10]);t.observedMs=t.drivingMs+t.idleMs;
                if(p.length>=25){t.estimatedMs=Long.parseLong(p[11]);t.observedMs=Long.parseLong(p[12]);t.lastPlot=Long.parseLong(p[13]);t.reference=Double.parseDouble(p[14]);t.price=Double.parseDouble(p[15]);t.lastOdo=Double.parseDouble(p[16]);t.maxRpm=Double.parseDouble(p[17]);t.rpmSum=Double.parseDouble(p[18]);t.rpmMs=Long.parseLong(p[19]);t.lastSource=Integer.parseInt(p[20]);t.fuel=Integer.parseInt(p[21]);t.gap=Boolean.parseBoolean(p[22]);t.referenceUsed=Boolean.parseBoolean(p[23]);t.distancePartial=Boolean.parseBoolean(p[24]);t.lastRunning=p.length>25?Boolean.parseBoolean(p[25]):t.lastKmh>0;}
                else{t.lastSource=t.lastRate>=0?1:0;t.gap=true;}
                return t;
            }catch(RuntimeException e){return null;}
        }
    }
    static final class Sample {
        final long at; final double km,speed,rpm,temp,rate,litres; final int source;
        Sample(long a,double k,double s,double r,double t,double f,double l,int src){at=a;km=k;speed=s;rpm=r;temp=t;rate=f;litres=l;source=src;}
        String line(){return at+";"+km+";"+speed+";"+rpm+";"+temp+";"+rate+";"+litres+";"+source;}
        static Sample parse(String s){try{String[] p=s.split(";");return new Sample(Long.parseLong(p[0]),Double.parseDouble(p[1]),Double.parseDouble(p[2]),Double.parseDouble(p[3]),Double.parseDouble(p[4]),Double.parseDouble(p[5]),Double.parseDouble(p[6]),Integer.parseInt(p[7]));}catch(RuntimeException e){return null;}}
    }
    private final Path dir,open,done;
    // The service and activity share this lock even when they create separate recorder instances.
    private static final Object LOCK=new Object();
    TripRecorder(File folder){folder.mkdirs();dir=folder.toPath();open=dir.resolve("open.csv");done=dir.resolve("trips.csv");}
    private Path samples(long start){return dir.resolve("samples-"+start+".csv");}
    private static double valid(Double v,double min,double max){return v!=null&&Double.isFinite(v)&&v>=min&&v<=max?v:Double.NaN;}
    private static double orUnknown(double v){return Double.isFinite(v)?v:-1;}
    private static void writeAtomic(Path p,String s)throws IOException{
        Path tmp=p.resolveSibling(p.getFileName()+".tmp");Files.write(tmp,s.getBytes(StandardCharsets.UTF_8));
        try{Files.move(tmp,p,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}
        catch(AtomicMoveNotSupportedException e){Files.move(tmp,p,StandardCopyOption.REPLACE_EXISTING);}
    }
    Trip current(){synchronized(LOCK){try{return Files.exists(open)?Trip.parse(new String(Files.readAllBytes(open),StandardCharsets.UTF_8)):null;}catch(IOException e){return null;}}}
    void add(long at,Double speed,Double rpm,Double rate)throws IOException{add(at,speed,rpm,rate,null,null,null,-1,-1,-1);}
    /** rate: ECU L/h. For gasoline only, fresh MAF g/s permits an approximate
     * stoichiometric estimate; reference L/100 km is the last fallback. */
    void add(long at,Double speed,Double rpm,Double rate,Double maf,Double temperature,Double odometer,int fuel,double reference,double price)throws IOException{
        synchronized(LOCK){
            Trip t=current();
            if(t!=null&&at-t.end>MERGE_MS){close();t=null;}
            double v=valid(speed,0,250), rev=valid(rpm,0,12000), odo=valid(odometer,0,3000000);
            double f=valid(rate,0,100), mass=valid(maf,0,250), temp=valid(temperature,-40,215);
            boolean running=v>0||rev>0;
            int source=Double.isFinite(f)?1:0;
            if(source==0&&fuel==0&&rev>0&&mass>0){f=mass*3600/(14.7*745);if(f<=100)source=2;else f=Double.NaN;}
            if(t==null){
                if(!running)return;
                t=new Trip();t.start=t.end=at;t.fuel=fuel;t.reference=reference>0&&reference<=50?reference:-1;t.price=price>0&&price<=10?price:-1;
            }else{
                long dt=at-t.lastAt;
                if(dt<=0)return;
                if(!t.gap&&dt<=MAX_STEP_MS){
                    if(running||t.lastRunning){
                        t.observedMs+=dt;
                        double step=Double.NaN;
                        if(Double.isFinite(v)&&t.lastKmh>=0){
                            if(v>0||t.lastKmh>0)t.drivingMs+=dt;else if(running||t.lastRunning)t.idleMs+=dt;
                            step=(v+t.lastKmh)/2*dt/3600000.0;
                        }
                        // Prefer a plausible positive odometer delta when speed is missing.
                        // A coarse 0.1 km PID is not suitable for replacing each speed interval.
                        if(!Double.isFinite(step)&&Double.isFinite(odo)&&t.lastOdo>=0){
                            double d=odo-t.lastOdo;if(d>=0&&d<=250*dt/3600000.0+.1)step=d;
                        }
                        if(Double.isFinite(step))t.km+=step;else t.distancePartial=true;
                        if(source>0&&t.lastSource>0&&t.lastRate>=0){
                            t.litres+=(f+t.lastRate)/2*dt/3600000.0;t.fuelMs+=dt;
                            if(source!=1||t.lastSource!=1)t.estimatedMs+=dt;
                        }else if(t.reference>0&&Double.isFinite(step)&&(v>0||t.lastKmh>0)){
                            t.litres+=step*t.reference/100;t.fuelMs+=dt;t.estimatedMs+=dt;t.referenceUsed=true;
                        }
                        if(Double.isFinite(rev)){t.rpmSum+=rev*dt;t.rpmMs+=dt;}
                    }
                }else{t.distancePartial=true;}
            }
            boolean breakLine=t.gap||(t.lastAt>0&&at-t.lastAt>MAX_STEP_MS);
            t.lastAt=at;t.lastKmh=orUnknown(v);t.lastRate=orUnknown(f);t.lastSource=source;t.lastOdo=orUnknown(odo);
            if(Double.isFinite(v))t.maxKmh=Math.max(t.maxKmh,v);
            if(Double.isFinite(rev))t.maxRpm=Math.max(t.maxRpm,rev);
            if(running)t.end=at;
            t.gap=false;t.lastRunning=running;
            if(breakLine||t.lastPlot==0||at-t.lastPlot>=PLOT_MS||!running){
                // Explicit break sample ensures charts never join across an interruption.
                if(breakLine&&t.lastPlot>0)appendSample(t.start,new Sample(Math.max(t.lastPlot+1,at-1),t.km,Double.NaN,Double.NaN,Double.NaN,Double.NaN,Double.NaN,0));
                double shownRate=source>0?f:t.reference>0&&v>0?v*t.reference/100:Double.NaN;
                appendSample(t.start,new Sample(at,t.km,v,rev,temp,shownRate,t.litresOrNaN(),source>0?source:Double.isFinite(shownRate)?3:0));t.lastPlot=at;
            }
            writeAtomic(open,t.line());
        }
    }
    private void appendSample(long start,Sample s)throws IOException{
        Files.write(samples(start),(s.line()+"\n").getBytes(StandardCharsets.UTF_8),StandardOpenOption.CREATE,StandardOpenOption.APPEND);
    }
    List<Sample> samples(Trip t)throws IOException{synchronized(LOCK){
        List<Sample> list=new ArrayList<>();Path p=samples(t.start);
        if(Files.exists(p))for(String s:Files.readAllLines(p,StandardCharsets.UTF_8)){Sample a=Sample.parse(s);if(a!=null&&a.at<=t.lastAt&&(list.isEmpty()||a.at>list.get(list.size()-1).at))list.add(a);}
        return list;
    }}
    void disconnected()throws IOException{synchronized(LOCK){Trip t=current();if(t!=null&&!t.gap){t.gap=true;t.lastKmh=t.lastRate=-1;t.lastSource=0;t.lastOdo=-1;t.lastRunning=false;writeAtomic(open,t.line());}}}
    void expire(long now)throws IOException{synchronized(LOCK){Trip t=current();if(t!=null&&now-t.end>MERGE_MS)close();}}
    void close()throws IOException{synchronized(LOCK){
        Trip t=current();if(t==null)return;
        // Persist even short trips and engine-idle-only sessions.
        if(!history().stream().anyMatch(x->x.start==t.start)){
            List<Trip> all=history();all.add(t);writeHistory(all);
        }
        Files.deleteIfExists(open);
    }}
    private void writeHistory(List<Trip> list)throws IOException{
        StringBuilder b=new StringBuilder();for(Trip t:list)b.append(t.line()).append('\n');writeAtomic(done,b.toString());
    }
    void delete(long start)throws IOException{synchronized(LOCK){
        Trip o=current();if(o!=null&&o.start==start)throw new IOException("Viaggio in corso");
        List<Trip> all=history();all.removeIf(t->t.start==start);writeHistory(all);Files.deleteIfExists(samples(start));
    }}
    /** Completed, direct ECU measurements only. Never feed an estimated trip back
     * into the range calculation. Minimum 10 km, last 30 days, at most 20 trips. */
    double recentMeasuredAverage(long now,int requestedFuel)throws IOException{synchronized(LOCK){
        List<Trip> list=history();list.sort((a,b)->Long.compare(b.end,a.end));
        double km=0,l=0;int n=0;
        for(Trip t:list){
            if(t.fuel!=requestedFuel||t.estimated()||t.distancePartial||!t.fuelComplete()||
                t.end>now||now-t.end>30L*86400000||t.km<.1)continue;
            double avg=t.lPer100();if(!Double.isFinite(avg)||avg<1||avg>50)continue;
            km+=t.km;l+=t.litres;if(++n>=20)break;
        }
        return km>=10?100*l/km:Double.NaN;
    }}
    List<Trip> history()throws IOException{synchronized(LOCK){
        List<Trip> list=new ArrayList<>();
        if(Files.exists(done))for(String s:Files.readAllLines(done,StandardCharsets.UTF_8)){Trip t=Trip.parse(s);if(t!=null)list.add(t);}
        return list;
    }}
}
