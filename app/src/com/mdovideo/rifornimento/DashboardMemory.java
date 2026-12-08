package com.mdovideo.rifornimento;
import android.content.Context;
/** Per vehicle and variant, independent of the selected fuel. */
final class DashboardMemory {
    static String key(Context c){return "dashboard_odo_v1:"+Prefs.fuelKey(c,0);}
    static int odometer(Context c){int n=Prefs.vp(c).getInt(key(c),-1);return n>=0&&n<=3000000?n:-1;}
    static long time(Context c){return Prefs.vp(c).getLong(key(c)+":time",0);}
    static int minimum(Context c){int n=odometer(c);long now=System.currentTimeMillis();for(History.Entry h:Prefs.history(c))if(h.time>0&&h.time<=now&&h.odometer>=0)n=Math.max(n,h.odometer);return n;}
    static void save(Context c,int km){if(km<0||km>3000000)return;Prefs.vp(c).edit().putInt(key(c),km).putLong(key(c)+":time",System.currentTimeMillis()).apply();}
    static String calibrationKey(Context c,int fuel){return "dashboard_region_v1:"+Prefs.fuelKey(c,fuel);}
    static GaugeCalibration load(Context c,int fuel){return GaugeCalibration.decode(Prefs.vp(c).getString(calibrationKey(c,fuel),""));}
    static void saveCalibration(Context c,int fuel,GaugeCalibration region){if(region!=null&&region.valid())Prefs.vp(c).edit().putString(calibrationKey(c,fuel),region.encode()).apply();}
    static void clearCalibration(Context c,int fuel){Prefs.vp(c).edit().remove(calibrationKey(c,fuel)).apply();}
}
