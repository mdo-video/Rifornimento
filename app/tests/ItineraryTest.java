package com.mdovideo.rifornimento;
import java.util.*;
public class ItineraryTest {
 static void check(boolean b,String label){if(!b)throw new AssertionError(label);}
 static TripLogic.Route route(TripLogic.Point... p){
  double[] d=new double[p.length-1],m=new double[d.length];double km=0;for(int i=0;i<d.length;i++){d[i]=Math.abs(p[i+1].lng-p[i].lng)*100;m[i]=d[i];km+=d[i];}
  return new TripLogic.Route(Arrays.asList(p),km,km,d,m);
 }
 public static void main(String[] args)throws Exception{
  TripLogic.Point a=new TripLogic.Point(42,14),b=new TripLogic.Point(42,15),c=new TripLogic.Point(42,16);
  List<TripLogic.Point> p=ItineraryLogic.ordered(Arrays.asList(a,b,c),true);
  check(p.size()==4&&p.get(3)==a&&p.get(1)==b,"return preserves mandatory stops");
  List<TripLogic.Route> base=Arrays.asList(route(a,b),route(b,c),route(c,a));
  ItineraryLogic.Verified v=ItineraryLogic.verify(p,base,Collections.emptyList(),ItineraryTest::route,null);
  check(v.km==400&&v.arrivalKm[0]==100&&v.arrivalKm[1]==200&&v.arrivalKm[2]==400,"continuous distance");
  TripMulti.Stop s=new TripMulti.Stop();s.station=new Fuel.Station();s.station.lat=42;s.station.lng=15.5;s.leg=1;s.progress=150;s.price=1.8;s.fresh=true;
  final boolean[] mandatory={false};v=ItineraryLogic.verify(p,base,Arrays.asList(s),points->{mandatory[0]=points[0]==b&&points[points.length-1]==c;return route(points);},null);
  check(mandatory[0]&&v.stopKm[0]==150&&v.arrivalKm[1]==200,"station preserves both endpoints");
  TripMulti.Plan plan=TripMulti.evaluate(Arrays.asList(s),v.stopKm,v.km,v.minutes,400,400,40,50,5,-1,false,20);
  check(plan!=null&&plan.arrival>=8&&plan.pump>0,"continuous fuel");
  s.leg=4;try{ItineraryLogic.verify(p,base,Arrays.asList(s),ItineraryTest::route,null);throw new AssertionError("invalid leg accepted");}catch(IllegalArgumentException expected){}
  System.out.println("Itinerary tests OK");
 }
}
