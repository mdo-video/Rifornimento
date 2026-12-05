package com.mdovideo.rifornimento;
import java.util.*;
final class TripLogic {
    static final double CORRIDOR=3.0;
    // A single stop cannot supply more than the usable capacity above the reserve.
    static boolean singleStopPossible(double need,double capacity,int reservePercent){return !Double.isFinite(need)||!(capacity>0)||need<=capacity-reserve(capacity,reservePercent)+1e-6;}
    static boolean validRouteShape(int points,int legs,int geometry,double km,double minutes){return points>=2&&legs==points-1&&geometry>=2&&Double.isFinite(km)&&km>0&&Double.isFinite(minutes)&&minutes>=0;}
    static final double MINUTE_VALUE=.15;
    static final int BALANCED=0,ECONOMY=1,FAST=2,AVOID_TOLLS=3;
    // Work-unit indicator, not elapsed-time prediction. 10000 = all planned work finished.
    static int progressLevel(int start,int end,int done,int total){
        if(total<=0)return start;
        return start+(int)((long)(end-start)*Math.max(0,Math.min(done,total))/total);
    }
    static int policy(int n){return n>=0&&n<=3?n:BALANCED;}
    static String profile(int n){return n==ECONOMY?"car-eco":n==AVOID_TOLLS?"car-fast-avoid-tolls":"car-fast";}
    static double minuteValue(int n){return n==ECONOMY?0:n==FAST?.35:MINUTE_VALUE;}
    static double stopPenalty(int n){return n==ECONOMY?0:n==FAST?2.5:.75;}
    static double comparable(double pump,double arrival,double reserve,double reference){
        return pump-(Double.isFinite(arrival)&&Double.isFinite(reserve)?(arrival-reserve)*reference:0);
    }
    // Compare future purchases at the same final fuel, with a transparent corridor price.
    // Extra-distance fuel is already included in the road-validated purchases/arrival.
    static final class Savings {
        final double chosen,baseline,delta,percent,finalFuel,reference;
        Savings(double c,double b,double target,double ref){
            chosen=c;baseline=b;delta=b-c;percent=b>0?100*delta/b:Double.NaN;finalFuel=target;reference=ref;
        }
    }
    static Savings savings(double pump,double arrival,double otherPump,double otherArrival,double reference){
        if(!Double.isFinite(pump)||!Double.isFinite(arrival)||!Double.isFinite(otherPump)||!Double.isFinite(otherArrival)||!Double.isFinite(reference)||pump<0||otherPump<0||arrival<0||otherArrival<0||reference<=0)return null;
        double target=Math.max(arrival,otherArrival);
        double chosen=pump+(target-arrival)*reference,baseline=otherPump+(target-otherArrival)*reference;
        if(!Double.isFinite(chosen)||!Double.isFinite(baseline))return null;
        return new Savings(chosen,baseline,target,reference);
    }
    private static boolean comparableResult(Result r){
        return r!=null&&r.candidate!=null&&r.candidate.station!=null&&r.candidate.fresh&&r.verifiedRange&&Double.isFinite(r.arrivalFuel)&&r.arrivalFuel>=0&&Double.isFinite(r.initialFuel)&&Double.isFinite(r.pump)&&r.pump>=0&&Double.isFinite(r.extraMin)&&Double.isFinite(r.extraKm);
    }
    private static boolean sameStop(Result a,Result b){
        Fuel.Station x=a.candidate.station,y=b.candidate.station;
        return a.candidate.leg==b.candidate.leg&&Objects.equals(x.id,y.id)&&x.lat==y.lat&&x.lng==y.lng;
    }
    static Result comparisonBaseline(List<Result> results,Result chosen,double budget){
        if(!comparableResult(chosen))return null;
        Result fastest=chosen;boolean alternative=false;
        for(Result r:results){
            if(!comparableResult(r)||Math.abs(r.initialFuel-chosen.initialFuel)>.0001||(chosen.pump<=budget+.005&&r.pump>budget+.005))continue;
            if(sameStop(r,chosen))continue;
            alternative=true;
            if(r.extraMin<fastest.extraMin-.01||Math.abs(r.extraMin-fastest.extraMin)<=.01&&r.extraKm<fastest.extraKm-.01)fastest=r;
        }
        return alternative?fastest:null;
    }
    static double policyScore(Result r,int policy){return r.score+r.extraMin*minuteValue(policy);}
    static Result recommend(List<Result> results,double minimum,int policy){
        Result baseline=referenceStop(results);if(baseline==null)return null;
        if(policy==FAST)return baseline;
        Result best=baseline;
        for(Result r:results)if(r.candidate.fresh&&policyScore(r,policy)<policyScore(best,policy)-.00001&&
          (r.extraMin<=baseline.extraMin+.1||baseline.score-r.score>=minimum))best=r;
        return best;
    }
    static final int MAX_CANDIDATES=6;
    static final long FRESH_MS=7L*24*60*60*1000;
    static final int DEFAULT_RESERVE=15;
    static int reservePercent(int percent){return percent==20||percent==25||percent==30?percent:15;}
    static double reserve(double capacity){return reserve(capacity,DEFAULT_RESERVE);}
    static double reserve(double capacity,int percent){return capacity*reservePercent(percent)/100.0;}
    static double required(double km,double consumption,double capacity,int level,int manualRange){return required(km,consumption,capacity,level,manualRange,DEFAULT_RESERVE);}
    static double required(double km,double consumption,double capacity,int level,int manualRange,int percent){
        if(!(km>=0)||!(capacity>0)||level<0||level>100||!(consumption>0))return Double.NaN;
        double initial=capacity*level/100.0,burn=TripMulti.burn(consumption,initial,manualRange);
        double q=Math.max(0,km*burn+reserve(capacity,percent)-initial);
        if(manualRange>=0){double efficiency=100/consumption;if(initial>0&&manualRange>0)efficiency=Math.min(efficiency,manualRange/initial);q=Math.max(q,(km-manualRange*.9)/(efficiency*.9));}
        return Math.max(0,Math.ceil(q*10-1e-8)/10);
    }
    static final class Point{
        final double lat,lng;
        Point(double a,double b){lat=a;lng=b;}
    }
    static final class Route{
        final List<Point> points;final double km,minutes;
        final double[] legKm,legMin;
        Route(List<Point> p,double k,double m,double[] l,double[] t){points=p;km=k;minutes=m;legKm=l;legMin=t;}
    }
    static Route joinLegs(List<Route> legs)throws java.io.IOException{
        if(legs.isEmpty())throw new java.io.IOException("BRouter: percorso vuoto.");
        List<Point> geometry=new ArrayList<Point>();double[] km=new double[legs.size()],minutes=new double[km.length];double total=0,time=0;
        for(int i=0;i<legs.size();i++){
            Route leg=legs.get(i);
            if(!validRouteShape(2,leg.legKm.length,leg.points.size(),leg.km,leg.minutes))throw new java.io.IOException("BRouter: tappa non valida.");
            if(!geometry.isEmpty()){
                Point a=geometry.get(geometry.size()-1),b=leg.points.get(0);
                if(Fuel.haversine(a.lat,a.lng,b.lat,b.lng)>.02)throw new java.io.IOException("BRouter: raccordo tra tappe non verificato.");
            }
            geometry.addAll(leg.points);km[i]=leg.km;minutes[i]=leg.minutes;total+=km[i];time+=minutes[i];
        }
        return new Route(geometry,total,time,km,minutes);
    }
    static final class Projection{
        double distance=Double.POSITIVE_INFINITY,progress;
    }
    static final class Corridor{
        final List<Point> points=new ArrayList<Point>();final double[] cumulative;
        final double minLat,maxLat,minLng,maxLng,km;
        Corridor(Route route){
            km=route.km;List<Point> p=route.points;
            int step=Math.max(1,(p.size()+999)/1000);
            for(int i=0;i<p.size();i+=step)points.add(p.get(i));if(points.get(points.size()-1)!=p.get(p.size()-1))points.add(p.get(p.size()-1));
            cumulative=new double[points.size()];
            double a=90,b=-90,c=180,d=-180;
            for(int i=0;i<points.size();i++){Point q=points.get(i);a=Math.min(a,q.lat);b=Math.max(b,q.lat);c=Math.min(c,q.lng);d=Math.max(d,q.lng);if(i>0){Point prev=points.get(i-1);cumulative[i]=cumulative[i-1]+Fuel.haversine(prev.lat,prev.lng,q.lat,q.lng);}}
            minLat=a-.04;maxLat=b+.04;minLng=c-.07;maxLng=d+.07;
        }
        Projection project(double lat,double lng){
            Projection result=new Projection();
            if(lat<minLat||lat>maxLat||lng<minLng||lng>maxLng)return result;
            double xScale=111.195*Math.cos(Math.toRadians(lat)),yScale=111.195;
            for(int i=1;i<points.size();i++){
                Point a=points.get(i-1),b=points.get(i);
                double ax=(a.lng-lng)*xScale,ay=(a.lat-lat)*yScale,bx=(b.lng-lng)*xScale,by=(b.lat-lat)*yScale,dx=bx-ax,dy=by-ay;
                double denom=dx*dx+dy*dy,t=denom<=0?0:Math.max(0,Math.min(1,-(ax*dx+ay*dy)/denom));
                double dist=Math.hypot(ax+t*dx,ay+t*dy);
                if(dist<result.distance){result.distance=dist;result.progress=(cumulative[i-1]+t*(cumulative[i]-cumulative[i-1]))/Math.max(.001,cumulative[cumulative.length-1])*km;}
            }return result;
        }
    }
    static final class Candidate{
        Fuel.Station station;int group,leg;double rank,progress,distance;boolean fresh;
    }
    static final class Result{
        Candidate candidate;double price,quantity,pump,extraKm,extraMin,extraCost,score,beforeKm,afterKm,arrivalFuel=Double.NaN,arrivalRange=Double.NaN,initialFuel=Double.NaN,afterRefuel=Double.NaN;boolean verifiedRange;
    }
    static String groupName(int n){return n==0?"Prima di partire":n==1?"Lungo il percorso":n==2?"All'arrivo":"Durante il ritorno";}
    static boolean fresh(Fuel.Station s,int fuel,int mode,long now){
        long stamp=s.communicated[fuel][Fuel.priceMode(s,fuel,mode)];
        return stamp>0&&stamp<=now+300000&&now-stamp<=FRESH_MS;
    }
    static List<Candidate> shortlist(Fuel.Dataset d,Corridor out,Corridor back,int fuel,int mode,double quantity,double consumption,double reference){
        return shortlist(d,out,back,fuel,mode,quantity,consumption,reference,0,-1,-1,false,System.currentTimeMillis());
    }
    static List<Candidate> shortlist(Fuel.Dataset d,Corridor out,Corridor back,int fuel,int mode,double quantity,double consumption,double reference,double capacity,int level,int manualRange,boolean full,long now){return shortlist(d,out,back,fuel,mode,quantity,consumption,reference,capacity,level,manualRange,full,now,DEFAULT_RESERVE);}
    static List<Candidate> shortlist(Fuel.Dataset d,Corridor out,Corridor back,int fuel,int mode,double quantity,double consumption,double reference,double capacity,int level,int manualRange,boolean full,long now,int percent){
        List<List<Candidate>> groups=new ArrayList<List<Candidate>>();for(int i=0;i<4;i++)groups.add(new ArrayList<Candidate>());
        for(Fuel.Station s:d.stations){
            double p=s.priceFor(fuel,mode);if(!(p>0))continue;
            boolean recent=fresh(s,fuel,mode,now);
            Projection a=out.project(s.lat,s.lng);
            if(a.distance<=CORRIDOR){
                double edge=Math.min(3,Math.max(.3,out.km*.2));
                int group=a.progress<=edge?0:a.progress>=out.km-edge?2:1;
                add(groups.get(group),s,group,0,a,a.progress,quantity,p,consumption,reference,capacity,level,manualRange,full,recent,percent);
            }
            if(back!=null){Projection z=back.project(s.lat,s.lng);
                if(z.distance<=CORRIDOR)add(groups.get(3),s,3,1,z,out.km+z.progress,quantity,p,consumption,reference,capacity,level,manualRange,full,recent,percent);
            }
        }
        Comparator<Candidate> order=new Comparator<Candidate>(){public int compare(Candidate a,Candidate b){if(a.fresh!=b.fresh)return a.fresh?-1:1;return Double.compare(a.rank,b.rank);}};
        List<Candidate> result=new ArrayList<Candidate>(),all=new ArrayList<Candidate>();
        for(List<Candidate> group:groups){Collections.sort(group,order);if(!group.isEmpty())result.add(group.get(0));all.addAll(group);}
        // Include the closest-to-route alternative, not only the cheapest estimates.
        Candidate near=null;
        for(Candidate c:all)if(!result.contains(c)&&(near==null||(c.fresh&&!near.fresh)||(c.fresh==near.fresh&&c.distance<near.distance)))near=c;
        if(near!=null&&result.size()<MAX_CANDIDATES)result.add(near);
        // Fill remaining slots with useful geographically distinct alternatives.
        while(result.size()<MAX_CANDIDATES){
            Candidate best=null;double score=Double.POSITIVE_INFINITY;
            for(Candidate c:all)if(!result.contains(c)){
                double separation=Double.POSITIVE_INFINITY;for(Candidate x:result)if(x.leg==c.leg)separation=Math.min(separation,Math.abs(x.progress-c.progress));
                double rank=c.rank+(c.fresh?0:1000)-Math.min(1.5,separation/50);
                if(rank<score){score=rank;best=c;}
            }
            if(best==null)break;result.add(best);
        }
        Collections.sort(result,order);return result;
    }
    private static void add(List<Candidate> list,Fuel.Station s,int g,int l,Projection projection,double before,double quantity,double price,double consumption,double reference,double capacity,int level,int manualRange,boolean full,boolean fresh,int percent){
        if(manualRange>=0&&before>Math.max(0,manualRange*.9)+3)return;
        if(capacity>0&&level>=0){
            double remaining=capacity*level/100.0-before*TripMulti.burn(consumption,capacity*level/100.0,manualRange);
            if(remaining<reserve(capacity,percent)-.5)return;
            if(!full&&quantity>capacity-remaining+.5)return;
        }
        Candidate c=new Candidate();c.station=s;c.group=g;c.leg=l;c.progress=projection.progress;c.distance=projection.distance;c.fresh=fresh;
        c.rank=quantity*price+2*projection.distance*1.3*(consumption/100*reference+MINUTE_VALUE*2.0);
        list.add(c);
    }
    static Result referenceStop(List<Result> results){
        Result best=null;for(Result r:results)if(r.candidate.fresh&&(best==null||r.extraMin<best.extraMin-.01||(Math.abs(r.extraMin-best.extraMin)<=.01&&r.score<best.score)))best=r;return best;
    }
    static double practicalCost(Result r){return r.score+r.extraMin*MINUTE_VALUE;}
    static Result recommend(List<Result> results,double minimum){
        Result baseline=referenceStop(results);if(baseline==null)return null;
        Result best=baseline;
        for(Result r:results)if(r.candidate.fresh&&practicalCost(r)<practicalCost(best)&&
            (r.extraMin<=baseline.extraMin+.1||baseline.score-r.score>=minimum))best=r;
        return best;
    }
    static Result evaluate(Candidate c,Route out,Route back,Route via,int fuel,int mode,double target,double reference,double consumption,double capacity,int level,boolean full){
        return evaluate(c,out,back,via,fuel,mode,target,reference,consumption,capacity,level,full,-1);
    }
    static boolean canTravel(double km,double consumption,double capacity,int level,int manualRange){return canTravel(km,consumption,capacity,level,manualRange,DEFAULT_RESERVE);}
    static boolean canTravel(double km,double consumption,double capacity,int level,int manualRange,int percent){
        if(!(km>=0))return false;
        if(manualRange>=0&&km>Math.max(0,manualRange*.9))return false;
        if(!(capacity>0)||level<0||level>100||!(consumption>0))return manualRange>=0;
        double reserve=reserve(capacity,percent);
        return capacity*level/100.0-km*TripMulti.burn(consumption,capacity*level/100.0,manualRange)>=reserve;
    }
    static Result evaluate(Candidate c,Route out,Route back,Route via,int fuel,int mode,double target,double reference,double consumption,double capacity,int level,boolean full,int manualRange){
        return evaluate(c,out,back,via,fuel,mode,target,reference,consumption,capacity,level,full,manualRange,false);
    }
    static Result evaluate(Candidate c,Route out,Route back,Route via,int fuel,int mode,double target,double reference,double consumption,double capacity,int level,boolean full,int manualRange,boolean automatic){return evaluate(c,out,back,via,fuel,mode,target,reference,consumption,capacity,level,full,manualRange,automatic,DEFAULT_RESERVE);}
    static Result evaluate(Candidate c,Route out,Route back,Route via,int fuel,int mode,double target,double reference,double consumption,double capacity,int level,boolean full,int manualRange,boolean automatic,int percent){
        if(via.legKm.length!=2||consumption<=0||reference<=0)return null;
        double base=out.km+(back==null?0:back.km),baseMin=out.minutes+(back==null?0:back.minutes);
        double total=via.km+(c.leg==0?(back==null?0:back.km):out.km);
        double totalMin=via.minutes+(c.leg==0?(back==null?0:back.minutes):out.minutes);
        double before=via.legKm[0]+(c.leg==1?out.km:0),after=total-before;
        if(before<0||after<0||total<base-.5)return null;
        boolean known=capacity>0&&level>=0&&level<=100;
        double burn=known?TripMulti.burn(consumption,capacity*level/100.0,manualRange):consumption/100,extra=Math.max(0,total-base);
        double remaining=known?capacity*level/100.0-before*burn:Double.NaN;
        double reserve=known?reserve(capacity,percent):0;
        if(known&&remaining<reserve)return null;
        if(manualRange>=0&&before>Math.max(0,manualRange*.9))return null;
        if((full||automatic)&&!known)return null;
        double quantity=automatic?required(total,consumption,capacity,level,manualRange,percent):full?capacity-remaining:target;
        if(known&&quantity>capacity-remaining+.001)return null;
        if(quantity<=.001||!Double.isFinite(quantity)||capacity>0&&quantity>capacity+.001)return null;
        if(known&&remaining+quantity-after*burn<reserve)return null;
        if(manualRange>=0){double kmPerUnit=100/consumption;if(known&&level>0&&manualRange>0)kmPerUnit=Math.min(kmPerUnit,manualRange/(capacity*level/100.0));if(total>Math.max(0,manualRange*.9)+quantity*kmPerUnit*.9)return null;}
        double price=c.station.priceFor(fuel,mode);if(!(price>0))return null;
        Result r=new Result();r.candidate=c;r.price=price;r.quantity=quantity;r.pump=quantity*price;r.extraKm=extra;r.extraMin=Math.max(0,totalMin-baseMin);r.extraCost=extra*burn*reference;r.beforeKm=before;r.afterKm=after;r.verifiedRange=known;
        // Compare equal final fuel: additional fuel bought is credited at reference price.
        r.score=r.pump+r.extraCost+(target-quantity)*reference;
        if(known){r.initialFuel=capacity*level/100.0;r.afterRefuel=remaining+quantity;r.arrivalFuel=Math.max(0,remaining+quantity-after*burn);r.arrivalRange=r.arrivalFuel/burn;if(manualRange>=0){double efficiency=100/consumption;if(r.initialFuel>0&&manualRange>0)efficiency=Math.min(efficiency,manualRange/r.initialFuel);r.arrivalRange=Math.min(r.arrivalRange,Math.max(0,manualRange+quantity*efficiency-total));}}
        return r;
    }
}
