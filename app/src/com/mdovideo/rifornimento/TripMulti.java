package com.mdovideo.rifornimento;
import java.util.*;
/** Bounded fallback: select corridor stops, then validate actual road legs before displaying. */
final class TripMulti {
    static final int MAX_STOPS=12; // bounded search work, not a distance limit
    static final class Stop {
        Fuel.Station station;int leg;double progress,offset,price;
        boolean fresh;
    }
    static final class Purchase {
        Stop stop;double km,before,quantity,after,cost;
    }
    static final class Plan {
        final List<Purchase> purchases=new ArrayList<Purchase>();
        double tollKm=Double.NaN;
        double km,minutes,pump,extraKm,extraMinutes,initial,arrival,range,burn,reserve;
        boolean fresh=true;
    }
    static double burn(double consumption,double initial,int manual){
        return Math.max(consumption/100,manual>0?initial/manual:0);
    }
    static double reserve(double cap,double initial,int manual){return reserve(cap,initial,manual,TripLogic.DEFAULT_RESERVE);}
    static double reserve(double cap,double initial,int manual,int percent){return Math.max(TripLogic.reserve(cap,percent),manual>=0?initial*.10:0);}
    static double needed(double km,double consumption,double cap,int level,int manual){return needed(km,consumption,cap,level,manual,TripLogic.DEFAULT_RESERVE);}
    static double needed(double km,double consumption,double cap,int level,int manual,int percent){
        if(cap<=0||level<0||level>100||consumption<=0)return Double.NaN;
        double initial=cap*level/100.0;
        return Math.max(0,km*burn(consumption,initial,manual)+reserve(cap,initial,manual,percent)-initial);
    }
    static List<Stop> choose(Fuel.Dataset d,TripLogic.Corridor out,TripLogic.Corridor back,int fuel,int mode,double cap,int level,double consumption,int manual,double fraction,long now){return choose(d,out,back,fuel,mode,cap,level,consumption,manual,fraction,now,TripLogic.DEFAULT_RESERVE);}
    static List<Stop> choose(Fuel.Dataset d,TripLogic.Corridor out,TripLogic.Corridor back,int fuel,int mode,double cap,int level,double consumption,int manual,double fraction,long now,int percent){
        return chooseFrom(candidates(d,out,back,fuel,mode,now),out.km+(back==null?0:back.km),cap,level,consumption,manual,fraction,percent,-1,TripLogic.CORRIDOR);
    }
    static List<Stop> candidates(Fuel.Dataset d,TripLogic.Corridor out,TripLogic.Corridor back,int fuel,int mode,long now){
        List<Stop> all=new ArrayList<Stop>();
        for(Fuel.Station s:d.stations){
            double price=s.priceFor(fuel,mode);if(!(price>0)||!Double.isFinite(price))continue;
            for(int leg=0;leg<(back==null?1:2);leg++){
                TripLogic.Projection p=(leg==0?out:back).project(s.lat,s.lng);
                if(p.distance>TripLogic.CORRIDOR||!TripLogic.directionCompatible(s,leg==0?out:back))continue;
                Stop stop=new Stop();stop.station=s;stop.leg=leg;stop.progress=p.progress+(leg==0?0:out.km);stop.offset=p.distance;stop.price=price;stop.fresh=TripLogic.fresh(s,fuel,mode,now);all.add(stop);
            }
        }
        return all;
    }
    static List<Stop> chooseFrom(List<Stop> all,double base,double cap,int level,double consumption,int manual,double fraction,int percent,int policy,double maxOffset){
        List<Stop> selected=new ArrayList<Stop>();
        double initial=cap*level/100.0,burn=burn(consumption,initial,manual),reserve=reserve(cap,initial,manual,percent);
        if(!(cap>0)||level<0||level>100||!(burn>0)||manual==0||initial<reserve)return selected;
        double reach=(initial-reserve)/burn,fullReach=(cap-reserve)/burn,cursor=0;
        while(base-cursor>reach-.001){
            if(selected.size()>=MAX_STOPS)return new ArrayList<Stop>();
            double target=cursor+reach*fraction;
            Stop best=null;double score=Double.POSITIVE_INFINITY;
            for(Stop s:all){
                if(Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException();
                if(s.offset>maxOffset)continue;
                double delta=s.progress-cursor,detour=2*s.offset*1.6;
                if(delta<Math.min(3,reach*.05)||delta+detour>reach*.95||s.progress>=base-.1)continue;
                // Earlier stops can be useful on long routes with sparse station coverage.
                if(delta<reach*.25&&reach>30)continue;
                double qty=Math.min(cap-reserve,Math.max(3,fullReach*burn*.65));
                double rank=policy<0?Math.abs(s.progress-target)*.025+s.offset*.65+s.price*5:
                  Math.abs(s.progress-target)*(policy==TripLogic.ECONOMY?.012:.018)+s.offset*(policy==TripLogic.FAST?8:policy==TripLogic.ECONOMY?2.0:5.0)+s.price*qty*(policy==TripLogic.FAST?.25:1);
                rank+=s.fresh?0:1000;
                if(rank<score){score=rank;best=s;}
            }
            if(best==null)return new ArrayList<Stop>();
            selected.add(best);cursor=best.progress;reach=fullReach-2*best.offset*1.6;
        }
        return selected;
    }
    static String signature(List<Stop> stops){
        StringBuilder s=new StringBuilder();for(Stop stop:stops)s.append(stop.leg).append(':').append(stop.station.id).append(':').append(stop.station.lat).append(':').append(stop.station.lng).append(';');return s.toString();
    }
    private static boolean comparablePlan(Plan p){
        return p!=null&&p.fresh&&!p.purchases.isEmpty()&&Double.isFinite(p.pump)&&p.pump>=0&&Double.isFinite(p.initial)&&Double.isFinite(p.reserve)&&Double.isFinite(p.arrival)&&p.arrival+.000001>=p.reserve&&Double.isFinite(p.extraMinutes)&&Double.isFinite(p.extraKm);
    }
    private static String purchaseSignature(Plan p){
        List<Stop> stops=new ArrayList<Stop>();for(Purchase purchase:p.purchases)stops.add(purchase.stop);return signature(stops);
    }
    static Plan comparisonBaseline(List<Plan> plans,Plan chosen,double budget){
        if(!comparablePlan(chosen))return null;
        Plan fastest=chosen;boolean alternative=false;String chosenSignature=purchaseSignature(chosen);
        for(Plan p:plans){
            if(!comparablePlan(p)||Math.abs(p.initial-chosen.initial)>.0001||Math.abs(p.reserve-chosen.reserve)>.0001||Math.abs(p.burn-chosen.burn)>.0000001||(chosen.pump<=budget+.005&&p.pump>budget+.005))continue;
            if(chosenSignature.equals(purchaseSignature(p)))continue;
            alternative=true;
            if(p.extraMinutes<fastest.extraMinutes-.01||Math.abs(p.extraMinutes-fastest.extraMinutes)<=.01&&p.extraKm<fastest.extraKm-.01)fastest=p;
        }
        return alternative?fastest:null;
    }
    static double score(Plan p,double reference,int policy){
        return TripLogic.comparable(p.pump,p.arrival,p.reserve,reference)+p.extraMinutes*TripLogic.minuteValue(policy)+p.purchases.size()*TripLogic.stopPenalty(policy);
    }
    static Plan select(List<Plan> plans,double reference,int policy,double minimum,double budget){
        Plan best=null,baseline=null;
        boolean fresh=false,within=false;
        for(Plan p:plans)if(p.fresh)fresh=true;
        for(Plan p:plans)if((!fresh||p.fresh)&&p.pump<=budget+.005)within=true;
        for(Plan p:plans){
            if(fresh&&!p.fresh||within&&p.pump>budget+.005)continue;
            if(baseline==null||p.extraMinutes<baseline.extraMinutes-.01||Math.abs(p.extraMinutes-baseline.extraMinutes)<=.01&&p.extraKm<baseline.extraKm-.01)baseline=p;
        }
        if(baseline==null||policy==TripLogic.FAST)return baseline;
        best=baseline;double baseCost=TripLogic.comparable(baseline.pump,baseline.arrival,baseline.reserve,reference);
        for(Plan p:plans){
            if(fresh&&!p.fresh||within&&p.pump>budget+.005)continue;
            double saving=baseCost-TripLogic.comparable(p.pump,p.arrival,p.reserve,reference);
            if((p.extraMinutes<=baseline.extraMinutes+.1&&p.extraKm<=baseline.extraKm+.1||saving>=minimum)&&score(p,reference,policy)<score(best,reference,policy)-.00001)best=p;
        }
        return best;
    }
    static Plan evaluate(List<Stop> stops,double[] positions,double total,double minutes,double base,double baseMinutes,double cap,int level,double consumption,int manual,boolean full){return evaluate(stops,positions,total,minutes,base,baseMinutes,cap,level,consumption,manual,full,TripLogic.DEFAULT_RESERVE);}
    static Plan evaluate(List<Stop> stops,double[] positions,double total,double minutes,double base,double baseMinutes,double cap,int level,double consumption,int manual,boolean full,int percent){
        if(stops.isEmpty()||stops.size()>MAX_STOPS||positions.length!=stops.size()||!(cap>0)||!Double.isFinite(cap)||level<0||level>100||!(consumption>0)||!Double.isFinite(consumption)||manual==0||!Double.isFinite(total)||!Double.isFinite(minutes)||!Double.isFinite(base)||!Double.isFinite(baseMinutes)||minutes<0||total<base-.5)return null;
        Plan plan=new Plan();plan.km=total;plan.minutes=minutes;plan.extraKm=Math.max(0,total-base);plan.extraMinutes=Math.max(0,minutes-baseMinutes);
        plan.initial=cap*level/100.0;plan.burn=burn(consumption,plan.initial,manual);plan.reserve=reserve(cap,plan.initial,manual,percent);
        double fuel=plan.initial,cursor=0;
        for(int i=0;i<stops.size();i++){
            if(!(stops.get(i).price>0)||!Double.isFinite(stops.get(i).price))return null;
            double at=positions[i],next=i+1<positions.length?positions[i+1]:total;
            if(!Double.isFinite(at)||at<cursor||next<at||next>total+.001)return null;
            fuel-=(at-cursor)*plan.burn;
            if(fuel+1e-6<plan.reserve)return null;
            double required=(next-at)*plan.burn+plan.reserve;
            if(required>cap+1e-6)return null;
            double qty=full?cap-fuel:Math.min(cap-fuel,Math.max(0,Math.ceil((required-fuel)*10-1e-8)/10));
            if(qty>.001){
                Purchase p=new Purchase();p.stop=stops.get(i);p.km=at;p.before=fuel;p.quantity=qty;p.after=fuel+qty;p.cost=qty*p.stop.price;
                plan.pump+=p.cost;plan.purchases.add(p);plan.fresh&=p.stop.fresh;
            }
            fuel+=qty;cursor=at;
        }
        plan.arrival=fuel-(total-cursor)*plan.burn;
        if(plan.arrival+1e-6<plan.reserve||plan.purchases.isEmpty())return null;
        plan.range=plan.arrival/plan.burn;return plan;
    }
}
