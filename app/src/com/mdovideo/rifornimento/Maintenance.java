package com.mdovideo.rifornimento;
import android.content.Context;
import android.content.SharedPreferences;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;
/** User-entered maintenance only; no inferred factory service intervals. */
final class Maintenance {
    static final String LOG="maintenance_log_v1", PLAN="maintenance_plan_v1:";
    static final String[] LABELS={"Tagliando","Olio e filtri","Pneumatici","Freni","Altro"};
    static final int LIMIT=500;
    static final long MAX_CENTS=10000000;
    static final class Entry {
        final int kind,km; final String date; final long cents;
        Entry(int kind,String date,int km,long cents){this.kind=kind;this.date=date;this.km=km;this.cents=cents;}
    }
    static final class Plan {
        final String date;final int km;
        Plan(String date,int km){this.date=date;this.km=km;}
        boolean empty(){return date.isEmpty()&&km<0;}
    }
    static boolean kind(int k){return k>=0&&k<LABELS.length;}
    static boolean km(int k){return k>=-1&&k<=VehicleCare.MAX_KM;}
    static boolean valid(Entry e){return e!=null&&kind(e.kind)&&km(e.km)&&VehicleCare.validDate(e.date)&&!e.date.isEmpty()&&e.cents>=-1&&e.cents<=MAX_CENTS;}
    static String encode(List<Entry> records){
        StringBuilder out=new StringBuilder();
        for(Entry e:records){if(out.length()>0)out.append(';');out.append(e.kind).append(',').append(e.date).append(',').append(e.km).append(',').append(e.cents);}
        return out.toString();
    }
    static List<Entry> decode(String raw){
        ArrayList<Entry> out=new ArrayList<>();
        if(raw==null||raw.length()>40000||raw.isEmpty())return out;
        for(String row:raw.split(";",-1))try{
            String[] p=row.split(",",-1);if(p.length!=4)continue;
            Entry e=new Entry(Integer.parseInt(p[0]),p[1],Integer.parseInt(p[2]),Long.parseLong(p[3]));
            if(valid(e)&&out.size()<LIMIT)out.add(e);
        }catch(RuntimeException ignored){}
        return out;
    }
    static boolean validLog(String raw){return raw!=null&&raw.equals(encode(decode(raw)));}
    static List<Entry> entries(Context c,String id){return decode(Garage.profile(c,id).getString(LOG,""));}
    static boolean save(Context c,String id,int index,Entry e,Entry expected){
        synchronized(Garage.class){
            if(!Garage.ids(c).contains(id)||!valid(e)||LocalDate.parse(e.date).isAfter(LocalDate.now()))return false;
            SharedPreferences p=Garage.profile(c,id);List<Entry> rows=decode(p.getString(LOG,""));
            if(index==-1){if(rows.size()>=LIMIT)return false;rows.add(e);}
            else{if(index<0||index>=rows.size()||!same(rows.get(index),expected))return false;rows.set(index,e);}
            return p.edit().putString(LOG,encode(rows)).commit();
        }
    }
    static boolean same(Entry a,Entry b){return a!=null&&b!=null&&a.kind==b.kind&&a.km==b.km&&a.cents==b.cents&&a.date.equals(b.date);}
    static boolean remove(Context c,String id,int index,Entry expected){
        synchronized(Garage.class){
            if(!Garage.ids(c).contains(id))return false;
            SharedPreferences p=Garage.profile(c,id);List<Entry> rows=decode(p.getString(LOG,""));
            if(index<0||index>=rows.size()||!same(rows.get(index),expected))return false;
            rows.remove(index);return p.edit().putString(LOG,encode(rows)).commit();
        }
    }
    static long total(List<Entry> rows,String from,String through){
        long sum=0;for(Entry e:rows)if(e.cents>=0&&e.date.compareTo(from)>=0&&e.date.compareTo(through)<=0)sum+=e.cents;return sum;
    }
    static boolean planKey(String key){for(int i=0;i<LABELS.length;i++)if((PLAN+i).equals(key))return true;return false;}
    static Plan decodePlan(String raw){
        if(raw==null||raw.length()>32)return null;
        try{String[] p=raw.split(",",-1);if(p.length!=2||!VehicleCare.validDate(p[0]))return null;int k=Integer.parseInt(p[1]);return km(k)?new Plan(p[0],k):null;}catch(RuntimeException e){return null;}
    }
    static boolean validPlan(String raw){Plan p=decodePlan(raw);return p!=null&&raw.equals(p.date+","+p.km);}
    static Plan plan(Context c,String id,int kind){Plan p=decodePlan(Garage.profile(c,id).getString(PLAN+kind,",-1"));return p==null?new Plan("",-1):p;}
    static boolean setPlan(Context c,String id,int kind,Plan p){
        synchronized(Garage.class){
            if(!Garage.ids(c).contains(id)||!kind(kind)||p==null||!VehicleCare.validDate(p.date)||!km(p.km))return false;
            return Garage.profile(c,id).edit().putString(PLAN+kind,p.date+","+p.km).commit();
        }
    }
    // 0=not set, 1=scheduled, 2=soon, 3=due, 4=unknown odometer.
    static int status(Plan p,LocalDate now,int odometer){
        if(p.empty())return 0;
        long days=p.date.isEmpty()?Long.MAX_VALUE:ChronoUnit.DAYS.between(now,LocalDate.parse(p.date));
        long remaining=p.km<0||odometer<0?Long.MAX_VALUE:(long)p.km-odometer;
        if(days<=0||remaining<=0)return 3;
        if(days<=30||remaining<=1000)return 2;
        if(p.km>=0&&odometer<0)return 4;
        return 1;
    }
    static int alerts(Context c,String id,LocalDate now){
        int n=0,km=VehicleCare.odometer(c,id);for(int i=0;i<LABELS.length;i++){int s=status(plan(c,id,i),now,km);if(s==2||s==3)n++;}return n;
    }
}
