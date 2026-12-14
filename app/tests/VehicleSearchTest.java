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
  System.out.println("Vehicle search regression tests passed");
 }
}
