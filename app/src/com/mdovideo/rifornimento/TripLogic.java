package com.mdovideo.rifornimento;
import java.util.*;
final class TripLogic {
    static final double CORRIDOR=3.0;
    static final class Point{
        final double lat,lng;
        Point(double a,double b){lat=a;lng=b;}
    }
    static final class Route{
        final List<Point> points;final double km,minutes;
        final double[] legKm,legMin;
        Route(List<Point> p,double k,double m,double[] l,double[] t){points=p;km=k;minutes=m;legKm=l;legMin=t;}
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
        Fuel.Station station;int group,leg;double rank;
    }
    static final class Result{
        Candidate candidate;double price,quantity,pump,extraKm,extraMin,extraCost,score,beforeKm,afterKm;boolean verifiedRange;
    }
    static String groupName(int n){return n==0?"Prima di partire":n==1?"Lungo il percorso":n==2?"All'arrivo":"Durante il ritorno";}
    static List<Candidate> shortlist(Fuel.Dataset d,Corridor out,Corridor back,int fuel,int mode,double quantity,double consumption,double reference){
        List<List<Candidate>> groups=new ArrayList<List<Candidate>>();for(int i=0;i<4;i++)groups.add(new ArrayList<Candidate>());
        for(Fuel.Station s:d.stations){
            double p=s.priceFor(fuel,mode);if(!(p>0))continue;
            Projection a=out.project(s.lat,s.lng);
            if(a.distance<=CORRIDOR){
                double edge=Math.min(3,Math.max(.3,out.km*.2));
                int group=a.progress<=edge?0:a.progress>=out.km-edge?2:1;
                add(groups.get(group),s,group,0,quantity*p+2*a.distance*1.3*consumption/100*reference);
            }
            if(back!=null){Projection z=back.project(s.lat,s.lng);
                if(z.distance<=CORRIDOR)add(groups.get(3),s,3,1,quantity*p+2*z.distance*1.3*consumption/100*reference);
            }
        }
        List<Candidate> result=new ArrayList<Candidate>();
        for(List<Candidate> group:groups){
            Collections.sort(group,new Comparator<Candidate>(){public int compare(Candidate a,Candidate b){return Double.compare(a.rank,b.rank);}});
            for(int i=0;i<Math.min(1,group.size());i++)result.add(group.get(i));
        }return result;
    }
    private static void add(List<Candidate> list,Fuel.Station s,int g,int l,double rank){Candidate c=new Candidate();c.station=s;c.group=g;c.leg=l;c.rank=rank;list.add(c);}
    static Result evaluate(Candidate c,Route out,Route back,Route via,int fuel,int mode,double target,double reference,double consumption,double capacity,int level,boolean full){
        return evaluate(c,out,back,via,fuel,mode,target,reference,consumption,capacity,level,full,-1);
    }
    static boolean canTravel(double km,double consumption,double capacity,int level,int manualRange){
        if(!(km>=0))return false;
        if(manualRange>=0&&km>Math.max(0,manualRange*.9))return false;
        if(!(capacity>0)||level<0||level>100||!(consumption>0))return manualRange>=0;
        double reserve=Math.min(capacity*.1,Math.max(capacity*.05,1));
        return capacity*level/100.0-km*consumption/100>=reserve;
    }
    static Result evaluate(Candidate c,Route out,Route back,Route via,int fuel,int mode,double target,double reference,double consumption,double capacity,int level,boolean full,int manualRange){
        if(via.legKm.length!=2||consumption<=0||reference<=0)return null;
        double base=out.km+(back==null?0:back.km),baseMin=out.minutes+(back==null?0:back.minutes);
        double total=via.km+(c.leg==0?(back==null?0:back.km):out.km);
        double totalMin=via.minutes+(c.leg==0?(back==null?0:back.minutes):out.minutes);
        double before=via.legKm[0]+(c.leg==1?out.km:0),after=total-before;
        if(before<0||after<0||total<base-.5)return null;
        double burn=consumption/100,extra=Math.max(0,total-base);
        boolean known=capacity>0&&level>=0&&level<=100;
        double remaining=known?capacity*level/100.0-before*burn:Double.NaN;
        double reserve=known?Math.min(capacity*.1,Math.max(capacity*.05,1)):0;
        if(known&&remaining<reserve)return null;
        if(manualRange>=0&&before>Math.max(0,manualRange*.9))return null;
        if(full&&!known)return null;
        double quantity=full?capacity-remaining:target;
        if(known&&quantity>capacity-remaining+.001)return null;
        if(quantity<=.001||!Double.isFinite(quantity)||capacity>0&&quantity>capacity+.001)return null;
        if(known&&remaining+quantity-after*burn<reserve)return null;
        if(manualRange>=0){double kmPerUnit=100/consumption;if(known&&level>0)kmPerUnit=Math.min(kmPerUnit,manualRange/(capacity*level/100.0));if(total>Math.max(0,manualRange*.9)+quantity*kmPerUnit*.9)return null;}
        double price=c.station.priceFor(fuel,mode);if(!(price>0))return null;
        Result r=new Result();r.candidate=c;r.price=price;r.quantity=quantity;r.pump=quantity*price;r.extraKm=extra;r.extraMin=Math.max(0,totalMin-baseMin);r.extraCost=extra*burn*reference;r.beforeKm=before;r.afterKm=after;r.verifiedRange=known;
        // Compare equal final fuel: additional fuel bought is credited at reference price.
        r.score=r.pump+r.extraCost+(target-quantity)*reference;
        return r;
    }
}
