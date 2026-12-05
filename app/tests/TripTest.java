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
        System.out.println("Trip logic tests OK");
    }
}
