package com.mdovideo.rifornimento;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.*;
import android.location.Location;
import android.net.Uri;
import android.view.View;
import android.widget.RemoteViews;
import java.util.*;

public class FuelWidgets extends AppWidgetProvider {
    public static final class Tank extends FuelWidgets{}
    public static final class Nearby extends FuelWidgets{}
    public static final class Prices extends FuelWidgets{}
    public static final class History extends FuelWidgets{}
    public static final class Trip extends FuelWidgets{}
    public static final class Actions extends FuelWidgets{}
    public static final class Wide extends FuelWidgets{}
    private static final Class<?>[] TYPES={Tank.class,Nearby.class,Prices.class,History.class,Trip.class,Actions.class,Wide.class};
    private static final long AGE=6L*60*60*1000;
    private static final int LILAC=0xffd0bcff,GREEN=0xff81c995,WHITE=0xfff2f2f2;
    private static android.content.SharedPreferences store(Context c){return c.getSharedPreferences("widget_snapshot",Context.MODE_PRIVATE);}
    private static String profile(Context c){return "v3|"+Garage.active(c)+"|"+Prefs.carModel(c)+"|"+Prefs.carDetails(c)+"|"+Prefs.fuel(c)+"|"+Prefs.mode(c)+"|"+Prefs.budget(c)+"|"+Prefs.fillLevel(c)+"|"+Prefs.tankCapacity(c)+"|"+Prefs.consumption(c)+"|"+Prefs.minSaving(c)+"|"+Prefs.detourWeight(c)+"|"+Prefs.livePrices(c)+"|"+Prefs.rangeFor(c,0)+"|"+Prefs.rangeFor(c,Prefs.factoryFuel(c));}
    private static boolean present(Context c){
        AppWidgetManager manager=AppWidgetManager.getInstance(c);if(manager==null)return false;
        for(Class<?> type:TYPES)if(manager.getAppWidgetIds(new ComponentName(c,type)).length>0)return true;
        return false;
    }
    static void snapshot(Context c,Fuel.Dataset data,Location pos,double qty,double consumption,boolean full){
        if(data==null||pos==null)return;
        long age=System.currentTimeMillis()-pos.getTime();if(age<0||age>AGE)return;
        android.content.SharedPreferences old=store(c);String signature=profile(c);
        if(signature.equals(old.getString("profile",""))&&old.getBoolean("full",false)==full&&old.getLong("csv",0)==data.priceStamp&&old.getLong("live",0)==data.liveStamp&&old.getLong("fix",0)==pos.getTime())return;
        android.content.SharedPreferences.Editor e=old.edit().putString("profile",signature).putLong("fix",pos.getTime())
            .putLong("lat",Double.doubleToLongBits(pos.getLatitude())).putLong("lng",Double.doubleToLongBits(pos.getLongitude()))
            .putLong("csv",data.priceStamp).putLong("live",data.liveStamp).putString("date",data.date).putBoolean("full",full);
        int fuel=Prefs.fuel(c),mode=Prefs.mode(c);
        for(int i=0;i<4;i++){double[] a=Fuel.zoneStats(data,i,mode);e.putString("avg"+i,a[2]>0?Fuel.p3(a[0]):"—");}
        List<Fuel.Option> options=Fuel.priceOnlyRequired(qty,consumption)?Collections.<Fuel.Option>emptyList():Prefs.homeOptions(c,data,fuel,mode,qty,consumption);
        double minimum=Prefs.dynamicSaving(c)?Fuel.dynamicThreshold(qty*Fuel.referencePrice(data,fuel)):Prefs.manualSaving(c);
        Fuel.Option best=Fuel.recommended(options,minimum,Prefs.detourWeight(c));
        boolean priceOnly=best==null;
        if(priceOnly){List<Fuel.Option> prices=Fuel.priceOptions(data,fuel,mode);best=Fuel.priceSuggestion(prices,Fuel.PRICE_RADIUS_DEFAULT_KM);}
        e.putBoolean("price_only",priceOnly).putBoolean("outside_radius",priceOnly&&best!=null&&best.km>Fuel.PRICE_RADIUS_DEFAULT_KM+1e-8);
        if(best==null)e.remove("station").remove("station_lat").remove("station_lng").remove("price").remove("distance").remove("station_mode");
        else e.putString("station",best.s.title).putString("price",Fuel.p3(best.price)+" "+Fuel.UNITS[fuel]).putString("distance",Fuel.n1(best.km)+" km").putString("station_mode",fuel<2?Fuel.modeName(best.mode):Fuel.NAMES[fuel])
            .putLong("station_lat",Double.doubleToLongBits(best.s.lat)).putLong("station_lng",Double.doubleToLongBits(best.s.lng));
        if(!signature.equals(profile(c)))return;
        e.apply();redraw(c);
    }
    static void refreshSaved(Context c){
        try{
            if(!present(c))return;
            String active=Garage.active(c);android.content.SharedPreferences p=store(c);long fix=p.getLong("fix",0);
            if(fix<=0||System.currentTimeMillis()-fix>AGE||!Fuel.hasCache(c.getFilesDir())){redraw(c);return;}
            double lat=Double.longBitsToDouble(p.getLong("lat",0)),lng=Double.longBitsToDouble(p.getLong("lng",0));
            Fuel.Dataset d=Fuel.loadCached(c.getFilesDir(),lat,lng);
            if(Prefs.livePrices(c))LivePrices.overlay(d,c.getFilesDir(),lat,lng);
            Location pos=new Location("saved");pos.setLatitude(lat);pos.setLongitude(lng);pos.setTime(fix);
            boolean full=p.getBoolean("full",false)&&profile(c).equals(p.getString("profile",""));
            double q=Fuel.comparisonQuantity(Prefs.budget(c),Fuel.referencePrice(d,Prefs.fuel(c)),Prefs.tankCapacity(c),Prefs.fillLevel(c),full);
            if(!active.equals(Garage.active(c))){redraw(c);return;}
            snapshot(c,d,pos,q,Prefs.consumption(c),full);redraw(c);
        }catch(Exception e){android.util.Log.w("Rifornimento","Widget dati salvati",e);redraw(c);}
    }
    private static android.content.SharedPreferences tripStore(Context c){return Garage.LEGACY.equals(Garage.active(c))?store(c):c.getSharedPreferences("widget_trip_"+Garage.active(c),Context.MODE_PRIVATE);}
    static void saveTrip(Context c,String origin,String destination,String label,double km,boolean round){
        tripStore(c).edit().putString("trip_origin",origin).putString("trip_destination",destination).putString("trip_label",label).putString("trip_km",Fuel.n1(km)+" km").putBoolean("trip_round",round).apply();redraw(c);
    }
    static String lastTripOrigin(Context c){return tripStore(c).getString("trip_origin","");}
    static String lastTripDestination(Context c){return tripStore(c).getString("trip_destination","");}
    static boolean lastTripRound(Context c){return tripStore(c).getBoolean("trip_round",true);}
    static void redraw(Context c){
        try{AppWidgetManager manager=AppWidgetManager.getInstance(c);if(manager==null)return;
            for(int i=0;i<TYPES.length;i++){int[] ids=manager.getAppWidgetIds(new ComponentName(c,TYPES[i]));if(ids.length>0)manager.updateAppWidget(ids,views(c,i));}
        }catch(RuntimeException e){android.util.Log.w("Rifornimento","Widget",e);}
    }
    @Override public void onUpdate(Context c,AppWidgetManager manager,int[] ids){
        int kind=0;for(int i=0;i<TYPES.length;i++)if(TYPES[i]==getClass())kind=i;
        manager.updateAppWidget(ids,views(c,kind));
    }
    @Override public void onAppWidgetOptionsChanged(Context c,AppWidgetManager manager,int id,android.os.Bundle options){onUpdate(c,manager,new int[]{id});}
    private static PendingIntent launch(Context c,Class<?> activity,String action,int code){
        Intent i=new Intent(c,activity);i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
        if(action!=null)i.putExtra("widget_action",action);if(activity==TripActivity.class)i.putExtra("widget_trip",true);
        return PendingIntent.getActivity(c,code,i,0x08000000|0x04000000);
    }
    private static PendingIntent map(Context c,android.content.SharedPreferences p){
        double lat=Double.longBitsToDouble(p.getLong("station_lat",0)),lng=Double.longBitsToDouble(p.getLong("station_lng",0));
        Intent i=new Intent(Intent.ACTION_VIEW,Uri.parse("https://www.google.com/maps/dir/").buildUpon().appendQueryParameter("api","1").appendQueryParameter("destination",lat+","+lng).appendQueryParameter("travelmode","driving").appendQueryParameter("dir_action","navigate").build());
        return PendingIntent.getActivity(c,91,i,0x08000000|0x04000000);
    }
    private static RemoteViews views(Context c,int kind){
        android.content.SharedPreferences p=store(c);
        int level=Prefs.fillLevel(c),range=Prefs.rangeKm(c),fuel=Prefs.fuel(c);
        String percent=level<0?"—":level+"%",km=range<0?"— km":(Prefs.manualRange(c)>=0?"":"≈ ")+range+" km";
        long fix=p.getLong("fix",0);boolean location=fix>0&&System.currentTimeMillis()-fix>=0&&System.currentTimeMillis()-fix<=AGE;
        boolean valid=location&&profile(c).equals(p.getString("profile",""))&&p.getLong("csv",0)==Fuel.priceStamp(c.getFilesDir())&&(!Prefs.livePrices(c)||p.getLong("live",0)==0||System.currentTimeMillis()-p.getLong("live",0)<=LivePrices.MAX_AGE);
        boolean station=valid&&p.contains("station");
        String date=p.getString("date",""),stamp=date.isEmpty()?"Dati salvati":"CSV "+date;
        String age=location?new java.text.SimpleDateFormat("HH:mm",Locale.ITALY).format(new Date(fix)):"";
        if(kind==5){
            RemoteViews v=new RemoteViews(c.getPackageName(),R.layout.widget_actions);
            v.setOnClickPendingIntent(R.id.widget_action_one,launch(c,MainActivity.class,"refuel",51));
            v.setOnClickPendingIntent(R.id.widget_action_two,launch(c,MainActivity.class,"level",52));return v;
        }
        if(kind==6){
            RemoteViews v=new RemoteViews(c.getPackageName(),R.layout.widget_wide);
            v.setTextViewText(R.id.widget_title,"Rifornimento");v.setTextViewText(R.id.widget_range,percent+"  ·  "+km);
            v.setProgressBar(R.id.widget_progress,100,Math.max(0,level),false);
            v.setTextViewText(R.id.widget_value,station?p.getString("station","")+"  "+p.getString("price",""):"Apri per aggiornare la zona");
            v.setTextViewText(R.id.widget_subtitle,station?p.getString("distance","")+" · "+p.getString("station_mode","")+" · pos. "+age+" · "+stamp:"Ultima posizione non disponibile o dati cambiati");
            v.setTextViewText(R.id.widget_nav,station?"Naviga":"Apri");
            v.setOnClickPendingIntent(R.id.widget_root,launch(c,MainActivity.class,null,60));
            v.setOnClickPendingIntent(R.id.widget_range,launch(c,MainActivity.class,"level",61));
            v.setOnClickPendingIntent(R.id.widget_refresh,launch(c,MainActivity.class,"refresh",62));
            v.setOnClickPendingIntent(R.id.widget_nav,station?map(c,p):launch(c,MainActivity.class,null,63));return v;
        }
        RemoteViews v=new RemoteViews(c.getPackageName(),R.layout.widget_compact);String title="",value="",sub="";int icon=R.drawable.i_fuel,color=LILAC;Class<?> activity=MainActivity.class;String action=null;
        if(kind==0){title="Serbatoio · "+percent;value=km;double cap=Prefs.tankCapacity(c);sub=level>=0&&cap>0?Fuel.n1(cap*level/100)+(fuel==3?" kg":" L")+" residui":"Aggiorna livello";action="level";v.setViewVisibility(R.id.widget_progress,View.VISIBLE);v.setProgressBar(R.id.widget_progress,100,Math.max(0,level),false);}
        else if(kind==1){title=valid&&p.getBoolean("price_only",false)?(p.getBoolean("outside_radius",false)?"Più vicino":"Prezzo entro 5 km"):"Convenienza";icon=R.drawable.i_location;color=GREEN;value=station?p.getString("price",""):"Da aggiornare";sub=station?p.getString("station","")+" · "+p.getString("distance","")+" · "+stamp:"Apri Rifornimento";}
        else if(kind==2){title="Prezzi in zona · "+stamp;icon=R.drawable.i_trend;value=valid?Fuel.NAMES[fuel]+" "+p.getString("avg"+fuel,"—"):"Da aggiornare";sub=valid?"B "+p.getString("avg0","—")+" · D "+p.getString("avg1","—")+" · GPL "+p.getString("avg2","—")+" · M "+p.getString("avg3","—"):"€/L · Metano €/kg";}
        else if(kind==3){title="Spesa del mese";icon=R.drawable.i_history;activity=HistoryActivity.class;List<com.mdovideo.rifornimento.History.Entry> entries=Prefs.history(c);long now=System.currentTimeMillis();value=Fuel.e2(com.mdovideo.rifornimento.History.month(entries,now,0))+" €";Calendar cal=Calendar.getInstance();cal.setTimeInMillis(now);cal.set(Calendar.DAY_OF_MONTH,1);cal.set(Calendar.HOUR_OF_DAY,0);cal.set(Calendar.MINUTE,0);cal.set(Calendar.SECOND,0);cal.set(Calendar.MILLISECOND,0);long start=cal.getTimeInMillis();cal.add(Calendar.MONTH,1);int n=0;for(com.mdovideo.rifornimento.History.Entry e:entries)if(e.time>=start&&e.time<cal.getTimeInMillis())n++;sub=n+" rifornimenti";}
        else if(kind==4){title="Ultimo viaggio";icon=R.drawable.i_route;activity=TripActivity.class;value=tripStore(c).getString("trip_label","Nuovo viaggio");sub=tripStore(c).getString("trip_km","Imposta destinazione")+(tripStore(c).getBoolean("trip_round",false)?" · A/R":"");}
        v.setTextViewText(R.id.widget_title,title);v.setTextViewText(R.id.widget_value,value);v.setTextColor(R.id.widget_value,color);v.setTextViewText(R.id.widget_subtitle,sub);v.setImageViewResource(R.id.widget_icon,icon);
        v.setOnClickPendingIntent(R.id.widget_root,launch(c,activity,action,10+kind));return v;
    }
}
