package com.mdovideo.rifornimento;
import java.util.ArrayDeque;
/** Integrates actual standard OBD fuel rate and road speed; never bridges missing samples. */
final class ObdRange {
    private static final long MAX_GAP=15000L,MAX_WINDOW=1800000L;
    private static final double MIN_KM=5.0,MIN_LITRES=0.1;
    private static final class Segment {
        final long end,dt;final double km,litres;
        Segment(long e,long t,double k,double l){end=e;dt=t;km=k;litres=l;}
    }
    private final ArrayDeque<Segment> samples=new ArrayDeque<>();
    private long previousAt=-1, duration;
    private double previousSpeed,previousRate,km,litres;
    void reset(){samples.clear();previousAt=-1;duration=0;km=0;litres=0;}
    void gap(){previousAt=-1;}
    void add(Double speed,Long speedAt,Double rate,Long rateAt,long now){
        if(speed==null||rate==null||speedAt==null||rateAt==null||!Double.isFinite(speed)||!Double.isFinite(rate)||speed<0||speed>255||rate<0||rate>300||speedAt<0||rateAt<0||speedAt>now||rateAt>now||now-speedAt>MAX_GAP||now-rateAt>MAX_GAP||Math.abs(speedAt-rateAt)>8000L){gap();return;}
        long at=Math.max(speedAt,rateAt);
        if(at==previousAt)return;
        if(previousAt>=0&&at>previousAt&&at-previousAt<=MAX_GAP){
            long dt=at-previousAt;
            double d=(previousSpeed+speed)*0.5*dt/3600000.0;
            double l=(previousRate+rate)*0.5*dt/3600000.0;
            samples.addLast(new Segment(at,dt,d,l));duration+=dt;km+=d;litres+=l;
        }
        previousAt=at;previousSpeed=speed;previousRate=rate;
        while(!samples.isEmpty()&&(at-samples.peekFirst().end>MAX_WINDOW||km>30.0||samples.size()>1800)){
            Segment s=samples.removeFirst();duration-=s.dt;km-=s.km;litres-=s.litres;
        }
    }
    Double average(){
        if(km<MIN_KM||litres<MIN_LITRES||duration<180000L)return null;
        double v=100.0*litres/km;
        return Double.isFinite(v)&&v>=1&&v<=50?v:null;
    }
    double distance(){return Math.max(0,km);}
}
