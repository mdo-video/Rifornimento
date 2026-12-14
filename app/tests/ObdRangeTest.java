package com.mdovideo.rifornimento;
public class ObdRangeTest{
    static void check(boolean yes){if(!yes)throw new AssertionError();}
    public static void main(String[] args){
        ObdRange r=new ObdRange();
        for(long t=0;t<=360000;t+=5000)r.add(60.0,t,3.6,t,t);
        check(Math.abs(r.distance()-6)<0.001);
        check(Math.abs(r.average()-6)<0.001);
        r.reset();r.add(60.0,0L,3.6,0L,0);
        r.add(60.0,360000L,3.6,360000L,360000);
        check(r.average()==null&&r.distance()==0);
        r.reset();
        for(long t=0;t<=360000;t+=5000)r.add(60.0,t,null,t,t);
        check(r.average()==null);
        for(long t=0;t<=360000;t+=5000)r.add(60.0,t,3.6,t,t);
        for(long t=365000;t<=425000;t+=5000)r.add(0.0,t,0.9,t,t);
        check(r.average()>6);
        r.reset();
        for(long t=0;t<=120000;t+=5000)r.add(120.0,t,7.2,t,t);
        check(r.average()==null);
        System.out.println("OBD range integration tests passed");
    }
}
