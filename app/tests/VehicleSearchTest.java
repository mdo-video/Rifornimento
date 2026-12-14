package com.mdovideo.rifornimento;
import java.io.*;import java.util.*;
public class VehicleSearchTest{
 static InputStream rows(String s)throws Exception{return new ByteArrayInputStream(s.getBytes("UTF-8"));}
 static void ok(boolean b){if(!b)throw new AssertionError();}
 public static void main(String[] args)throws Exception{
  String sample="Fiat Panda\t0.9L Turbo TwinAir 5MT (85 HP)\t2012\t2018\t875\t86\tBenzina\t5.2\tPanda\tGasoline\n"+
  "Fiat Panda\t1.2L (69 HP)\t2012\t2020\t1242\t69\tGPL\t7.1\tPanda\tLPG\n"+
  "Volkswagen Golf\t2.0 TDI\t2015\t2020\t1968\t150\tDiesel\t5.0\tGolf\tDiesel\n";
  ok(VehicleCatalog.search(rows(sample),"Fiat Pnada 2014 0,9 85 CV").size()==1);
  ok(VehicleCatalog.search(rows(sample),"Fiat Panda 2014 LPG").get(0).fuelIndex()==2);
  ok(VehicleCatalog.search(rows(sample),"VW Golf 2017 gasolio 110 kW").size()==1);
  ok(VehicleCatalog.search(rows(sample),"Fiat Panda 2014 120 CV").isEmpty());
  ok(VehicleCatalog.search(rows(sample),"Fiat Panda 1999").isEmpty());
  String tanks="Fiat Qubo 1.4 Natural Power\t2008\t2019\t1368\t70\t3\t13\n";
  List<VehicleCatalog.Car> a=VehicleCatalog.searchTanks(rows(tanks),"Fiat Qubo 2014 CNG");
  ok(a.size()==1&&a.get(0).consumption==0&&a.get(0).fuelIndex()==3);
  ok(VehicleCatalog.search(rows(sample),"Fiat Panda 2014 1242 cc").size()==1);
  if(args.length>0){List<VehicleCatalog.Car> real=VehicleCatalog.search(new FileInputStream(args[0]),"Fiat Panda 2014");ok(!real.isEmpty());System.out.println("Real catalog Panda results: "+real.size());}
  String bmw="BMW 1 Series\t118d 6MT RWD (122 HP)\t2004\t2007\t1995\t121\tDiesel\t5.6\t1 Series (2004)\tDiesel\n"+
  "BMW 1 Series\t118d 6MT RWD (143 HP)\t2007\t2011\t1995\t143\tDiesel\t4.7\t1 Series 3 doors (2007)\tDiesel\n"+
  "BMW 1 Series\t118d 6MT RWD (143 HP)\t2007\t2011\t1995\t143\tDiesel\t4.7\t1 Series (2007)\tDiesel\n"+
  "BMW 1 Series\t116d 6MT RWD (116 HP)\t2011\t2015\t1995\t116\tDiesel\t4.4\t1 Series (2011)\tDiesel\n";
  ok(VehicleCatalog.search(rows(bmw),"bmw e87 2005").size()==1);
  ok(VehicleCatalog.search(rows(bmw),"BMW E87 2008").size()==1);
  ok(VehicleCatalog.search(rows(bmw),"BMW E81 2008").size()==1);
  ok(VehicleCatalog.search(rows(bmw),"BMW E87 2015").isEmpty());
  ok(VehicleCatalog.search(rows(bmw),"BMW E87 2005 benzina").isEmpty());
  ok(VehicleCatalog.search(rows(bmw),"BMW Serie 1 2005").size()==1);
  ok(VehicleCatalog.search(rows(bmw),"BMW E87 E81 2008").isEmpty());
  ok(VehicleCatalog.search(rows(bmw),"BMW F20 2014").size()==1);
  if(args.length>0){
   List<VehicleCatalog.Car> e87=VehicleCatalog.search(new FileInputStream(args[0]),"bmw e87 2005");
   ok(e87.size()>=5);for(VehicleCatalog.Car car:e87)ok(car.name.startsWith("BMW 1 Series ")&&car.year.equals("2005"));
   System.out.println("Real catalog BMW E87 2005 results: "+e87.size());
  }
  String multi="Fiat Panda\t1.2\t2003\t2011\t1242\t60\tBenzina\t5.6\tPanda (2003)\tGasoline\n"+
  "Fiat Panda\t1.2\t2011\t2024\t1242\t69\tBenzina\t5.2\tPanda (2011)\tGasoline\n"+
  "Peugeot 208\t1.2\t2019\t2023\t1199\t100\tBenzina\t5.0\t208 5 doors (2019)\tGasoline\n"+
  "Audi A3\t2.0 TDI\t2008\t2012\t1968\t140\tDiesel\t5.0\tA3 (2008)\tDiesel\n"+
  "Toyota Yaris\t1.5 eCVT\t2019\t2024\t1490\t91\tBenzina\t4.0\tYaris 5 Doors (2019)\tGasoline\n"+
  "Toyota Yaris Cross\t1.5 eCVT\t2020\t2024\t1490\t91\tBenzina\t4.0\tYaris Cross (2020)\tGasoline\n"+
  "Škoda SKODA Fabia\t1.0\t2014\t2018\t999\t75\tBenzina\t4.9\tFabia (2014)\tGasoline\n";
  ok(VehicleCatalog.search(rows(multi),"Fiat 319 2014").size()==1);
  ok(VehicleCatalog.search(rows(multi),"Fiat Panda 169 2010").size()==1);
  ok(VehicleCatalog.search(rows(multi),"Fiat Panda 319 2005").isEmpty());
  ok(VehicleCatalog.search(rows(multi),"Peugeot 208 2019").size()==1);
  ok(VehicleCatalog.search(rows(multi),"Audi 8P 2010 diesel").size()==1);
  ok(VehicleCatalog.search(rows(multi),"Toyota XP210 2021").size()==1);
  ok(VehicleCatalog.search(rows(multi),"Skoda Fabia NJ 2015").size()==1);
  ok(VehicleCatalog.search(rows(multi),"BMW 8P 2010").isEmpty());
  if(args.length>0){
   String[] queries={"BMW E87 2005","Fiat Panda 319 2014","Fiat Punto 188 2003","Alfa Romeo MiTo 955 2016","Audi A3 8P 2010","VW Golf MK7 2015","Toyota Yaris XP210 2022","Renault Clio X98 2015","Seat Leon 5F 2015","Opel Corsa D 2010","Peugeot 208 P21 2022"};
   for(String q:queries){List<VehicleCatalog.Car> matches=VehicleCatalog.search(new FileInputStream(args[0]),q);if(matches.isEmpty())throw new AssertionError("real catalog: "+q);System.out.println(q+": "+matches.size()+" variants");}
  }
  System.out.println("Vehicle search regression tests passed");
 }
}
