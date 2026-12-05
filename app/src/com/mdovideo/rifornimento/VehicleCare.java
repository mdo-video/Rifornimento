package com.mdovideo.rifornimento;
import android.content.Context;
import android.content.SharedPreferences;
import java.time.LocalDate;
import java.util.*;

final class VehicleCare {
    static final int MAX_KM=3000000,LIMIT=365;
    static final String LOG="care_odometer_v1";
    static final String[] DUE={"bollo","assicurazione","revisione"};
    static final String[] LABELS={"Bollo","Assicurazione","Revisione"};
    static final class Reading {
        final long time;final int km;
        Reading(long t,int k){time=t;km=k;}
    }
    static List<Reading> decode(String raw){
        ArrayList<Reading> out=new ArrayList<Reading>();
        if(raw==null||raw.length()>16000)return out;
        for(String item:raw.split(";")){
            try{
                String[] a=item.split(":",-1);if(a.length!=2)continue;
                long t=Long.parseLong(a[0]);int km=Integer.parseInt(a[1]);
                if(t<=0||km<0||km>MAX_KM)continue;
                if(!out.isEmpty()&&(t<out.get(out.size()-1).time||km<out.get(out.size()-1).km))continue;
                out.add(new Reading(t,km));if(out.size()>LIMIT)out.remove(0);
            }catch(RuntimeException ignored){}
        }
        return out;
    }
    static String encode(List<Reading> entries){
        StringBuilder b=new StringBuilder();for(int i=Math.max(0,entries.size()-LIMIT);i<entries.size();i++){
            Reading r=entries.get(i);if(b.length()>0)b.append(';');b.append(r.time).append(':').append(r.km);
        }return b.toString();
    }
    static boolean validLog(String raw){return raw!=null&&raw.equals(encode(decode(raw)));}
    static List<Reading> readings(Context c,String id){return decode(Garage.profile(c,id).getString(LOG,""));}
    static int odometer(Context c,String id){List<Reading> r=readings(c,id);return r.isEmpty()?-1:r.get(r.size()-1).km;}
    static boolean record(Context c,String id,int km,long now){
        synchronized(Garage.class){
            if(!Garage.ids(c).contains(id)||km<0||km>MAX_KM||now<=0)return false;
            SharedPreferences p=Garage.profile(c,id);List<Reading> r=decode(p.getString(LOG,""));
            if(!r.isEmpty()){Reading last=r.get(r.size()-1);if(km<last.km||now<last.time)return false;if(km==last.km)return true;}
            r.add(new Reading(now,km));return p.edit().putString(LOG,encode(r)).commit();
        }
    }
    static boolean undo(Context c,String id){
        synchronized(Garage.class){
            if(!Garage.ids(c).contains(id))return false;
            SharedPreferences p=Garage.profile(c,id);List<Reading> r=decode(p.getString(LOG,""));if(r.isEmpty())return false;
            r.remove(r.size()-1);return p.edit().putString(LOG,encode(r)).commit();
        }
    }
    static boolean dueKey(String key){for(String k:DUE)if(("care_due_"+k).equals(key))return true;return false;}
    static boolean validDate(String s){
        if(s==null)return false;if(s.isEmpty())return true;
        try{LocalDate d=LocalDate.parse(s);return s.equals(d.toString())&&d.getYear()>=1900&&d.getYear()<=2200;}catch(Exception e){return false;}
    }
    static String due(Context c,String id,String kind){String s=Garage.profile(c,id).getString("care_due_"+kind,"");return validDate(s)?s:"";}
    static boolean setDue(Context c,String id,String kind,String date){
        synchronized(Garage.class){
            String key="care_due_"+kind;if(!Garage.ids(c).contains(id)||!dueKey(key)||!validDate(date))return false;
            return Garage.profile(c,id).edit().putString(key,date).commit();
        }
    }
}
