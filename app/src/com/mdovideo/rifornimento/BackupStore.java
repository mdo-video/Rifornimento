package com.mdovideo.rifornimento;
import android.content.*;
import java.io.*;
import java.util.*;
final class BackupStore {
    private static SharedPreferences global(Context c){return c.getSharedPreferences("rifornimento",Context.MODE_PRIVATE);}
    private static SharedPreferences meta(Context c){return c.getSharedPreferences("garage_meta",Context.MODE_PRIVATE);}
    private static SharedPreferences trip(Context c,String id){return c.getSharedPreferences(Garage.LEGACY.equals(id)?"widget_snapshot":"widget_trip_"+id,Context.MODE_PRIVATE);}
    private static File journal(Context c){return new File(c.getFilesDir(),"restore-pending.backup");}
    private static File previous(Context c){return new File(c.getFilesDir(),"restore-previous.backup");}
    static boolean hasPrevious(Context c){return previous(c).isFile();}
    static BackupFormat.Snapshot previousSnapshot(Context c)throws IOException{return BackupFormat.decode(BackupFormat.read(new FileInputStream(previous(c))));}
    static BackupFormat.Snapshot capture(Context c)throws IOException{
        synchronized(Garage.class){
            BackupFormat.Snapshot s=new BackupFormat.Snapshot();s.created=System.currentTimeMillis();s.slots=Garage.slots(c);s.active=Garage.active(c);
            s.global=BackupFormat.filter(global(c).getAll(),0);
            for(String id:Garage.ids(c)){
                BackupFormat.Vehicle car=new BackupFormat.Vehicle();car.id=id;
                car.data=BackupFormat.filter(Garage.profile(c,id).getAll(),1);
                car.trip=BackupFormat.filter(trip(c,id).getAll(),2);s.cars.add(car);
            }
            BackupFormat.validate(s);return s;
        }
    }
    private static void writeFile(File dest,byte[] data)throws IOException{
        File tmp=File.createTempFile("backup-",".tmp",dest.getParentFile());
        try{try(FileOutputStream out=new FileOutputStream(tmp)){out.write(data);out.getFD().sync();}
            if(!tmp.renameTo(dest))throw new IOException("Salvataggio locale non riuscito");
        }finally{tmp.delete();}
    }
    private static void put(SharedPreferences.Editor edit,String key,Object value){
        if(value instanceof String)edit.putString(key,(String)value);
        else if(value instanceof Integer)edit.putInt(key,(Integer)value);
        else if(value instanceof Float)edit.putFloat(key,(Float)value);
        else if(value instanceof Boolean)edit.putBoolean(key,(Boolean)value);
    }
    private static void replace(SharedPreferences p,Map<String,Object> data,int type)throws IOException{
        SharedPreferences.Editor e=p.edit();for(String key:BackupFormat.filter(p.getAll(),type).keySet())e.remove(key);
        for(Map.Entry<String,Object> item:data.entrySet())put(e,item.getKey(),item.getValue());
        if(!e.commit())throw new IOException("Scrittura impostazioni non riuscita");
    }
    private static void setMeta(Context c,List<String> ids,String active,int slots)throws IOException{
        StringBuilder joined=new StringBuilder();for(String id:ids){if(joined.length()>0)joined.append(',');joined.append(id);}
        if(!meta(c).edit().putString("ids",joined.toString()).putString("active",active).putInt("slots",slots).commit())throw new IOException("Scrittura garage non riuscita");
    }
    private static void rollBack(Context c,BackupFormat.Snapshot before)throws IOException{
        List<String> ids=new ArrayList<String>();for(BackupFormat.Vehicle car:before.cars)ids.add(car.id);
        // Original vehicle and trip files are never modified by staging.
        replace(global(c),before.global,0);setMeta(c,ids,before.active,before.slots);
    }
    static boolean recover(Context c){
        synchronized(Garage.class){
            if(!journal(c).isFile())return true;
            try{BackupFormat.Snapshot before=BackupFormat.decode(BackupFormat.read(new FileInputStream(journal(c))));
                rollBack(c,before);return journal(c).delete();
            }catch(Exception e){return false;}
        }
    }
    static void restore(Context c,BackupFormat.Snapshot incoming)throws IOException{
        synchronized(Garage.class){
            if(!recover(c))throw new IOException("Recupero precedente non riuscito");
            BackupFormat.validate(incoming);
            BackupFormat.Snapshot before=capture(c);byte[] old=BackupFormat.encode(before);
            writeFile(previous(c),old);writeFile(journal(c),old);
            List<String> ids=new ArrayList<String>();String active=null;
            try{
                for(BackupFormat.Vehicle car:incoming.cars){
                    String id=UUID.randomUUID().toString();ids.add(id);
                    replace(Garage.profile(c,id),car.data,1);replace(trip(c,id),car.trip,2);
                    if(car.id.equals(incoming.active))active=id;
                }
                replace(global(c),incoming.global,0);setMeta(c,ids,active,incoming.slots);
                if(!journal(c).delete())throw new IOException("Conferma ripristino non riuscita");
            }catch(Exception e){
                if(!recover(c))throw new IOException("Ripristino interrotto: recupero locale in attesa",e);
                if(e instanceof IOException)throw (IOException)e;throw new IOException(e);
            }
            // No position or recommendation is imported; retain legacy trip keys only.
            SharedPreferences cache=c.getSharedPreferences("widget_snapshot",Context.MODE_PRIVATE);
            cache.edit().remove("profile").remove("fix").remove("lat").remove("lng").remove("station").remove("station_lat").remove("station_lng").apply();
            // The previous backup is portable; old non-legacy profile files are no longer needed.
            for(BackupFormat.Vehicle car:before.cars)if(!Garage.LEGACY.equals(car.id)){
                Garage.profile(c,car.id).edit().clear().apply();trip(c,car.id).edit().clear().apply();
            }
            FuelWidgets.redraw(c);
        }
    }
}
