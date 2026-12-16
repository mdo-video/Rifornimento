package com.mdovideo.rifornimento;
import java.util.*;
/** Ordered mandatory destinations; station detours never replace a destination. */
final class ItineraryLogic {
    static final int MAX_DESTINATIONS=7;
    interface Router {TripLogic.Route route(TripLogic.Point... points)throws Exception;}
    interface Progress {void leg(int done,int total);}
    static final class Verified {
        final double km,minutes,tollKm;final double[] stopKm,arrivalKm,legMinutes;
        Verified(double k,double m,double[] s,double[] a,double[] t){this(k,m,s,a,t,Double.NaN);}
        Verified(double k,double m,double[] s,double[] a,double[] t,double toll){km=k;minutes=m;stopKm=s;arrivalKm=a;legMinutes=t;tollKm=toll;}
    }
    static List<TripLogic.Point> ordered(List<TripLogic.Point> destinations,boolean round){
        if(destinations==null||destinations.size()<2||destinations.size()>MAX_DESTINATIONS+1)throw new IllegalArgumentException("Destinazioni non valide");
        ArrayList<TripLogic.Point> out=new ArrayList<>(destinations);if(round)out.add(out.get(0));return out;
    }
    static List<TripMulti.Stop> candidates(Fuel.Dataset data,List<TripLogic.Route> base,int fuel,int mode,long now){
        List<TripMulti.Stop> all=new ArrayList<>();double offset=0;
        for(int i=0;i<base.size();i++){TripLogic.Route route=base.get(i);
            for(TripMulti.Stop s:TripMulti.candidates(data,new TripLogic.Corridor(route),null,fuel,mode,now)){s.leg=i;s.progress+=offset;all.add(s);}offset+=route.km;
        }return all;
    }
    static Verified verify(List<TripLogic.Point> points,List<TripLogic.Route> base,List<TripMulti.Stop> stops,Router router,Progress progress)throws Exception{
        if(points.size()!=base.size()+1||stops.size()>TripMulti.MAX_STOPS)throw new IllegalArgumentException("Itinerario non valido");
        int prevLeg=-1;double prevPosition=-1;for(TripMulti.Stop s:stops){if(s.leg<prevLeg||s.leg<0||s.leg>=base.size()||s.progress<prevPosition)throw new IllegalArgumentException("Soste fuori ordine");prevLeg=s.leg;prevPosition=s.progress;}
        double km=0,minutes=0,toll=0;int index=0,done=0,totalLegs=base.size()+stops.size();
        double[] at=new double[stops.size()],arrivals=new double[base.size()],times=new double[base.size()];
        for(int leg=0;leg<base.size();leg++){
            if(Thread.currentThread().isInterrupted())throw new InterruptedException();
            int first=index;while(index<stops.size()&&stops.get(index).leg==leg)index++;
            if(first==index){TripLogic.Route r=base.get(leg);km+=r.km;minutes+=r.minutes;toll+=r.tollKm;times[leg]=r.minutes;done++;if(progress!=null)progress.leg(done,totalLegs);}
            else{
                List<TripLogic.Point> p=new ArrayList<>();p.add(points.get(leg));for(int j=first;j<index;j++)p.add(new TripLogic.Point(stops.get(j).station.lat,stops.get(j).station.lng));p.add(points.get(leg+1));
                double before=minutes;
                for(int start=0;start<p.size()-1;){
                    int end=Math.min(start+7,p.size()-1);
                    TripLogic.Route route=router.route(p.subList(start,end+1).toArray(new TripLogic.Point[0]));
                    if(route.legKm.length!=end-start||!Double.isFinite(route.km)||route.km<0||!Double.isFinite(route.minutes)||route.minutes<0)throw new java.io.IOException("Tratto non verificato");
                    TripLogic.Corridor corridor=null;
                    for(int j=0;j<route.legKm.length;j++){
                        double delta=route.legKm[j];if(!Double.isFinite(delta)||delta<0)throw new java.io.IOException("Distanza non valida");km+=delta;
                        int local=start+j+1;
                        if(local<=index-first){TripMulti.Stop stop=stops.get(first+local-1);
                            if(TripLogic.declaredDirection(stop.station)!=0){if(corridor==null)corridor=new TripLogic.Corridor(route);if(!TripLogic.directionCompatible(stop.station,corridor))throw new java.io.IOException("Direzione distributore incompatibile");}
                            at[first+local-1]=km;
                        }
                        done++;if(progress!=null)progress.leg(done,totalLegs);
                    }
                    minutes+=route.minutes;toll+=route.tollKm;start=end;
                }
                times[leg]=minutes-before;
            }
            arrivals[leg]=km;
        }
        if(index!=stops.size())throw new java.io.IOException("Soste non verificate");
        return new Verified(km,minutes,at,arrivals,times,toll);
    }
}
