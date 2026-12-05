package com.mdovideo.rifornimento;
import java.util.*;
public class TripTest{
    static void check(boolean b,String m){if(!b)throw new AssertionError(m);}
    static TripLogic.Route route(double km,double... legs){return new TripLogic.Route(Arrays.asList(new TripLogic.Point(42,14),new TripLogic.Point(42.1,14)),km,km,legs,legs);}
    public static void main(String[] args){
        TripLogic.Candidate c=new TripLogic.Candidate();c.station=new Fuel.Station();c.station.price[0][0]=1.8;c.leg=0;
        TripLogic.Result r=TripLogic.evaluate(c,route(10,10),null,route(11,5,6),0,0,10,2,5,40,50,false);
        check(r!=null&&Math.abs(r.score-18.1)<1e-8,"only extra distance");
        check(TripLogic.evaluate(c,route(100,100),null,route(101,90,11),0,0,10,2,5,40,5,false)==null,"insufficient range");
        r=TripLogic.evaluate(c,route(10,10),null,route(11,5,6),0,0,20,2,5,40,50,true);
        check(r!=null&&Math.abs(r.quantity-20.25)<1e-8&&Math.abs(r.score-(36.45+.1-.5))<1e-8,"full normalized");
        c.leg=1;r=TripLogic.evaluate(c,route(10,10),route(10,10),route(12,4,8),0,0,10,2,5,40,50,false);
        check(r!=null&&r.beforeKm==14&&r.extraKm==2,"return leg");
        TripLogic.Corridor cor=new TripLogic.Corridor(route(11,11));
        check(cor.project(42.05,14).distance<.01,"on route");
        check(cor.project(42.05,14.2).distance>3,"outside corridor");
        check(Math.abs(Fuel.maxPumpBudget(37.1,80,1.879)-13.94218)<1e-7,"tank budget");
        check(Fuel.rangeKm(37.1,55,4.2)==485,"range estimate");
        check(Fuel.maxPumpBudget(37.1,-1,1.879)<0,"unknown level");
        check(TripLogic.canTravel(45,4.2,37.1,55,100),"no refill needed");
        check(!TripLogic.canTravel(100,4.2,37.1,55,50),"manual range overrides optimistic estimate");
        c.leg=0;check(TripLogic.evaluate(c,route(10,10),null,route(11,5,6),0,0,10,2,5,40,50,false,4)==null,"manual range limits station");
        TripLogic.Result near=new TripLogic.Result(),far=new TripLogic.Result();
        near.candidate=new TripLogic.Candidate();near.candidate.fresh=true;near.score=20;near.extraMin=1;
        far.candidate=new TripLogic.Candidate();far.candidate.fresh=true;far.score=18.75;far.extraMin=17;
        check(TripLogic.recommend(Arrays.asList(near,far),.2)==near,"reject time-wasting detour");
        far.extraMin=2;check(TripLogic.recommend(Arrays.asList(near,far),.2)==far,"worthwhile detour");
        far.candidate.fresh=false;check(TripLogic.recommend(Arrays.asList(near,far),.2)==near,"stale price excluded");
        near.candidate.fresh=false;check(TripLogic.recommend(Arrays.asList(near,far),.2)==null,"no fresh recommendation");
        long now=System.currentTimeMillis();c.station.communicated[0][0]=now-57L*86400000;
        check(!TripLogic.fresh(c.station,0,0,now),"57 day old price");
        c.station.communicated[0][0]=now-86400000;check(TripLogic.fresh(c.station,0,0,now),"recent price");
        check(TripLogic.required(45,4.2,37.1,70,-1)==0,"no stop needed");
        check(TripLogic.required(574.7,4.2,37.1,70,-1)>0,"reserve needs top-up");
        c.leg=0;r=TripLogic.evaluate(c,route(200,200),null,route(200,20,180),0,0,5,2,5,40,25,false,-1,true);
        check(r!=null&&Math.abs(r.quantity-6)<1e-8&&Math.abs(r.arrivalFuel-6)<1e-8,"automatic topup reserve");
        check(TripLogic.validRouteShape(2,1,20,45.8,43),"direct OSRM route: two points one leg");
        check(TripLogic.validRouteShape(3,2,20,46.2,45),"waypoint route: three points two legs");
        check(!TripLogic.validRouteShape(2,2,20,45.8,43),"reject inconsistent leg count");
        double need=TripMulti.needed(1149.5,4.2,37.1,70,-1);
        check(need>27&&need<29,"round trip minimum fuel");
        TripMulti.Stop s1=new TripMulti.Stop();s1.price=1.879;s1.fresh=true;
        TripMulti.Stop s2=new TripMulti.Stop();s2.price=1.879;s2.fresh=true;
        TripMulti.Plan mp=TripMulti.evaluate(Arrays.asList(s1,s2),new double[]{400,850},1149.5,710,1149.5,710,37.1,70,4.2,-1,false);
        check(mp!=null&&mp.purchases.size()==2&&mp.pump>45&&mp.arrival>=TripLogic.reserve(37.1),"two stop round trip");
        check(TripMulti.evaluate(Arrays.asList(s1),new double[]{700},1149.5,710,1149.5,710,37.1,70,4.2,-1,false)==null,"unreachable first stop");
        check(TripMulti.evaluate(Arrays.asList(s1),new double[]{450},1450,900,1450,900,37.1,70,4.2,-1,false)==null,"unreachable second leg");
        check(TripMulti.needed(1600,4.2,37.1,70,-1)>40,"long round trip fuel demand");
        TripMulti.Plan longPlan=TripMulti.evaluate(Arrays.asList(s1,s2),new double[]{400,1050},1600,960,1600,960,37.1,70,4.2,-1,false);
        check(longPlan!=null&&longPlan.arrival>=TripLogic.reserve(37.1),"1600 km round trip");
        List<TripMulti.Stop> many=Arrays.asList(s1,s2,s1,s2,s1);
        TripMulti.Plan extended=TripMulti.evaluate(many,new double[]{400,850,1300,1750,2200},2700,1600,2700,1600,37.1,70,4.2,-1,false);
        check(extended!=null&&extended.purchases.size()==5&&extended.arrival>=TripLogic.reserve(37.1),"2700 km five-stop plan");
        check(TripMulti.MAX_STOPS>3,"extended stop allowance");
        check(Math.abs(TripLogic.reserve(37.1,15)-5.565)<1e-8,"minimum reserve");
        check(Math.abs(TripLogic.reserve(37.1,30)-11.13)<1e-8,"maximum reserve");
        check(TripLogic.reservePercent(5)==15,"reject low reserve");
        check(!TripLogic.canTravel(450,4.2,37.1,70,-1,30),"30 percent no-stop rejected");
        TripMulti.Plan safe=TripMulti.evaluate(Arrays.asList(s1,s2),new double[]{300,800},1149.5,710,1149.5,710,37.1,70,4.2,-1,false,30);
        check(safe!=null&&safe.arrival>=11.13-1e-6,"30 percent arrival");
        for(TripMulti.Purchase purchase:safe.purchases)check(purchase.before>=11.13-1e-6,"30 percent before each stop");
        check(TripMulti.evaluate(Arrays.asList(s1),new double[]{490.8},600,360,600,360,37.1,70,4.2,-1,false,15)==null,"reject screenshot first stop below reserve");
        if(TripLogic.singleStopPossible(70,30,25)||!TripLogic.singleStopPossible(20,30,25)||!TripLogic.singleStopPossible(Double.NaN,30,25))throw new AssertionError("single stop capacity");
        try{
            TripLogic.Point x1=new TripLogic.Point(42,14),x2=new TripLogic.Point(42.1,14),x3=new TripLogic.Point(42.2,14);
            TripLogic.Route a1=new TripLogic.Route(java.util.Arrays.asList(x1,x2),12,10,new double[]{12},new double[]{10});
            TripLogic.Route a2=new TripLogic.Route(java.util.Arrays.asList(x2,x3),13,11,new double[]{13},new double[]{11});
            TripLogic.Route joined=TripLogic.joinLegs(java.util.Arrays.asList(a1,a2));
            if(joined.km!=25||joined.minutes!=21||joined.legKm.length!=2||joined.legKm[1]!=13)throw new AssertionError("offline legs");
            try{TripLogic.joinLegs(java.util.Arrays.asList(a1,a1));throw new AssertionError("disconnected legs");}catch(java.io.IOException expected){}
        }catch(java.io.IOException e){throw new AssertionError(e);}
        TripMulti.Plan close=new TripMulti.Plan(),detour=new TripMulti.Plan();
        close.pump=65;close.arrival=10;close.reserve=10;close.extraMinutes=2;close.extraKm=1;
        detour.pump=63.67;detour.arrival=10;detour.reserve=10;detour.extraMinutes=40;detour.extraKm=42.1;
        check(TripMulti.select(Arrays.asList(detour,close),1.9,TripLogic.BALANCED,.25,Double.POSITIVE_INFINITY)==close,"balanced rejects costly time detour");
        check(TripMulti.select(Arrays.asList(close,detour),1.9,TripLogic.ECONOMY,.25,Double.POSITIVE_INFINITY)==detour,"economy favors cash saving");
        check(TripMulti.select(Arrays.asList(close,detour),1.9,TripLogic.FAST,.25,Double.POSITIVE_INFINITY)==close,"fast favors shortest time");
        check(TripMulti.select(Arrays.asList(close,detour),1.9,TripLogic.BALANCED,.25,64)==detour,"honor feasible budget");
        detour.fresh=false;check(TripMulti.select(Arrays.asList(detour,close),1.9,TripLogic.ECONOMY,.25,Double.POSITIVE_INFINITY)==close,"recent prices first");
        check(Math.abs(TripLogic.comparable(70,15,10,2)-60)<1e-8,"equal residual fuel");
        check(TripLogic.profile(TripLogic.AVOID_TOLLS).equals("car-fast-avoid-tolls"),"explicit toll profile");
        Fuel.Dataset corridorData=new Fuel.Dataset();
        for(int i=1;i<=9;i++){
            Fuel.Station s=new Fuel.Station();s.id=""+i;s.lat=42+i*.01;s.lng=14;s.price[0][0]=1.8;s.communicated[0][0]=now;corridorData.stations.add(s);
        }
        List<TripMulti.Stop> projected=TripMulti.candidates(corridorData,cor,null,0,0,now);
        check(projected.size()==9,"reuse projected corridor");
        check(TripLogic.progressLevel(6000,9700,0,5)==6000,"start progress");
        check(TripLogic.progressLevel(6000,9700,2,5)==7480,"two plans processed");
        check(TripLogic.progressLevel(6000,9700,5,5)==9700,"five plans processed");
        check(TripLogic.progressLevel(7480,8220,1,4)>7480&&TripLogic.progressLevel(7480,8220,1,4)<8220,"sub-leg progress");
        check(TripLogic.progressLevel(6000,9700,9,5)==9700,"clamp work units");
        System.out.println("Trip logic tests OK");
    }
}
