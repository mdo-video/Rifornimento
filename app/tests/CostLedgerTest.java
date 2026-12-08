package com.mdovideo.rifornimento;
import java.time.*;
import java.util.*;
public class CostLedgerTest{
 static void check(boolean b,String label){if(!b)throw new AssertionError(label);}
 public static void main(String[] args){
  CostLedger.Cost c=new CostLedger.Cost("2025-02-01",0,45000,"Polizza; test, prova");
  CostLedger.Trip t=new CostLedger.Trip("2025-02-02","Pescara - Roma","Cliente",2005,3540,"Tariffa verificata 2025",1200);
  check(t.mileage()==7098&&t.total()==8298,"round cents");
  check(CostLedger.validCosts(CostLedger.encodeCosts(Arrays.asList(c))),"cost roundtrip");
  check(CostLedger.validTrips(CostLedger.encodeTrips(Arrays.asList(t))),"trip roundtrip");
  check(!CostLedger.validCosts("2025-02-30,0,100,"),"invalid date");
  check(!CostLedger.valid(new CostLedger.Trip("2025-02-02","Test","",0,3540,"source",0)),"zero km");
  LocalDate from=LocalDate.parse("2025-01-01"),to=LocalDate.parse("2025-12-31");
  long a=from.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli(),b=to.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
  List<History.Entry> h=Arrays.asList(new History.Entry(a,20,0),new History.Entry(0,30,0));
  List<Maintenance.Entry> m=Arrays.asList(new Maintenance.Entry(0,"2025-01-01",1000,10000),new Maintenance.Entry(0,"2025-02-01",2000,-1));
  CostLedger.Summary s=CostLedger.summarize(h,m,Arrays.asList(c),from,to);
  check(s.total()==57000&&s.unknown==2,"exclude missing and reimbursements");
  CostLedger.Distance d=CostLedger.distance(Arrays.asList(new VehicleCare.Reading(a,1000),new VehicleCare.Reading(b,6000)),h,from,to);
  check(d!=null&&d.km==5000,"distance");
  check(CostLedger.distance(Arrays.asList(new VehicleCare.Reading(a,6000),new VehicleCare.Reading(b,1000)),h,from,to)==null,"reject decreasing");
  check(CostLedger.csvText("=1+1").startsWith("\"'"),"formula injection");
  System.out.println("Cost ledger tests OK");
 }
}
