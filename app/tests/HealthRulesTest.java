package com.mdovideo.rifornimento;
import java.util.*;
public class HealthRulesTest {
 static void check(boolean b,String m){if(!b)throw new AssertionError(m);}
 static List<HealthRules.Observation> run(HealthRules r,long t,double temp,double voltage,double trim){
  return r.inspect(t,1400d,t,25d,temp,t,voltage,t,trim,t,null);
 }
 static boolean has(List<HealthRules.Observation> e,String code){return e.stream().anyMatch(x->x.code.equals(code));}
 public static void main(String[] args){
  HealthRules r=new HealthRules();
  check(run(r,1000,111,11.8,25).isEmpty(),"one anomalous sample no alert");
  check(run(r,16000,111,11.8,25).isEmpty(),"not sustained");
  check(has(run(r,31000,112,11.8,25),"coolant"),"sustained heat");
  List<HealthRules.Observation> e=run(r,46000,113,11.8,25);
  check(has(e,"voltage")&&has(e,"trim"),"sustained voltage and trim");
  r.reset();run(r,1000,112,11.8,25);check(run(r,50000,112,11.8,25).isEmpty(),"gap resets");
  r.reset();run(r,1000,112,11.8,25);
  check(r.inspect(50000,1400d,50000L,20d,112d,1000L,11.8,1000L,25d,1000L,null).isEmpty(),"stale samples ignored");
  r.reset();for(int i=0;i<4;i++)r.inspect(1000+i*5000L,i%2==0?700d:1150d,1000+i*5000L,0d,25d,1000+i*5000L,null,null,null,null,0d);
  e=r.inspect(21000,700d,21000L,0d,25d,21000L,null,null,null,null,0d);
  check(has(e,"idle"),"cold stationary oscillation");
  r.reset();for(int i=0;i<6;i++)check(r.inspect(1000+i*5000L,i%2==0?700d:1150d,1000+i*5000L,0d,25d,1000+i*5000L,null,null,null,null,null).isEmpty(),"missing pedal no assumption");
  System.out.println("HealthRulesTest OK");
 }
}
