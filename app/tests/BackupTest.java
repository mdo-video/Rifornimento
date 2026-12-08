package com.mdovideo.rifornimento;
import android.content.*;
import java.io.*;
import java.nio.file.Files;
public final class BackupTest{
 static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);}
 static class TestContext extends Context{
  final File dir;
  TestContext()throws IOException{dir=Files.createTempDirectory("rifornimento-backup").toFile();}
  @Override public File getFilesDir(){return dir;}
 }
 static void fail(byte[] bytes)throws Exception{
  try{BackupFormat.decode(bytes);throw new AssertionError("invalid backup accepted");}catch(IOException expected){}
 }
 public static void main(String[] args)throws Exception{
  TestContext source=new TestContext(),target=new TestContext();
  Prefs.setSetupDone(source,true);Prefs.saveVehicle(source,"Fiat Panda","2014",0,4.2,"Manuale");Prefs.setTankCapacity(source,37);Prefs.setFillLevel(source,70);Prefs.setManualRange(source,618);Prefs.setFuel(source,2);Prefs.setConsumption(source,8);Prefs.confirmTankCapacity(source,30.5);Prefs.setFillLevel(source,55);Prefs.setFuel(source,0);Prefs.addLog(source,20);Prefs.setAciRate(source,.354);
  check(VehicleCare.record(source,Garage.active(source),120000,1000)&&VehicleCare.setDue(source,Garage.active(source),"bollo","2027-01-31"),"vehicle care source");
  source.getSharedPreferences("widget_snapshot",0).edit().putString("trip_destination","Milano").putString("profile","private-cache").putLong("lat",123).apply();
  Garage.create(source,"Fiat Panda","2014",0,5,"Manuale");Prefs.setTankCapacity(source,40);Prefs.setFillLevel(source,35);Prefs.addLog(source,55);Prefs.setTripReserve(source,25);VehicleCare.record(source,Garage.active(source),20000,2000);VehicleCare.setDue(source,Garage.active(source),"assicurazione","2027-05-01");
  check(Maintenance.save(source,Garage.active(source),-1,new Maintenance.Entry(0,"2025-01-01",19000,12000),null),"maintenance source");
  check(Maintenance.setPlan(source,Garage.active(source),0,new Maintenance.Plan("2027-01-01",30000)),"plan source");
  check(ProfessionalStore.cost(source,Garage.active(source),-1,null,new CostLedger.Cost("2025-01-01",0,45000,"Polizza")),"ownership source");
  check(ProfessionalStore.trip(source,Garage.active(source),-1,null,new CostLedger.Trip("2025-01-02","Pescara - Roma","",2000,3540,"Verificata",0)),"trip source");
  byte[] bytes=BackupFormat.encode(BackupStore.capture(source));BackupFormat.Snapshot parsed=BackupFormat.decode(bytes);
  check(parsed.cars.size()==2&&parsed.entries()==2&&parsed.slots==3,"roundtrip data");
  check(!parsed.cars.get(0).trip.containsKey("lat")&&!parsed.cars.get(0).trip.containsKey("profile"),"no GPS cache");
  byte[] broken=bytes.clone();broken[broken.length-1]^=1;fail(broken);fail(java.util.Arrays.copyOf(bytes,bytes.length-1));fail(new byte[0]);
  Prefs.setSetupDone(target,true);Prefs.saveVehicle(target,"Originale","",0,6,"Manuale");Prefs.addLog(target,99);
  BackupStore.restore(target,parsed);
  check(Garage.ids(target).size()==2&&Prefs.fillLevel(target)==35&&Prefs.history(target).get(0).euros==55&&Prefs.tripReserve(target)==25,"restore active car");
  check(VehicleCare.odometer(target,Garage.active(target))==20000&&VehicleCare.due(target,Garage.active(target),"assicurazione").equals("2027-05-01"),"restore active care");
  check(Maintenance.entries(target,Garage.active(target)).size()==1&&Maintenance.entries(target,Garage.active(target)).get(0).cents==12000&&Maintenance.plan(target,Garage.active(target),0).km==30000,"restore maintenance");
  check(ProfessionalStore.costs(target,Garage.active(target)).size()==1&&ProfessionalStore.trips(target,Garage.active(target)).get(0).mileage()==7080,"restore professional");
  Garage.select(target,Garage.ids(target).get(0));
  check(ProfessionalStore.costs(target,Garage.active(target)).isEmpty()&&ProfessionalStore.trips(target,Garage.active(target)).isEmpty(),"professional isolation");
  check(Maintenance.entries(target,Garage.active(target)).isEmpty()&&Maintenance.plan(target,Garage.active(target),0).empty(),"maintenance isolation");
  check(Prefs.fillLevel(target)==70&&Prefs.manualRange(target)==618&&Math.abs(Prefs.aciRate(target)-.354)<.00001&&Prefs.history(target).get(0).euros==20,"restore first car");
  check(VehicleCare.odometer(target,Garage.active(target))==120000&&VehicleCare.due(target,Garage.active(target),"bollo").equals("2027-01-31")&&VehicleCare.due(target,Garage.active(target),"assicurazione").isEmpty(),"restore isolated care");
  Prefs.setFuel(target,2);check(Prefs.factoryFuel(target)==0&&Prefs.consumption(target)==8&&Prefs.tankCapacity(target)==30.5&&Prefs.fillLevel(target)==55&&Prefs.tankReviewed(target),"restore separate fuel profile");Prefs.setFuel(target,0);
  check(target.getSharedPreferences("widget_trip_"+Garage.active(target),0).getString("trip_destination","").equals("Milano"),"restore legacy trip");
  check(BackupStore.hasPrevious(target),"automatic previous copy");
  BackupStore.restore(target,BackupStore.previousSnapshot(target));
  check(Garage.ids(target).size()==1&&Prefs.carModel(target).equals("Originale")&&Prefs.history(target).get(0).euros==99,"undo restore");
  // Simulate process interruption after changing metadata and before journal removal.
  BackupFormat.Snapshot before=BackupStore.capture(target);
  Files.write(new File(target.getFilesDir(),"restore-pending.backup").toPath(),BackupFormat.encode(before));
  target.getSharedPreferences("garage_meta",0).edit().putString("ids","legacy").putString("active","legacy").apply();
  Prefs.setTripReserve(target,30);
  check(BackupStore.recover(target)&&Prefs.carModel(target).equals("Originale")&&Prefs.tripReserve(target)==15,"interrupted restore rollback");
  System.out.println("Backup tests OK (JVM fakes; no Android instrumentation)");
 }
}
