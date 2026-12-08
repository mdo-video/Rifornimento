package com.mdovideo.rifornimento;
import android.content.Context;
import android.content.SharedPreferences;
import java.time.LocalDate;
import java.util.*;
final class ProfessionalStore{
    static List<CostLedger.Cost> costs(Context c,String id){return CostLedger.costs(Garage.profile(c,id).getString(CostLedger.COSTS,""));}
    static List<CostLedger.Trip> trips(Context c,String id){return CostLedger.trips(Garage.profile(c,id).getString(CostLedger.TRIPS,""));}
    static boolean cost(Context c,String id,int index,CostLedger.Cost old,CostLedger.Cost next){
        synchronized(Garage.class){
            if(!Garage.ids(c).contains(id)||next!=null&&(!CostLedger.valid(next)||LocalDate.parse(next.date).isAfter(LocalDate.now())))return false;
            SharedPreferences p=Garage.profile(c,id);List<CostLedger.Cost> rows=costs(c,id);
            if(index<0){if(next==null||rows.size()>=CostLedger.LIMIT)return false;rows.add(next);}
            else{if(old==null||index>=rows.size()||!CostLedger.encodeCosts(Collections.singletonList(old)).equals(CostLedger.encodeCosts(Collections.singletonList(rows.get(index)))))return false;if(next==null)rows.remove(index);else rows.set(index,next);}
            String encoded=CostLedger.encodeCosts(rows);return encoded.length()<=512*1024&&p.edit().putString(CostLedger.COSTS,encoded).commit();
        }
    }
    static boolean trip(Context c,String id,int index,CostLedger.Trip old,CostLedger.Trip next){
        synchronized(Garage.class){
            if(!Garage.ids(c).contains(id)||next!=null&&(!CostLedger.valid(next)||LocalDate.parse(next.date).isAfter(LocalDate.now())))return false;
            SharedPreferences p=Garage.profile(c,id);List<CostLedger.Trip> rows=trips(c,id);
            if(index<0){if(next==null||rows.size()>=CostLedger.LIMIT)return false;rows.add(next);}
            else{if(old==null||index>=rows.size()||!CostLedger.encodeTrips(Collections.singletonList(old)).equals(CostLedger.encodeTrips(Collections.singletonList(rows.get(index)))))return false;if(next==null)rows.remove(index);else rows.set(index,next);}
            String encoded=CostLedger.encodeTrips(rows);return encoded.length()<=512*1024&&p.edit().putString(CostLedger.TRIPS,encoded).commit();
        }
    }
}
