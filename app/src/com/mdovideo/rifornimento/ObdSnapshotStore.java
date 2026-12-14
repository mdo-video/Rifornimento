package com.mdovideo.rifornimento;
import android.content.*;
import android.os.SystemClock;
import java.util.*;
/** Local per-vehicle last OBD session, separate from fuel and maintenance settings. */
final class ObdSnapshotStore {
    private static final String FILE="obd_last_snapshot_v1";
    private static SharedPreferences prefs(Context c){return c.getSharedPreferences(FILE,Context.MODE_PRIVATE);}
    private static String identity(Context c,String id){
        SharedPreferences p=Garage.profile(c,id);
        return p.getString("car","")+"\n"+p.getString("carDetails","");
    }
    static ObdSnapshot read(Context c,String id){
        if(!Garage.ids(c).contains(id))return null;
        SharedPreferences p=prefs(c);
        if(!identity(c,id).equals(p.getString("identity:"+id,"")))return null;
        return ObdSnapshot.decode(p.getString("data:"+id,""));
    }
    static void write(Context c,String id,ObdSnapshot s){
        if(s==null||!s.usable()||!Garage.ids(c).contains(id))return;
        String encoded=s.encode();if(encoded.isEmpty())return;
        SharedPreferences p=prefs(c);
        SharedPreferences.Editor e=p.edit().putString("identity:"+id,identity(c,id)).putString("data:"+id,encoded);
        // Keep at most one record for each existing garage entry, including legacy.
        List<String> ids=Garage.ids(c);
        for(String key:p.getAll().keySet()){
            int colon=key.indexOf(':');
            if(colon>=0&&!ids.contains(key.substring(colon+1)))e.remove(key);
        }
        e.apply();
    }
    static ObdSnapshot capture(ObdSession.Result data){
        long wall=System.currentTimeMillis(),elapsed=SystemClock.elapsedRealtime();
        ObdSnapshot s=new ObdSnapshot(wall);s.supported.addAll(data.supported);
        for(int pid:s.supported){
            Long t=data.sampled.get(pid);if(t==null||t<=0||t>elapsed)continue;
            long epoch=wall-(elapsed-t);if(epoch<=0)continue;
            Double v=data.values.get(pid);String raw=data.raw.get(pid);
            if(v!=null&&Double.isFinite(v))s.values.put(pid,v);
            else if(raw!=null)s.raw.put(pid,raw);
            else continue;
            s.sampled.put(pid,epoch);
        }
        return s;
    }
    static ObdSession.Result display(ObdSnapshot s){
        ObdSession.Result r=new ObdSession.Result();r.supported.addAll(s.supported);r.values.putAll(s.values);r.raw.putAll(s.raw);
        // Never feed persisted wall-clock values into live sampling or vehicle synchronization.
        return r;
    }
}
