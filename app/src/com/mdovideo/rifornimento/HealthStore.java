package com.mdovideo.rifornimento;

import android.content.*;
import org.json.*;
import java.util.*;

/** Private per-vehicle bounded event log. Repeated observations only update the most recent event. */
final class HealthStore {
    static final long COOLDOWN=6L*60*60*1000;
    private static final int LIMIT=100;
    static SharedPreferences prefs(Context c,String id){return c.getSharedPreferences("obd_health_"+id,Context.MODE_PRIVATE);}
    static boolean enabled(Context c,String id){return prefs(c,id).getBoolean("enabled",true);}
    static boolean notifications(Context c,String id){return prefs(c,id).getBoolean("notifications",true);}
    static List<JSONObject> events(Context c,String id){
        List<JSONObject> list=new ArrayList<>();
        try{JSONArray a=new JSONArray(prefs(c,id).getString("events","[]"));for(int i=0;i<a.length();i++){JSONObject e=a.optJSONObject(i);if(e!=null)list.add(e);}}catch(JSONException ignored){}
        return list;
    }
    static synchronized boolean record(Context c,String id,HealthRules.Observation observation,long wall){
        if(!enabled(c,id)||!Garage.ids(c).contains(id))return false;
        List<JSONObject> list=events(c,id);
        try{
            for(JSONObject old:list)if(observation.code.equals(old.optString("code"))){
                long last=old.optLong("notified",0);
                if(wall>=last&&wall-last<COOLDOWN){
                    // Throttle disk writes as well as notifications. Keep one card within the cooldown.
                    if(wall-old.optLong("last",0)>=60000){old.put("last",wall).put("evidence",observation.evidence).put("count",old.optInt("count",1)+1);save(c,id,list);}
                    return false;
                }break;
            }
            JSONObject e=new JSONObject().put("code",observation.code).put("title",observation.title).put("evidence",observation.evidence)
                .put("first",wall).put("last",wall).put("notified",wall).put("count",1).put("read",false);
            list.add(0,e);save(c,id,list);return true;
        }catch(JSONException ex){return false;}
    }
    static synchronized void read(Context c,String id,long first,String code){
        List<JSONObject> list=events(c,id);
        for(JSONObject e:list)if(e.optLong("first")==first&&e.optString("code").equals(code))try{e.put("read",true);}catch(JSONException ignored){}
        save(c,id,list);
    }
    private static void save(Context c,String id,List<JSONObject> list){
        JSONArray a=new JSONArray();for(int i=0;i<Math.min(LIMIT,list.size());i++)a.put(list.get(i));prefs(c,id).edit().putString("events",a.toString()).apply();
    }
    static synchronized void clear(Context c,String id){prefs(c,id).edit().remove("events").apply();}
    static String report(Context c,String id){
        StringBuilder s=new StringBuilder("Osservazioni OBD di un veicolo (dati tecnici senza identificativi). Le soglie sono indicative, non specifiche del costruttore. Non sono stati letti codici DTC.\n");
        List<JSONObject> list=events(c,id);int k=0;
        for(JSONObject e:list){if(k++>=12)break;s.append("- ").append(e.optString("title")).append(": ").append(e.optString("evidence")).append(" (registrazioni: ").append(e.optInt("count",1)).append(")\n");}
        return s.toString();
    }
}
