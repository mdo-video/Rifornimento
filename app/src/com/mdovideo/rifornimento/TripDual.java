package com.mdovideo.rifornimento;
import java.util.*;

/** Two independent tanks; a bounded heuristic, with exact road-distance replay before display. */
final class TripDual {
    static final class Tank {
        final int fuel,level,manual;final double cap,initial,burn,reserve;
        Tank(int f,double c,int l,double consumption,int manual,int percent){
            fuel=f;cap=c;level=l;this.manual=manual;initial=c*l/100.0;
            burn=TripMulti.burn(consumption,initial,manual);reserve=TripMulti.reserve(c,initial,manual,percent);
        }
        boolean valid(){return level>=0&&level<=100&&manual!=0&&Double.isFinite(cap)&&cap>0&&Double.isFinite(burn)&&burn>0&&Double.isFinite(reserve)&&reserve>=0&&reserve<cap;}
    }
    static final class Stop {
        final TripMulti.Stop stop;final int tank;
        Stop(TripMulti.Stop s,int t){stop=s;tank=t;}
    }
    static final class Purchase {
        final Stop stop;final double km,before,quantity,after,cost;
        Purchase(Stop s,double k,double b,double q,double a){stop=s;km=k;before=b;quantity=q;after=a;cost=q*s.stop.price;}
    }
    static final class Change {final double km;final int tank;Change(double km,int tank){this.km=km;this.tank=tank;}}
    static final class Plan {
        final List<Change> changes=new ArrayList<Change>();
        final List<Purchase> purchases=new ArrayList<Purchase>();
        double[] arrival,used=new double[2];double tollKm=Double.NaN;double km,minutes,pump;int first;boolean fresh=true;
    }
    static double range(Tank[] t,double[] state){
        return Math.max(0,state[0]-t[0].reserve)/t[0].burn+Math.max(0,state[1]-t[1].reserve)/t[1].burn;
    }
    // One fuel at a time; the other is used only down to its own reserve.
    static boolean drive(Tank[] t,double[] state,double km,int first){return drive(t,state,km,first,null,0);}
    private static boolean drive(Tank[] t,double[] state,double km,int first,Plan plan,double cursor){
        if(!Double.isFinite(km)||km<0||km>range(t,state)+1e-7)return false;
        for(int i=0;i<2;i++){
            int f=i==0?first:1-first;
            double distance=Math.min(km,Math.max(0,state[f]-t[f].reserve)/t[f].burn);
            if(distance>1e-8&&plan!=null&&(plan.changes.isEmpty()||plan.changes.get(plan.changes.size()-1).tank!=f))plan.changes.add(new Change(cursor,f));
            state[f]-=distance*t[f].burn;km-=distance;cursor+=distance;
        }
        return km<1e-6;
    }
    static List<Stop> choose(List<Stop> all,Tank[] t,double base,int first,double fraction,int policy,double offset){
        List<Stop> selected=new ArrayList<Stop>();double[] state={t[0].initial,t[1].initial};double cursor=0;
        if(!t[0].valid()||!t[1].valid())return selected;
        while(base-cursor>range(t,state)+1e-6){
            if(selected.size()>=TripMulti.MAX_STOPS)return Collections.emptyList();
            double reach=range(t,state),bestScore=Double.POSITIVE_INFINITY;Stop best=null;double[] bestState=null;
            for(Stop s:all){
                if(Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException();
                double delta=s.stop.progress-cursor,detour=s.stop.offset*1.6;
                if(s.stop.offset>offset||delta<.01||s.stop.progress>=base-.01||delta+detour>reach*.98)continue;
                double[] next=state.clone();
                if(!drive(t,next,delta+detour,first))continue;
                double space=t[s.tank].cap-next[s.tank];
                if(space<Math.min(.5,t[s.tank].cap*.1))continue;
                next[s.tank]=t[s.tank].cap;
                if(!drive(t,next,detour,first))continue;
                double added=space/t[s.tank].burn-2*detour;
                if(added<1)continue;
                double costPerKm=s.stop.price*t[s.tank].burn;
                double rank=Math.abs(delta-reach*fraction)*.025+s.stop.offset*(policy==TripLogic.FAST?8:3)+costPerKm*100*(policy==TripLogic.ECONOMY?2:1)+(s.stop.fresh?0:1000);
                if(rank<bestScore){bestScore=rank;best=s;bestState=next;}
            }
            if(best==null)return Collections.emptyList();
            selected.add(best);state=bestState;cursor=best.stop.progress;
        }
        return selected;
    }
    static String signature(List<Stop> stops){StringBuilder b=new StringBuilder();for(Stop s:stops)b.append(s.tank).append(':').append(s.stop.leg).append(':').append(s.stop.station.id).append(';');return b.toString();}
    private static Plan replay(List<Stop> stops,double[] positions,double total,double minutes,Tank[] t,int first,double[] target){
        if(!t[0].valid()||!t[1].valid()||!Double.isFinite(total)||total<=0||!Double.isFinite(minutes)||minutes<0||stops.size()!=positions.length)return null;
        Plan p=new Plan();p.km=total;p.minutes=minutes;p.first=first;
        double[] state={t[0].initial,t[1].initial},bought={0,0};double cursor=0;
        for(int i=0;i<stops.size();i++){
            Stop s=stops.get(i);double at=positions[i];
            if(!Double.isFinite(at)||at<cursor||at>total||!drive(t,state,at-cursor,first,p,cursor)||!(s.stop.price>0)||!Double.isFinite(s.stop.price))return null;
            int k=s.tank;double before=state[k],qty=Math.max(0,Math.min(t[k].cap, target[i])-before);
            if(qty>1e-7){if(before+qty<t[k].reserve-1e-7)return null;state[k]+=qty;bought[k]+=qty;Purchase purchase=new Purchase(s,at,before,qty,state[k]);p.purchases.add(purchase);p.pump+=purchase.cost;p.fresh&=s.stop.fresh;}
            cursor=at;
        }
        if(!drive(t,state,total-cursor,first,p,cursor))return null;
        p.arrival=state;
        for(int k=0;k<2;k++)p.used[k]=t[k].initial+bought[k]-state[k];
        return p;
    }
    static Plan evaluate(List<Stop> stops,double[] positions,double total,double minutes,Tank[] t,int first,boolean full){
        double[] targets=new double[stops.size()];for(int i=0;i<targets.length;i++)targets[i]=t[stops.get(i).tank].cap;
        Plan result=replay(stops,positions,total,minutes,t,first,targets);
        if(result==null||full)return result;
        // Reduce purchase targets with exact replay; a feasible plan is retained after every change.
        for(int pass=0;pass<2;pass++)for(int i=targets.length-1;i>=0;i--){
            double previous=targets[i],hi=previous,lo=t[stops.get(i).tank].reserve;
            for(int j=0;j<12;j++){
                double mid=(hi+lo)/2;targets[i]=mid;
                if(replay(stops,positions,total,minutes,t,first,targets)!=null)hi=mid;else lo=mid;
            }
            targets[i]=Math.min(t[stops.get(i).tank].cap,Math.ceil(hi*10)/10);
            Plan next=replay(stops,positions,total,minutes,t,first,targets);
            if(next!=null)result=next;else {targets[i]=previous;}
        }
        return result;
    }
    static double score(Plan p,Tank[] t,double[] reference,int policy){
        // Normalize purchases to identical remaining fuel, not just cash paid.
        double cost=p.pump;for(int k=0;k<2;k++)cost-=(p.arrival[k]-t[k].reserve)*reference[k];
        return cost+p.minutes*TripLogic.minuteValue(policy)+p.purchases.size()*TripLogic.stopPenalty(policy);
    }
}
