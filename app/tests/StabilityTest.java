package com.mdovideo.rifornimento;
import android.content.Context;
import java.io.*;
import java.net.*;
import java.util.*;
public final class StabilityTest{
 static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);}
 static List<AciCatalog.Entry> matches(String data)throws Exception{return AciCatalog.match(new ByteArrayInputStream(data.getBytes("UTF-8")),"Fiat Panda","",0);}
 public static void main(String[] args)throws Exception{
  Context c=new Context();c.getSharedPreferences("rifornimento",0).edit().putString("car","Fiat Panda").putString("carDetails","2014").putFloat("cons",4.2f).putString("elog","20.0,30.0").putBoolean("setup",true).apply();
  check(Garage.slots(c)==3&&Prefs.history(c).size()==2,"legacy data retained");
  Prefs.setTankCapacity(c,37);Prefs.setFillLevel(c,70);Prefs.setManualRange(c,618);Prefs.setAciRate(c,.354);Prefs.setManualEuros(c,20);
  check(Garage.create(c,"Fiat Panda","2014",0,5,"test"),"add identical car");
  String second=Garage.active(c);
  check(Prefs.history(c).isEmpty()&&Prefs.fillLevel(c)==-1&&Prefs.manualRange(c)==-1&&Prefs.aciRate(c)==0&&Prefs.setupDone(c),"vehicle isolation and global setup");
  Prefs.setTankCapacity(c,40);Prefs.setFillLevel(c,30);Prefs.setManualRange(c,200);Prefs.addLog(c,50);Prefs.setAciRate(c,.5);
  check(Garage.select(c,Garage.LEGACY)&&Prefs.history(c).size()==2&&Prefs.fillLevel(c)==70&&Prefs.manualRange(c)==618&&Math.abs(Prefs.aciRate(c)-.354)<.00001,"legacy restored");
  check(Garage.select(c,second)&&Prefs.history(c).size()==1&&Prefs.fillLevel(c)==30&&Prefs.manualRange(c)==200,"second restored");
  Prefs.setTankCapacity(c,Double.NaN);Prefs.setFillLevel(c,120);Prefs.setConsumption(c,Double.POSITIVE_INFINITY);
  check(Prefs.tankCapacity(c)==40&&Prefs.fillLevel(c)==30&&Prefs.consumption(c)==5,"invalid vehicle values do not overwrite saved data");
  Prefs.setFuel(c,2);check(Prefs.consumption(c)==0&&Prefs.tankCapacity(c)==0&&Prefs.fillLevel(c)==-1,"new fuel has no inherited consumption or tank");
  Prefs.setConsumption(c,8);Prefs.setTankCapacity(c,30.5);Prefs.setFillLevel(c,60);
  Prefs.setFuel(c,0);check(Prefs.consumption(c)==5&&Prefs.tankCapacity(c)==40&&Prefs.fillLevel(c)==30,"return to independent petrol profile");
  Prefs.setFuel(c,2);check(Prefs.consumption(c)==8&&Prefs.tankCapacity(c)==30.5&&Prefs.fillLevel(c)==60,"LPG independent profile");
  Prefs.setManualRange(c,100);Prefs.confirmTankCapacity(c,31);check(Prefs.manualRange(c)==-1&&Prefs.tankReviewed(c),"changed capacity invalidates range");
  Prefs.setFuel(c,0);
  Context bifuel=new Context();Prefs.saveVehicle(bifuel,"Lancia Ypsilon 1.2L 5MT LPG FWD (69 HP)","1242 / 2021 · 69 CV",0,6.2,"Manuale");
  check(Prefs.factoryFuel(bifuel)==2&&Prefs.supportsFuel(bifuel,0)&&Prefs.supportsFuel(bifuel,2)&&!Prefs.supportsFuel(bifuel,1),"factory fuel independent of selected petrol");
  Prefs.setAciReference(bifuel,.4133,"LANCIA YPSILON 1.2 69CV 5P BENZ+GPL");Prefs.setAciRate(bifuel,.42);Prefs.setFuel(bifuel,2);
  check(Math.abs(Prefs.aciReference(bifuel)-.4133)<.00001&&Math.abs(Prefs.aciRate(bifuel)-.42)<.00001,"ACI shared by bifuel");
  Prefs.suggestConsumption(bifuel,2,7.7,"WLTP");check(Math.abs(Prefs.consumption(bifuel)-7.7)<.00001,"specific suggested gas consumption");
  Prefs.setFuel(bifuel,0);check(Math.abs(Prefs.consumption(bifuel)-6.2)<.00001,"petrol preserved");
  check(Prefs.declaredFuel("Volkswagen Golf TGI",0)==3&&Prefs.declaredFuel("Dacia Sandero Eco-G",0)==2,"general fuel markers");
  check(Garage.create(c,"Third","",1,5,"test")&&!Garage.create(c,"Fourth","",0,5,"test"),"three default slots");
  check(Garage.expand(c,20)&&!Garage.expand(c,21),"slot limits");
  for(int i=3;i<20;i++)check(Garage.create(c,"Auto "+i,"",0,5,"test"),"add up to 20");
  check(!Garage.create(c,"Overflow","",0,5,"test"),"20 hard limit");
  check(Garage.remove(c,second)&&!Garage.ids(c).contains(second),"remove profile");
  check(Garage.select(c,Garage.LEGACY)&&Prefs.setupDone(c)&&Prefs.history(c).size()==2,"legacy remains intact");
  check(AciCatalog.exact(matches("0\tFIAT PANDA\t0.3540\n1\tFIAT PANDA\t0.4\n"))!=null,"exact fuel match");
  check(AciCatalog.exact(matches("0\tFIAT PANDA\t0.3540\n0\tFIAT PANDA\t0.4\n"))==null,"ambiguous rates");
  check(AciCatalog.exact(matches("0\tFIAT PANDA 1.2\t0.4\n"))==null,"similar not automatic");
  check(AciCatalog.match(new ByteArrayInputStream("0\tVOLKSWAGEN GOLF 1.6\t0.4\n".getBytes("UTF-8")),"VW Golf","1598 / 2014",0).size()==1,"brand alias");
  check(AciCatalog.exact(AciCatalog.match(new ByteArrayInputStream("0\tVOLKSWAGEN GOLF 1.6\t0.4\n".getBytes("UTF-8")),"VW Golf","1598 / 2014",0))==null,"alias needs confirmation");
  List<AciCatalog.Entry> ranked=AciCatalog.match(new ByteArrayInputStream("1\tVOLKSWAGEN GOLF 2.0 TDI 150CV\t0.4\n1\tVOLKSWAGEN GOLF 1.6 TDI 105CV\t0.35\n1\tVOLKSWAGEN GOLFPLUS 2.0 TDI 150CV\t0.5\n".getBytes("UTF-8")),"VW Golf 2.0L TDI 150 HP","1968 / 2020 · 150 CV",1);
  check(ranked.size()==1&&ranked.get(0).name.contains("150CV")&&AciCatalog.exact(ranked)==null,"rank engine suggestions without false exact match");
  check(AciCatalog.exact(AciCatalog.match(new ByteArrayInputStream("2\tLANCIA YPSILON 1.2 69CV 5P BENZ+GPL\t0.4133\n".getBytes("UTF-8")),"Lancia Ypsilon 1.2L 5MT LPG FWD (69 HP)","1242 / 2019 · 69 CV",2))!=null,"verified Ypsilon LPG alias");
  check(ReleaseIntegrity.asset("https://github.com/mdo-video/Rifornimento/releases/download/v1.58/Rifornimento.apk","v1.58"),"official asset");
  check(ReleaseIntegrity.tag("v1.70.4.2")&&ReleaseIntegrity.tag("v1.70.4.3"),"four-part hotfix tags");
  check(ReleaseIntegrity.asset("https://github.com/mdo-video/Rifornimento/releases/download/v1.70.4.2/Rifornimento.apk","v1.70.4.2"),"four-part hotfix asset");
  check(!ReleaseIntegrity.tag("catalog-2026-v2")&&!ReleaseIntegrity.tag("v1.70.4.2-beta")&&!ReleaseIntegrity.tag("v1..70")&&!ReleaseIntegrity.tag("v1.9999999999"),"reject non-app or malformed tags");
  check(!ReleaseIntegrity.asset("https://github.com/mdo-video/Rifornimento/releases/download/v1.70.4.2/Rifornimento.apk","v1.70.4.3"),"reject mismatched hotfix version");
  check(!ReleaseIntegrity.asset("https://evil.example/Rifornimento.apk","v1.58"),"wrong asset");
  check(!ReleaseIntegrity.downloadHost(new URL("http://github.com/x"))&&!ReleaseIntegrity.downloadHost(new URL("https://github.com.evil.example/x")),"reject unsafe redirect");
  check(ReleaseIntegrity.downloadHost(new URL("https://release-assets.githubusercontent.com/x")),"GitHub asset CDN");
  File f=File.createTempFile("integrity","apk");try{
   try(FileOutputStream out=new FileOutputStream(f)){out.write(new byte[]{1,2,3});}
   String digest=ReleaseIntegrity.sha256(f);check(ReleaseIntegrity.matches(f,digest,3),"correct digest");
   try(FileOutputStream out=new FileOutputStream(f)){out.write(new byte[]{1,2,4});}
   check(!ReleaseIntegrity.matches(f,digest,3),"tampered same-length APK rejected");
  }finally{f.delete();}
  String careId=Garage.active(c);
  check(VehicleCare.record(c,careId,100000,1000)&&VehicleCare.record(c,careId,100300,2000),"odometer readings");
  check(!VehicleCare.record(c,careId,90000,3000)&&!VehicleCare.record(c,careId,100400,500),"reject backwards reading");
  check(VehicleCare.undo(c,careId)&&VehicleCare.odometer(c,careId)==100000,"correct last reading");
  check(VehicleCare.setDue(c,careId,"bollo","2027-02-28")&&!VehicleCare.setDue(c,careId,"bollo","2027-02-29"),"valid due date");
  check(!VehicleCare.setDue(c,careId,"unknown","2027-02-28")&&!VehicleCare.validLog("1:100;2:90"),"reject malformed care data");
  check(Garage.select(c,Garage.ids(c).get(1))&&VehicleCare.odometer(c,Garage.active(c))==-1&&VehicleCare.due(c,Garage.active(c),"bollo").isEmpty(),"care per vehicle");
  List<AciCatalog.Entry> qubo=AciCatalog.match(new ByteArrayInputStream("3\tFIAT QUBO 1.4 70CV BENZ+MET\t0.4032\n0\tFIAT QUBO 1.4 77CV\t0.38\n".getBytes("UTF-8")),"Fiat Qubo 1.4L Natural Power 5MT FWD (70 HP)","1360 / 2008–2019 · 77 CV",3);
  check(qubo.size()==1&&AciCatalog.exact(qubo)!=null,"verified Qubo ACI alias in methane category");
  check(Garage.select(c,Garage.LEGACY),"legacy profile for plan test");
  check(Prefs.saveVehicle(c,"Fiat 500X 1.3L Multijet II 5MT FWD (95 HP)","1248 / 2018–2024 · 95 CV",1,4.2,ConsumptionPlan.CATALOG),"catalog diesel saved");
  check(Math.abs(Prefs.rawConsumptionFor(c,1)-4.2)<.00001&&Math.abs(Prefs.consumptionFor(c,1)-5.6)<.00001,"raw catalog distinct from planning");
  check(Math.abs(Prefs.consumptionFor(c,1)-5.6)<.00001,"no compound adjustment");
  Prefs.setConsumption(c,6.1);
  check(Math.abs(Prefs.consumptionFor(c,1)-6.1)<.00001,"manual overrides plan");
  check(Prefs.saveVehicle(c,"Alfa Romeo MiTo 0.9L 6MT FWD (105 HP)","875 / 2016–2018 · 105 CV",0,4.2,ConsumptionPlan.CATALOG),"catalog petrol saved");
  check(Prefs.consumptionFor(c,0)==7.0,"MiTo planning estimate");
  check(ConsumptionPlan.estimate("Other","1600 / 2022 · 100 CV",0,6)==7.4,"generic petrol");
  check(ConsumptionPlan.estimate("Other","1600 / 2022 · 100 CV",1,6)==7.1,"generic diesel");
  check(ConsumptionPlan.estimate("Other","1600 / 2022 · 100 CV",3,4.2)==4.2,"no unverified CNG correction");
  check(ConsumptionPlan.estimate("Fiat 500X 1.3L Multijet II 5MT FWD (95 HP)","1248 / 2016 · 95 CV",1,4.2)!=5.6,"no wrong-year specific match");
  check(ConsumptionPlan.effective("Other","1600 / 2022",0,6,"Misurato pieno-pieno · 500 km")==6,"measured preserved");
  Context quick=new Context();
  check(Prefs.saveVehicle(quick,"Auto iniziale","1000 / 2002",0,0,Garage.UNKNOWN_CONSUMPTION),"unknown consumption allowed without fake value");
  check(Prefs.consumption(quick)==0&&!Prefs.vp(quick).contains("cons"),"unknown stored as absence");
  check(!Prefs.saveVehicle(quick,"Errore","",0,0,"Manuale"),"reject zero manual consumption");
  check(Garage.createCatalog(quick,"Seconda","",0,5,"Manuale")&&Garage.createCatalog(quick,"Terza","",1,5,"Manuale"),"three default slots");
  check(Garage.slotsForAdd(quick)==5&&Garage.slots(quick)==3,"preview expansion without mutation");
  check(Garage.createCatalog(quick,"Quarta","",0,0,Garage.UNKNOWN_CONSUMPTION)&&Garage.slots(quick)==5&&Garage.ids(quick).size()==4,"atomic auto expansion");
  check(Prefs.consumption(quick)==0&&Prefs.history(quick).isEmpty(),"new incomplete profile isolated");
  Prefs.suggestConsumption(quick,0,6,"Catalogo · consumo misto");
  check(Prefs.consumption(quick)>0,"missing consumption can be recovered");
  for(int i=4;i<20;i++)check(Garage.createCatalog(quick,"Auto "+i,"",0,5,"Manuale"),"auto expand up to twenty");
  check(Garage.slotsForAdd(quick)==0&&!Garage.createCatalog(quick,"Overflow","",0,5,"Manuale"),"hard limit auto expansion");
  String mid=Garage.active(quick);
  Maintenance.Entry e=new Maintenance.Entry(1,"2025-01-01",20000,8500);
  check(Maintenance.save(quick,mid,-1,e,null),"maintenance add");
  check(Maintenance.total(Maintenance.entries(quick,mid),"2025-01-01","2025-12-31")==8500,"maintenance annual total");
  check(!Maintenance.validLog("0,2025-02-29,100,100")&&!Maintenance.validPlan("2025-01-01,-2"),"maintenance invalid");
  check(Maintenance.status(new Maintenance.Plan("2027-01-01",30000),java.time.LocalDate.parse("2026-12-15"),29000)==2,"soon");
  check(Maintenance.status(new Maintenance.Plan("",30000),java.time.LocalDate.parse("2026-12-15"),31000)==3,"due mileage");
  check(Maintenance.status(new Maintenance.Plan("",30000),java.time.LocalDate.parse("2026-12-15"),-1)==4,"unknown mileage");
  check(!Maintenance.remove(quick,mid,0,new Maintenance.Entry(0,"2025-01-01",20000,8500))&&Maintenance.remove(quick,mid,0,e),"stale delete rejected");
  System.out.println("Stability tests OK (JVM fakes; no Android instrumentation)");
 }
}
