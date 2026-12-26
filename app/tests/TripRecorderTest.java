package com.mdovideo.rifornimento;
import java.nio.file.Files;
public class TripRecorderTest{
    static void check(boolean b,String m){if(!b)throw new AssertionError(m);}
    static void near(double n,double expected,String msg){check(Math.abs(n-expected)<1e-6,msg+": "+n);}
    static TripRecorder recorder()throws Exception{return new TripRecorder(Files.createTempDirectory("trip").toFile());}
    public static void main(String[] a)throws Exception{
        java.io.File d=Files.createTempDirectory("trip").toFile();
        TripRecorder r=new TripRecorder(d);
        r.add(1000,0d,0d,null);check(r.current()==null,"no ghost trip");
        for(int i=0;i<=360;i++)r.add(10000+i*10000L,36d,2000d,3.6);
        TripRecorder.Trip t=r.current();
        near(t.km,36,"distance integral");near(t.litres,3.6,"fuel integral");near(t.lPer100(),10,"weighted consumption");
        check(r.samples(t).size()==361,"saved temporal samples");
        r=new TripRecorder(d);r.add(t.lastAt+90000,36d,2000d,null);
        check(r.current().start==t.start&&Math.abs(r.current().km-36)<1e-6,"restart and gap: same trip, no invented km");
        check(r.current().distancePartial,"gap flagged");
        r.add(t.lastAt+400000,36d,2000d,null);r.add(t.lastAt+410000,36d,2000d,null);
        check(r.history().size()==1&&Double.isNaN(r.current().litresOrNaN()),"new trip, unknown fuel");
        r=recorder();r.add(1000,30d,2000d,3d);r.add(6000,30d,2000d,3d);
        double km=r.current().km;r.disconnected();r.add(11000,30d,2000d,3d);
        near(r.current().km,km,"disconnect does not bridge even short gap");
        check(r.samples(r.current()).stream().anyMatch(x->Double.isNaN(x.speed)),"chart break");
        r.disconnected();r.expire(132000);check(r.current()==null&&r.history().size()==1,"disconnect finalization");
        check(r.history().get(0).km<.1,"very short trip preserved");
        long oldStart=r.history().get(0).start;r.delete(oldStart);check(r.history().isEmpty(),"delete trip");
        r=recorder();
        r.add(1000,36d,1800d,null,null,80d,null,0,6,1.8);
        r.add(11000,36d,1800d,null,null,80d,null,0,6,1.8);
        t=r.current();near(t.km,.1,"reference km");near(t.reportLitres(),.006,"distance reference estimate");check(t.estimated(),"reference flagged");
        near(t.cost(),.0108,"price fixed at trip start");
        r.add(21000,0d,900d,null,null,81d,null,0,10,2);
        r.add(31000,0d,900d,null,null,82d,null,0,10,2);
        t=r.current();check(t.referenceOnly(),"insufficient fuel coverage uses labelled trip reference");near(t.reportLitres(),t.km*6/100,"no invented idle litres");
        r=recorder();r.add(1000,0d,800d,.8);r.add(11000,0d,800d,.8);r.disconnected();r.expire(132000);
        t=r.history().get(0);near(t.litres,.8*10000/3600000,"idle fuel");check(t.idleMs==10000&&t.km==0,"idle-only trip preserved");
        r=recorder();r.add(1000,36d,2000d,null,14.7*745/3600,80d,null,0,6,1.8);
        r.add(11000,36d,2000d,null,14.7*745/3600,81d,null,0,6,1.8);
        t=r.current();near(t.litres,10000/3600000.0,"MAF approximate fuel");check(t.estimated(),"MAF labelled estimated");
        check(TripRecorder.Trip.parse("1;2;1000;0;1000;2;0.1;0.01;10;10;1")!=null,"legacy trip compatible");
        System.out.println("TripRecorderTest OK");
    }
}
