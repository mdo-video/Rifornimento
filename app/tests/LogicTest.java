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
        Fuel.Option near=new Fuel.Option(),balanced=new Fuel.Option(),cheap=new Fuel.Option();
        near.km=.6;near.total=20.14;balanced.km=.9;balanced.total=19.88;cheap.km=1.5;cheap.total=19.86;
        List<Fuel.Option> example=Arrays.asList(near,balanced,cheap);
        check(Fuel.cheapest(example)==cheap,"absolute minimum");
        check(Fuel.recommended(example,.20,.20)==balanced,"default distance compromise");
        check(Fuel.recommended(example,.20,0)==cheap,"no distance weight");
        check(Fuel.recommended(example,.30,0)==near,"minimum still applies");
        check(Math.abs(Fuel.detourPenalty(cheap,near,.20)-.36)<1e-9,"virtual round trip penalty");
        check(Math.abs(Fuel.recommendationScore(balanced,near,.20)-.14)<1e-9,"score");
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
        check(Fuel.priceOnlyRequired(Fuel.comparisonQuantity(20,2,35,100,true),6),"full tank switches to price browsing");
        check(Fuel.priceOnlyRequired(10,0),"unknown consumption switches to prices");
        check(!Fuel.priceOnlyRequired(10,6),"normal personalised comparison remains unchanged");
        second.air=3;
        List<Fuel.Option> prices=Fuel.priceOptions(d,0,Fuel.AUTO);
        check(prices.size()==2&&prices.get(0).s==second&&prices.get(0).price==1.6,"unit price ranking independent of tank and trip");
        check(Double.isNaN(prices.get(0).total),"don't manufacture total cost for other cars");
        Fuel.Station distant=new Fuel.Station();distant.air=22.3;distant.price[0][Fuel.SELF]=1.50;d.stations.add(distant);
        List<Fuel.Option> extended=Fuel.priceOptions(d,0,Fuel.AUTO);
        check(extended.get(0).s==distant,"unrestricted prices may suggest a station 29 km away");
        check(Fuel.priceOptionsWithin(extended,5).size()==2,"default radius uses displayed estimated driving kilometres");
        check(Fuel.priceSuggestion(extended,Fuel.PRICE_RADIUS_DEFAULT_KM).s==second,"reject distant cheapest for nearby suggestion");
        check(Fuel.priceSuggestion(extended,0).s==distant,"explicitly browse entire area");
        check(Fuel.priceSuggestion(extended,1).s==st,"if no nearby price, fallback to nearest, not distant cheapest");
        check(Fuel.priceOptionsWithin(extended,1).isEmpty(),"empty radius accurately reported");
        d.stations.remove(distant);
        check(Fuel.priceOptions(d,0,Fuel.FULL).get(0).mode==Fuel.FULL,"browse served");
        second.price[1][Fuel.SELF]=1.5;
        check(Fuel.priceOptions(d,1,Fuel.AUTO).size()==1&&Fuel.priceOptions(d,1,Fuel.AUTO).get(0).s==second,"browse another fuel");
        second.air=26;
        check(Fuel.priceOptions(d,0,Fuel.AUTO).size()==1,"browse radius");
        check(Fuel.comparisonQuantity(20,2,0,-1,false)==10,"no capacity");
        check(Math.abs(Fuel.dynamicThreshold(20)-.20)<1e-9,"dynamic threshold 20");
        check(Math.abs(Fuel.dynamicThreshold(80)-.80)<1e-9,"dynamic threshold 80");
        Fuel.Station liveStation=new Fuel.Station();long sampleTime=Fuel.communicationTime("04/12/2026 17:55:00");
        check(sampleTime>0,"CSV communication date");
        check(sampleTime==Fuel.communicationTime("2026-12-04T16:55:00Z"),"Rome date and UTC");
        check(Fuel.mergeLivePrice(liveStation,0,Fuel.SELF,1.847,sampleTime,false),"live price applied");
        check(!Fuel.mergeLivePrice(liveStation,0,Fuel.SELF,1.999,sampleTime-1000,false),"reject older live price");
        check(Math.abs(liveStation.price[0][Fuel.SELF]-1.847)<1e-9,"keep newest price");
        History.Entry receipt=new History.Entry(now,24,3,12,123456,true,"Q8; via: città");
        History.Entry restored=History.decode(History.encode(Arrays.asList(receipt))).get(0);
        check(restored.full&&restored.odometer==123456&&restored.station.equals(receipt.station)&&restored.unitPrice()==2,"detailed receipt round trip");
        check(Double.isNaN(copy.get(0).quantity)&&copy.get(0).odometer==-1,"legacy unknown fields");
        check(!History.validEntry(new History.Entry(now,24,3,Double.POSITIVE_INFINITY,0,false,"")),"invalid detailed quantity");
        Fuel.Dataset gasData=new Fuel.Dataset();Fuel.Station gasStation=new Fuel.Station();gasStation.air=2;gasStation.price[3][0]=2;gasData.stations.add(gasStation);
        List<Fuel.Option> gasOptions=Fuel.bifuelOptions(gasData,3,Fuel.AUTO,5,5,0,100,7.5,1.8);
        check(gasOptions.size()==1&&Math.abs(gasOptions.get(0).total-(10+2.6*.075*1.8+2.6*.05*2))<1e-8,"empty gas outbound petrol, return gas");
        check(Fuel.bifuelOptions(gasData,3,Fuel.AUTO,5,5,0,0,7.5,1.8).isEmpty(),"no reachable station");
        java.util.List<History.Entry> receipts=java.util.Arrays.asList(
            new History.Entry(1000,60,0,35,10000,true,""),
            new History.Entry(2000,20,0,10,10200,false,"=SUM(1)"),
            new History.Entry(3000,40,0,20,10500,true,""),
            new History.Entry(4000,45,0,25,10900,true,""));
        History.Consumption measured=History.measured(receipts,0);
        check(measured.intervals==2&&measured.km==900&&Math.abs(measured.average()-55.0/9)<1e-9,"weighted full to full");
        check(Math.abs(measured.costPerKm()-105.0/900)<1e-9,"fuel cost excludes starting full");
        java.util.List<History.Entry> gap=new java.util.ArrayList<History.Entry>(receipts.subList(0,3));
        gap.set(1,new History.Entry(2000,20,0,Double.NaN,10200,false,""));
        check(History.measured(gap,0).intervals==0,"missing quantity breaks chain");
        gap.set(1,new History.Entry(2000,20,2,10,10200,false,""));
        check(History.measured(gap,0).intervals==0,"different fuel breaks chain");
        check(History.measured(receipts,1).intervals==0,"different fuel excluded");
        String csv=History.csv(receipts,"Panda");
        check(csv.contains("\"'=SUM(1)\"")&&csv.contains("20,00;10,000;L;2,000"),"CSV locale and formula protection");
        java.util.List<History.Entry> dual=java.util.Arrays.asList(
            new History.Entry(1000,30,2,35,10000,true,""),
            new History.Entry(2000,15,0,8,10100,true,""),
            new History.Entry(3000,10,2,10,10200,false,""),
            new History.Entry(4000,20,2,20,10500,true,"",400));
        History.Consumption gas=History.measuredDual(dual,2);
        check(gas.intervals==1&&gas.km==400&&gas.average()==7.5&&gas.cost==30,"dual fuel explicit distance and partial");
        check(History.measuredDual(dual,0).intervals==0,"no implicit petrol distance");
        check(History.decode(History.encode(dual)).get(3).fuelKm==400,"dual record roundtrip");
        java.util.List<History.Entry> badDual=new java.util.ArrayList<>(dual);
        badDual.set(3,new History.Entry(4000,20,2,20,10500,true,"",600));
        check(History.measuredDual(badDual,2).intervals==0,"distance exceeds total");
        badDual.set(3,new History.Entry(4000,20,2,20,10500,true,""));
        check(History.measuredDual(badDual,2).intervals==0,"no guessed split");
        check(!History.validEntry(new History.Entry(4000,20,2,20,10500,false,"",400)),"explicit distance requires full");
        check(History.csv(dual,"Test").contains(";400\r\n"),"export attributed km");
        System.out.println("OK history, fuel, cache, tank quantities and live price dates");
    }
}
