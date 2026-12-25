package com.mdovideo.rifornimento;
import java.nio.file.Files;
public class TripRecorderTest{
    static void check(boolean b,String m){if(!b)throw new AssertionError(m);}
    public static void main(String[] a)throws Exception{
        java.io.File d=Files.createTempDirectory("trip").toFile();
        TripRecorder r=new TripRecorder(d);
        r.add(1000,0d,0d,null);check(r.current()==null,"no ghost trip");
        for(int i=0;i<=360;i++)r.add(10000+i*10000L,36d,2000d,3.6);
        TripRecorder.Trip t=r.current();
        check(Math.abs(t.km-36)<1e-6&&Math.abs(t.litres-3.6)<1e-6&&Math.abs(t.lPer100()-10)<1e-6,"integration");
        r=new TripRecorder(d);r.add(t.lastAt+90000,36d,2000d,null);
        check(r.current().start==t.start&&Math.abs(r.current().km-36)<1e-6,"restart and gap: same trip, no invented km");
        r.add(t.lastAt+400000,36d,2000d,null);r.add(t.lastAt+410000,36d,2000d,null);
        check(r.history().size()==1&&Double.isNaN(r.current().litresOrNaN()),"new trip, unknown fuel");
        System.out.println("TripRecorderTest OK");
    }
}
