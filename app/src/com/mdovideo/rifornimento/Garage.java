package com.mdovideo.rifornimento;
import android.content.*;
import java.util.*;
final class Garage {
    static final int DEFAULT_SLOTS=3,MAX_SLOTS=20;
    static final String LEGACY="legacy";
    private static SharedPreferences meta(Context c){return c.getSharedPreferences("garage_meta",Context.MODE_PRIVATE);}
    static List<String> ids(Context c){
        List<String> out=new ArrayList<String>();for(String id:meta(c).getString("ids",LEGACY).split(","))if((LEGACY.equals(id)||id.matches("[0-9a-f-]{36}"))&&!out.contains(id)&&out.size()<MAX_SLOTS)out.add(id);
        if(out.isEmpty())out.add(LEGACY);return out;
    }
    static String active(Context c){String id=meta(c).getString("active",LEGACY);List<String> ids=ids(c);return ids.contains(id)?id:ids.get(0);}
    static SharedPreferences profile(Context c,String id){return c.getSharedPreferences(LEGACY.equals(id)?"rifornimento":"vehicle_"+id,Context.MODE_PRIVATE);}
    static SharedPreferences current(Context c){return profile(c,active(c));}
    static int slots(Context c){return Math.min(MAX_SLOTS,Math.max(Math.max(DEFAULT_SLOTS,ids(c).size()),meta(c).getInt("slots",DEFAULT_SLOTS)));}
    static synchronized boolean expand(Context c,int count){return count>=slots(c)&&count<=MAX_SLOTS&&meta(c).edit().putInt("slots",count).commit();}
    static synchronized boolean select(Context c,String id){if(!ids(c).contains(id))return false;boolean ok=meta(c).edit().putString("active",id).commit();if(ok)FuelWidgets.redraw(c);return ok;}
    static synchronized boolean create(Context c,String name,String details,int fuel,double consumption,String source){
        if(name==null||name.trim().isEmpty()||details==null||source==null||fuel<0||fuel>3||!(consumption>0&&consumption<=50))return false;
        List<String> ids=ids(c);if(ids.size()>=slots(c))return false;
        String id=UUID.randomUUID().toString();
        String key=Prefs.parameterKey(name.trim(),details,fuel);
        if(!profile(c,id).edit().putString("car",name.trim()).putString("carDetails",details).putInt("fuel",fuel).putInt("factory_fuel_v1",Prefs.declaredFuel(name,fuel)).putFloat("cons",(float)consumption).putString("carSource",source).putBoolean("cons_profiles_v1",true).putFloat("cons:"+key,(float)consumption).putString("cons_source:"+key,source).commit())return false;
        ids.add(id);boolean ok=meta(c).edit().putString("ids",join(ids)).putString("active",id).commit();if(!ok)profile(c,id).edit().clear().commit();return ok;
    }
    // Hide the removed vehicle; never wipe the legacy file (also contains app-wide settings).
    static synchronized boolean remove(Context c,String id){
        List<String> ids=ids(c);if(ids.size()<=1||!ids.remove(id))return false;
        String active=active(c);if(id.equals(active))active=ids.get(0);
        boolean ok=meta(c).edit().putString("ids",join(ids)).putString("active",active).commit();if(ok)FuelWidgets.redraw(c);return ok;
    }
    private static String join(List<String> ids){StringBuilder b=new StringBuilder();for(String id:ids){if(b.length()>0)b.append(',');b.append(id);}return b.toString();}
    static String title(Context c,String id){String name=profile(c,id).getString("car","");return name.isEmpty()?"Auto da configurare":name;}
    static String detail(Context c,String id){SharedPreferences p=profile(c,id);int fuel=Math.max(0,Math.min(3,p.getInt("fuel",0)));String key="tank:"+p.getString("car","")+":"+p.getString("carDetails","")+":"+fuel;int level=p.getInt("fill:"+key,-1);return p.getString("carDetails","")+" · "+Fuel.NAMES[fuel]+(level>=0?" · "+level+"%":"");}
}
