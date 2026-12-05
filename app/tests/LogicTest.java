package com.mdovideo.rifornimento;
import java.util.*;
public class LogicTest {
    static void check(boolean b,String msg){if(!b)throw new AssertionError(msg);}
    public static void main(String[] args){
        List<History.Entry> old=History.migrate(Arrays.asList(20.0,40.0,Double.NaN,-3.0));
        check(old.size()==2&&old.get(0).time==0,"legacy date");
        long now=System.currentTimeMillis();old.add(new History.Entry(now,30,0));
        List<History.Entry> copy=History.decode(History.encode(old));
        check(copy.size()==3&&History.sum(copy)==90,"history encoding");
        check(History.month(copy,now,0)==30,"legacy excluded from month");
        check(History.decode("bad;0:25:0;0:NaN:0").size()==1,"invalid history");
        Fuel.Dataset d=new Fuel.Dataset();Fuel.Station st=new Fuel.Station();st.air=2;st.price[0][0]=1.7;d.stations.add(st);
        Fuel.Option o=Fuel.options(d,0,0,20,6).get(0);
        check(Math.abs(o.total-(34+2*2*1.3*6/100*1.7))<.000001,"round trip");
        check(Math.abs(Fuel.zoneStats(d,0,0)[0]-1.7)<.000001,"zone mean");
        check(Math.abs(Fuel.haversine(42,14,42,14))<.000001,"distance");
        st.price[0][1]=1.9;
        Fuel.Station second=new Fuel.Station();second.air=2.1;second.price[0][1]=1.6;d.stations.add(second);
        check(st.priceFor(0,Fuel.AUTO)==1.7&&second.priceFor(0,Fuel.AUTO)==1.6,"automatic modes");
        check(Math.abs(Fuel.referencePrice(d,0)-1.7)<1e-9,"fixed quantity self reference");
        List<Fuel.Option> both=Fuel.options(d,0,Fuel.AUTO,20,6);
        check(both.get(0).mode==Fuel.SELF&&both.get(1).mode==Fuel.FULL,"actual mode");
        check(Fuel.recommended(both,.25)==both.get(1),"automatic cheaper mode");
        check(Fuel.recommended(both,5)==both.get(0),"minimum saving");
        check(Fuel.cheapest(Fuel.options(d,0,Fuel.FULL,20,6)).s==second,"compare full");
        check(Fuel.cheapest(Fuel.options(d,0,Fuel.SELF,20,6)).s==st,"compare self");
        second.price[0][0]=1.6;
        check(Fuel.options(d,0,Fuel.AUTO,20,6).get(1).mode==Fuel.SELF,"equal price self preference");
        second.air=26;
        check(Fuel.options(d,0,Fuel.AUTO,20,6).size()==1,"radius after movement");
        java.io.File empty=new java.io.File(System.getProperty("java.io.tmpdir"),"rifornimento-empty-"+System.nanoTime());
        check(!Fuel.hasCache(empty)&&Fuel.cacheDue(empty,System.currentTimeMillis()),"empty cache");
        try{Fuel.loadCached(empty,42,14);throw new AssertionError("cache only should fail without files");}catch(java.io.IOException expected){}
        check(Math.abs(Fuel.comparisonQuantity(100,2,35,25,false)-26.25)<1e-9,"capacity limit");
        check(Math.abs(Fuel.comparisonQuantity(20,2,35,25,true)-26.25)<1e-9,"full tank volume");
        check(Fuel.comparisonQuantity(20,2,35,100,true)==0,"already full");
        check(Fuel.comparisonQuantity(20,2,0,-1,false)==10,"no capacity");
        check(Math.abs(Fuel.dynamicThreshold(20)-.20)<1e-9,"dynamic threshold 20");
        check(Math.abs(Fuel.dynamicThreshold(80)-.80)<1e-9,"dynamic threshold 80");
        Fuel.Station liveStation=new Fuel.Station();long sampleTime=Fuel.communicationTime("04/12/2026 17:55:00");
        check(sampleTime>0,"CSV communication date");
        check(sampleTime==Fuel.communicationTime("2026-12-04T16:55:00Z"),"Rome date and UTC");
        check(Fuel.mergeLivePrice(liveStation,0,Fuel.SELF,1.847,sampleTime,false),"live price applied");
        check(!Fuel.mergeLivePrice(liveStation,0,Fuel.SELF,1.999,sampleTime-1000,false),"reject older live price");
        check(Math.abs(liveStation.price[0][Fuel.SELF]-1.847)<1e-9,"keep newest price");
        System.out.println("OK history, fuel, cache, tank quantities and live price dates");
    }
}
