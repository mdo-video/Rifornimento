package com.mdovideo.rifornimento;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.List;

/** Impostazioni e registro dei rifornimenti. */
final class Prefs {

    static final int AUTO_AFTER = 10;
    private static final int KEEP = 50;

    private Prefs() { }

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences("rifornimento", Context.MODE_PRIVATE);
    }

    static SharedPreferences vp(Context c){return Garage.current(c);}
    static boolean livePrices(Context c){return sp(c).getBoolean("live_prices",false);}
    static boolean liveChoiceMade(Context c){return sp(c).contains("live_prices");}
    static void setLivePrices(Context c,boolean enabled){sp(c).edit().putBoolean("live_prices",enabled).apply();if(!enabled)LivePrices.clear(c.getFilesDir());}

    static int fuel(Context c) {
        return Math.max(0,Math.min(3,vp(c).getInt("fuel", 0)));
    }

    static int declaredFuel(String name,int fallback){
        String n=AciCatalog.norm(name);
        boolean gas=n.matches(".*\\b(?:gpl|lpg|easypower|eco g|ecog)\\b.*");
        boolean methane=n.matches(".*\\b(?:metano|cng|natural power|tgi|g tron|gtron)\\b.*");
        if(gas&&!methane)return 2;if(methane&&!gas)return 3;return Math.max(0,Math.min(3,fallback));
    }
    static int factoryFuel(Context c){return declaredFuel(carModel(c),vp(c).getInt("factory_fuel_v1",fuel(c)));}
    static int[] supportedFuels(Context c){int f=factoryFuel(c);return f>=2?new int[]{0,f}:new int[]{f};}
    static boolean supportsFuel(Context c,int fuel){for(int f:supportedFuels(c))if(f==fuel)return true;return false;}
    static String factoryFuelLabel(Context c){int f=factoryFuel(c);return f>=2?"Benzina + "+Fuel.NAMES[f]:Fuel.NAMES[f];}
    static String parameterKey(String name,String details,int fuel){return "tank:"+name+":"+details+":"+fuel;}
    static String fuelKey(Context c,int fuel){return parameterKey(carModel(c),carDetails(c),fuel);}
    static boolean scopedConsumption(Context c){return vp(c).getBoolean("cons_profiles_v1",false);}
    static double rawConsumptionFor(Context c,int fuel){
        SharedPreferences p=vp(c);String key="cons:"+fuelKey(c,fuel);
        double n=p.contains(key)?p.getFloat(key,0):!scopedConsumption(c)&&fuel==fuel(c)?p.getFloat("cons",carModel(c).isEmpty()?5.5f:0):0;
        return Double.isFinite(n)&&n>0&&n<=50?n:0;
    }
    static double consumptionFor(Context c,int fuel){
        return ConsumptionPlan.effective(carModel(c),carDetails(c),fuel,rawConsumptionFor(c,fuel),consumptionSourceFor(c,fuel));
    }
    static String consumptionDescription(Context c,int fuel){
        String source=consumptionSourceFor(c,fuel);double raw=rawConsumptionFor(c,fuel);
        if(ConsumptionPlan.catalog(source)&&raw>0){
            String unit=fuel==3?" kg/100 km":" L/100 km";
            return ConsumptionPlan.explanation(carModel(c),carDetails(c),fuel,raw)+" · Catalogo "+Fuel.n1(raw)+unit;
        }
        return source;
    }
    static void setFuel(Context c,int v){
        if(v<0||v>3)return;
        synchronized(Garage.class){
            SharedPreferences p=vp(c);int previous=fuel(c);if(v==previous)return;
            SharedPreferences.Editor e=p.edit();String old=fuelKey(c,previous),next=fuelKey(c,v);
            if(!scopedConsumption(c)&&p.contains("cons")&&!p.contains("cons:"+old)){
                double prior=rawConsumptionFor(c,previous);
                if(prior>0)e.putFloat("cons:"+old,(float)prior).putString("cons_source:"+old,p.getString("carSource","Valore precedente · da verificare"));
            }
            double n=rawConsumptionFor(c,v);
            e.putBoolean("cons_profiles_v1",true).putInt("factory_fuel_v1",factoryFuel(c)).putInt("fuel",v);
            if(n>0)e.putFloat("cons",(float)n).putString("carSource",p.getString("cons_source:"+next,"Manuale"));
            else e.remove("cons").putString("carSource","Consumo da configurare");
            e.commit();
        }
    }

    static int mode(Context c) {
        int value=vp(c).getInt("comparison_mode",Fuel.AUTO);
        return value>=0&&value<=Fuel.AUTO?value:Fuel.AUTO;
    }

    static void setMode(Context c, int v) {
        vp(c).edit().putInt("comparison_mode",Math.max(0,Math.min(Fuel.AUTO,v))).apply();
    }

    static boolean setupDone(Context c) {
        return sp(c).getBoolean("setup", false);
    }

    static void setSetupDone(Context c, boolean v) {
        sp(c).edit().putBoolean("setup", v).apply();
    }

    /** Spesa media per un pieno, in euro, scritta a mano. */
    static double manualEuros(Context c) {
        return vp(c).getFloat("euros", 40f);
    }

    static void setManualEuros(Context c, double v) {
        vp(c).edit().putFloat("euros", (float) v).apply();
    }

    static boolean saveVehicle(Context c,String name,String details,int fuel,double consumption,String source){return saveVehicle(c,name,details,fuel,consumption,source,false);}
    static boolean saveVehicle(Context c,String name,String details,int fuel,double consumption,String source,boolean add) {
        if(name==null||name.trim().isEmpty()||details==null||source==null||fuel<0||fuel>3||!Garage.validConsumption(consumption,source))return false;
        if(add&&!carModel(c).isEmpty())return Garage.create(c,name,details,fuel,consumption,source);
        String key=parameterKey(name.trim(),details,fuel);
        SharedPreferences.Editor edit=vp(c).edit().putString("car",name.trim()).putString("carDetails",details).putInt("fuel",fuel).putInt("factory_fuel_v1",declaredFuel(name,fuel)).putString("carSource",source).putBoolean("cons_profiles_v1",true).putString("cons_source:"+key,source);
        if(consumption>0)edit.putFloat("cons",(float)consumption).putFloat("cons:"+key,(float)consumption);else edit.remove("cons").remove("cons:"+key);
        return edit.commit();
    }
    static int tripReserve(Context c){return TripLogic.reservePercent(sp(c).getInt("trip_reserve",15));}
    static void setTripReserve(Context c,int n){sp(c).edit().putInt("trip_reserve",TripLogic.reservePercent(n)).apply();}
    private static String aciKey(Context c){return fuelKey(c,factoryFuel(c));}
    static double aciRate(Context c){return vp(c).getFloat("aci_rate:"+aciKey(c),0);}
    static double aciReference(Context c){return vp(c).getFloat("aci_ref:"+aciKey(c),0);}
    static String aciReferenceName(Context c){return vp(c).getString("aci_ref_name:"+aciKey(c),"");}
    static void setAciReference(Context c,double rate,String name){vp(c).edit().putFloat("aci_ref:"+aciKey(c),(float)rate).putString("aci_ref_name:"+aciKey(c),name).apply();}
    static int aciYear(Context c){return vp(c).getInt("aci_year:"+aciKey(c),0);}
    static void setAciRate(Context c,double rate){vp(c).edit().putFloat("aci_rate:"+aciKey(c),(float)rate).putInt("aci_year:"+aciKey(c),java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)).apply();}
    private static String tankKey(Context c){return fuelKey(c,fuel(c));}
    static double tankCapacity(Context c){return tankCapacityFor(c,fuel(c));}
    static double tankCapacityFor(Context c,int fuel){double n=vp(c).getFloat(fuelKey(c,fuel),0);return Double.isFinite(n)&&n>0&&n<=250?n:0;}
    static void suggestTank(Context c,int fuel,double n){if(tankCapacityFor(c,fuel)<=0&&Double.isFinite(n)&&n>0&&n<=250){if(fuel==fuel(c))setTankCapacity(c,n);else vp(c).edit().putFloat(fuelKey(c,fuel),(float)n).apply();}}
    static void setTankCapacity(Context c,double n){
        if(Double.isFinite(n)&&n>=0&&n<=250){
            SharedPreferences.Editor e=vp(c).edit().putFloat(tankKey(c),(float)n);
            if(Math.abs(tankCapacity(c)-n)>.01)e.remove("range:"+tankKey(c)).remove("tank_reviewed:"+tankKey(c));
            e.apply();
        }
    }
    static boolean tankReviewed(Context c){return vp(c).getBoolean("tank_reviewed:"+tankKey(c),false);}
    static void confirmTankCapacity(Context c,double n){
        if(Double.isFinite(n)&&n>0&&n<=250){setTankCapacity(c,n);vp(c).edit().putBoolean("tank_reviewed:"+tankKey(c),true).apply();}
    }
    static String fillKey(Context c){return "fill:"+tankKey(c);}
    static int fillLevel(Context c){return fillLevelFor(c,fuel(c));}
    static int fillLevelFor(Context c,int fuel){int n=vp(c).getInt("fill:"+fuelKey(c,fuel),-1);return n>=0&&n<=100?n:-1;}
    static void setFillLevel(Context c,int level){if(level< -1||level>100)return;vp(c).edit().putInt(fillKey(c),level).remove("range:"+tankKey(c)).remove("obd_level_at:"+tankKey(c)).apply();FuelWidgets.redraw(c);}
    static int manualRange(Context c){return manualRangeFor(c,fuel(c));}
    static int manualRangeFor(Context c,int fuel){return vp(c).getInt("range:"+fuelKey(c,fuel),-1);}
    static void setFillLevelFor(Context c,int fuel,int level){if(!supportsFuel(c,fuel)||level<0||level>100)return;String key=fuelKey(c,fuel);vp(c).edit().putInt("fill:"+key,level).remove("range:"+key).apply();FuelWidgets.redraw(c);}
    static boolean tankReviewedFor(Context c,int fuel){return vp(c).getBoolean("tank_reviewed:"+fuelKey(c,fuel),false);}
    static boolean consumptionCheckedFor(Context c,int fuel){return vp(c).getBoolean("cons_checked:"+fuelKey(c,fuel),false);}
    static String consumptionSourceFor(Context c,int fuel){return vp(c).getString("cons_source:"+fuelKey(c,fuel),fuel==fuel(c)?carSource(c):"");}
    static void setManualRange(Context c,int km){if(km<0)vp(c).edit().remove("range:"+tankKey(c)).apply();else vp(c).edit().putInt("range:"+tankKey(c),km).apply();FuelWidgets.redraw(c);}
    static void noteObdLevel(Context c,int fuel,int level,long at){
        if(supportedFuels(c).length!=1||fuel>1||level!=fillLevelFor(c,fuel)||at<=0)return;
        String key=fuelKey(c,fuel);SharedPreferences p=vp(c);
        long old=p.getLong("obd_level_at:"+key,0);
        if(at-old>=15000L||old>at||p.getInt("obd_level_value:"+key,-1)!=level)
            p.edit().putLong("obd_level_at:"+key,at).putInt("obd_level_value:"+key,level).apply();
    }
    static void noteObdAverage(Context c,int fuel,double average,long at){
        if(supportedFuels(c).length!=1||!supportsFuel(c,fuel)||fuel>1||!Double.isFinite(average)||average<1||average>50||at<=0)return;
        String key=fuelKey(c,fuel);SharedPreferences p=vp(c);
        long old=p.getLong("obd_cons_at:"+key,0);
        if(at-old<30000L&&old<=at)return;
        p.edit().putFloat("obd_cons:"+key,(float)average).putLong("obd_cons_at:"+key,at).apply();
        FuelWidgets.redraw(c);
    }
    static double obdAverageFor(Context c,int fuel){
        if(supportedFuels(c).length!=1||!supportsFuel(c,fuel)||fuel>1)return 0;
        String key=fuelKey(c,fuel);SharedPreferences p=vp(c);
        long at=p.getLong("obd_cons_at:"+key,0),age=System.currentTimeMillis()-at;
        double v=p.getFloat("obd_cons:"+key,0);
        return at>0&&age>=0&&age<=86400000L&&Double.isFinite(v)&&v>=1&&v<=50?v:0;
    }
    static boolean obdLevelRecent(Context c,int fuel){
        if(supportedFuels(c).length!=1||!supportsFuel(c,fuel)||fuel>1)return false;
        String key=fuelKey(c,fuel);SharedPreferences p=vp(c);
        long at=p.getLong("obd_level_at:"+key,0),age=System.currentTimeMillis()-at;
        return at>0&&age>=0&&age<=60000L&&p.getInt("obd_level_value:"+key,-2)==fillLevelFor(c,fuel);
    }
    private static String tripAverageKey="";
    private static long tripAverageStamp,tripAverageSize,tripAverageChecked;
    private static double tripAverageValue;
    private static synchronized double tripAverageFor(Context c,int fuel){
        if(supportedFuels(c).length!=1||fuel>1||!supportsFuel(c,fuel))return 0;
        java.io.File dir=new java.io.File(c.getFilesDir(),"obd_trips/"+Garage.active(c));
        java.io.File history=new java.io.File(dir,"trips.csv");if(!history.isFile())return 0;
        String key=dir.getAbsolutePath()+"|"+fuel;long stamp=history.lastModified(),size=history.length(),now=System.currentTimeMillis();
        if(!key.equals(tripAverageKey)||stamp!=tripAverageStamp||size!=tripAverageSize||now-tripAverageChecked>3600000L||now<tripAverageChecked){
            double value=Double.NaN;try{value=new TripRecorder(dir).recentMeasuredAverage(now,fuel);}catch(java.io.IOException ignored){}
            tripAverageKey=key;tripAverageStamp=stamp;tripAverageSize=size;tripAverageChecked=now;
            tripAverageValue=Double.isFinite(value)&&value>=1&&value<=50?value:0;
        }
        return tripAverageValue;
    }
    static double rangeConsumptionFor(Context c,int fuel){double v=obdAverageFor(c,fuel);if(v>0)return v;v=tripAverageFor(c,fuel);return v>0?v:consumptionFor(c,fuel);}
    static String rangeSource(Context c,int fuel){
        if(manualRangeFor(c,fuel)>=0)return "Autonomia inserita manualmente";
        boolean live=obdLevelRecent(c,fuel),measured=obdAverageFor(c,fuel)>0;
        return (live?"Livello OBD recente":"Livello salvato")+(measured?" · media portata OBD recente":tripAverageFor(c,fuel)>0?" · media viaggi OBD misurati":" · consumo configurato");
    }
    static int rangeKm(Context c){return rangeFor(c,fuel(c));}
    static int rangeFor(Context c,int fuel){int manual=manualRangeFor(c,fuel);return manual>=0?manual:Fuel.rangeKm(tankCapacityFor(c,fuel),fillLevelFor(c,fuel),rangeConsumptionFor(c,fuel));}
    static int combinedRange(Context c){int total=0;boolean any=false;for(int f:supportedFuels(c)){int n=rangeFor(c,f);if(n>=0){total+=n;any=true;}}return any?total:-1;}
    static boolean completeRange(Context c){for(int f:supportedFuels(c))if(rangeFor(c,f)<0)return false;return true;}
    static List<Fuel.Option> homeOptions(Context c,Fuel.Dataset data,int fuel,int mode,double qty,double consumption){
        int[] fuels=supportedFuels(c);if(fuels.length!=2)return Fuel.options(data,fuel,mode,qty,consumption);
        int other=fuels[0]==fuel?fuels[1]:fuels[0];
        double[] stats=Fuel.zoneStats(data,other,Fuel.AUTO);
        double otherPrice=stats[2]>0?stats[0]:Double.NaN;
        return Fuel.bifuelOptions(data,fuel,mode,qty,consumption,rangeFor(c,fuel),rangeFor(c,other),consumptionFor(c,other),otherPrice);
    }
    static String carModel(Context c) {
        return vp(c).getString("car", "");
    }

    static void setCarModel(Context c, String v) {
        vp(c).edit().putString("car", v).apply();
    }

    static int carColor(Context c) { return vp(c).getInt("color:"+carModel(c),0); }
    static void setCarColor(Context c,int n) { vp(c).edit().putInt("color:"+carModel(c),n).apply(); }
    static String carDetails(Context c) { return vp(c).getString("carDetails", ""); }
    static void setCarDetails(Context c, String v) { vp(c).edit().putString("carDetails", v).apply(); }
    static String carSource(Context c) { return scopedConsumption(c)?vp(c).getString("cons_source:"+tankKey(c),"Consumo da configurare"):vp(c).getString("carSource", "Manuale"); }
    static void setCarSource(Context c,String v){vp(c).edit().putString("carSource",v).putString("cons_source:"+tankKey(c),v).apply();}
    static boolean auto(Context c) {
        return vp(c).getBoolean("auto", true);
    }

    static void setAuto(Context c, boolean v) {
        vp(c).edit().putBoolean("auto", v).apply();
    }

    static boolean consumptionChecked(Context c){return vp(c).getBoolean("cons_checked:"+tankKey(c),false);}
    static void suggestConsumption(Context c,int fuel,double n,String source){
        if(!Double.isFinite(n)||n<=0||n>50||consumptionFor(c,fuel)>0)return;
        String key=fuelKey(c,fuel);SharedPreferences.Editor e=vp(c).edit().putFloat("cons:"+key,(float)n).putString("cons_source:"+key,source).putBoolean("cons_checked:"+key,true);
        if(fuel==fuel(c))e.putFloat("cons",(float)n).putString("carSource",source).putBoolean("cons_profiles_v1",true);e.apply();
    }
    static synchronized boolean applyMeasured(Context c,String id,String model,String details,int fuel,History.Consumption expected,boolean dual){
        synchronized(Garage.class){
            if(!id.equals(Garage.active(c))||!model.equals(carModel(c))||!details.equals(carDetails(c))||!supportsFuel(c,fuel)||(supportedFuels(c).length>1)!=dual)return false;
            List<History.Entry> entries=history(vp(c));
            History.Consumption current=dual?History.measuredDual(entries,fuel):History.measured(entries,fuel);
            if(current.intervals==0||current.intervals!=expected.intervals||current.km!=expected.km||Math.abs(current.quantity-expected.quantity)>1e-8||Math.abs(current.cost-expected.cost)>1e-8||!ConsumptionPlan.valid(current.average()))return false;
            String key=fuelKey(c,fuel),source="Misurato pieno-pieno · "+current.km+" km"+(dual?" per alimentazione":"");
            SharedPreferences p=vp(c);SharedPreferences.Editor edit=p.edit();
            if(!scopedConsumption(c)&&p.contains("cons")&&fuel(c)!=fuel){
                String old=fuelKey(c,fuel(c));double raw=rawConsumptionFor(c,fuel(c));
                if(raw>0&&!p.contains("cons:"+old))edit.putFloat("cons:"+old,(float)raw).putString("cons_source:"+old,p.getString("carSource","Manuale"));
            }
            edit.putBoolean("cons_profiles_v1",true).putFloat("cons:"+key,(float)current.average()).putString("cons_source:"+key,source).putBoolean("cons_checked:"+key,true);
            if(fuel==fuel(c))edit.putFloat("cons",(float)current.average()).putString("carSource",source);
            return edit.commit();
        }
    }
    static void setOfficialConsumption(Context c,double n,String source){setConsumption(c,n);setCarSource(c,source);}
    static double consumption(Context c) {
        return consumptionFor(c,fuel(c));
    }

    static void setConsumption(Context c, double v) {
        if(Double.isFinite(v)&&v>0&&v<=50)vp(c).edit().putFloat("cons",(float)v).putBoolean("cons_profiles_v1",true).putFloat("cons:"+tankKey(c),(float)v).putString("cons_source:"+tankKey(c),"Manuale").putBoolean("cons_checked:"+tankKey(c),true).putString("carSource","Manuale").apply();
    }

    static double detourWeight(Context c){
        float v=sp(c).getFloat("comparison_detour_weight",(float)Fuel.DEFAULT_DETOUR_WEIGHT);
        return Float.isFinite(v)&&v>=0&&v<=.5?Math.round(v*100.0)/100.0:Fuel.DEFAULT_DETOUR_WEIGHT;
    }
    static void setDetourWeight(Context c,double value){
        if(Double.isFinite(value)&&value>=0&&value<=.5)sp(c).edit().putFloat("comparison_detour_weight",(float)value).apply();
    }
    static boolean dynamicSaving(Context c){
        return sp(c).getBoolean("dynamic_saving",true);
    }
    static void setDynamicSaving(Context c,boolean value){
        sp(c).edit().putBoolean("dynamic_saving",value).apply();
    }
    static double minSaving(Context c) {
        return dynamicSaving(c)?Fuel.dynamicThreshold(budget(c)):manualSaving(c);
    }
    static double manualSaving(Context c){
        return sp(c).getFloat("comparison_min_saving", .25f);
    }

    static void setMinSaving(Context c, double v) {
        sp(c).edit().putFloat("comparison_min_saving", (float) v).apply();
    }

    static long lastCheck(Context c) {
        return sp(c).getLong("lastcheck", 0L);
    }

    static void setLastCheck(Context c, long v) {
        sp(c).edit().putLong("lastcheck", v).apply();
    }

    // ---------- Registro rifornimenti ----------

    static List<Double> log(Context c) {return log(vp(c));}
    private static List<Double> log(SharedPreferences store) {
        List<Double> out = new ArrayList<Double>();
        String s = store.getString("elog", "");
        if (s.length() == 0) return out;
        for (String part : s.split(",")) {
            try {
                double n=Double.parseDouble(part);
                if(History.valid(n))out.add(n);
            } catch (NumberFormatException ignored) {
            }
        }
        return out;
    }

    static synchronized List<History.Entry> history(Context c) {
        return history(vp(c));
    }
    private static List<History.Entry> history(SharedPreferences store){
        if(store.contains("history_v1"))return History.decode(store.getString("history_v1",""));
        List<History.Entry> entries=History.migrate(log(store));
        store.edit().putString("history_v1",History.encode(entries)).apply();
        return entries;
    }

    static synchronized void addLog(Context c, double euros) {
        if(!History.valid(euros))return;
        SharedPreferences store=vp(c);
        List<History.Entry> entries=history(store);
        entries.add(new History.Entry(System.currentTimeMillis(),euros,Math.max(0,Math.min(3,store.getInt("fuel",0)))));
        List<Double> l=log(store);l.add(euros);
        while(l.size()>KEEP)l.remove(0);
        store.edit().putString("elog",encodeLog(l)).putString("history_v1",History.encode(entries)).apply();FuelWidgets.redraw(c);
    }

    static synchronized boolean recordRefuel(Context c,String vehicle,History.Entry entry){
        if(!vehicle.equals(Garage.active(c))||!supportsFuel(c,entry.fuel)||!History.validEntry(entry))return false;
        SharedPreferences store=vp(c);List<History.Entry> entries=history(store);entries.add(entry);
        List<Double> l=log(store);l.add(entry.euros);while(l.size()>KEEP)l.remove(0);
        String key=fuelKey(c,entry.fuel);
        SharedPreferences.Editor edit=store.edit().putString("elog",encodeLog(l)).putString("history_v1",History.encode(entries));
        // A historic receipt must not overwrite the current gauge. Today is explicit in the form.
        java.util.Calendar now=java.util.Calendar.getInstance(),date=java.util.Calendar.getInstance();date.setTimeInMillis(entry.time);
        if(now.get(java.util.Calendar.YEAR)==date.get(java.util.Calendar.YEAR)&&now.get(java.util.Calendar.DAY_OF_YEAR)==date.get(java.util.Calendar.DAY_OF_YEAR))edit.putInt("fill:"+key,entry.full?100:-1).remove("range:"+key);
        boolean ok=edit.commit();if(ok)FuelWidgets.redraw(c);return ok;
    }
    static synchronized boolean changeHistory(Context c,String vehicle,int index,History.Entry old,History.Entry replacement){
        if(!vehicle.equals(Garage.active(c))||(replacement!=null&&!History.validEntry(replacement)))return false;
        SharedPreferences store=vp(c);List<History.Entry> entries=history(store);
        if(index<0||index>=entries.size()||!History.encode(java.util.Collections.singletonList(old)).equals(History.encode(java.util.Collections.singletonList(entries.get(index)))))return false;
        if(replacement==null)entries.remove(index);else entries.set(index,replacement);
        List<Double> l=new ArrayList<Double>();for(int i=Math.max(0,entries.size()-KEEP);i<entries.size();i++)l.add(entries.get(i).euros);
        boolean ok=store.edit().putString("elog",encodeLog(l)).putString("history_v1",History.encode(entries)).commit();if(ok)FuelWidgets.redraw(c);return ok;
    }
    static synchronized void clearLog(Context c) {
        vp(c).edit().remove("elog").putString("history_v1","").apply();FuelWidgets.redraw(c);
    }

    private static String encodeLog(List<Double> l) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < l.size(); i++) {
            if (i > 0) b.append(',');
            b.append(l.get(i).doubleValue());
        }
        return b.toString();
    }

    /** True se la media viene dagli ultimi rifornimenti registrati. */
    static boolean usingAuto(Context c) {
        return auto(c) && log(c).size() >= AUTO_AFTER;
    }

    /** Euro usati nei calcoli: manuale, poi dopo 10 rifornimenti la media degli ultimi 10. */
    static double budget(Context c) {
        SharedPreferences store=vp(c);List<Double> l=log(store);
        if(store.getBoolean("auto",true)&&l.size()>=AUTO_AFTER){
            double sum = 0;
            for (int i = l.size() - AUTO_AFTER; i < l.size(); i++) sum += l.get(i);
            return sum / AUTO_AFTER;
        }
        return store.getFloat("euros",40f);
    }

    static String budgetSource(Context c) {
        int n = log(c).size();
        if (usingAuto(c)) return "media degli ultimi " + AUTO_AFTER + " pieni";
        if (!auto(c)) return "impostata da te";
        return "impostata da te · registrati " + n + "/" + AUTO_AFTER;
    }
}

