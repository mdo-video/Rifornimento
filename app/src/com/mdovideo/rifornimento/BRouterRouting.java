package com.mdovideo.rifornimento;

import android.content.*;
import android.os.*;
import android.util.Base64;
import org.json.*;
import java.io.*;
import java.util.concurrent.*;
import java.util.zip.GZIPInputStream;

/** Client for the published BRouter Android AIDL interface, no network transport. */
final class BRouterRouting {
    static final String PACKAGE="btools.routingapp";
    static final String SERVICE=PACKAGE+".BRouterService";
    static final String PROFILE="car-fast";
    private static final String DESCRIPTOR=PACKAGE+".IBRouterService";
    private static final int MAX_BYTES=16*1024*1024;
    private static final Object LOCK=new Object();

    static JSONObject leg(Context context,TripLogic.Point a,TripLogic.Point b)throws Exception{
        synchronized(LOCK){
            if(Thread.currentThread().isInterrupted())throw new InterruptedException();
            final CountDownLatch ready=new CountDownLatch(1);
            final IBinder[] binder=new IBinder[1];
            ServiceConnection connection=new ServiceConnection(){
                public void onServiceConnected(ComponentName name,IBinder service){binder[0]=service;ready.countDown();}
                public void onServiceDisconnected(ComponentName name){ready.countDown();}
            };
            Intent intent=new Intent().setClassName(PACKAGE,SERVICE);
            boolean bound=false;
            try{
                try{bound=context.bindService(intent,connection,Context.BIND_AUTO_CREATE);}
                catch(SecurityException e){throw new IOException("BRouter: servizio non accessibile. Installa la versione ufficiale.");}
                if(!bound||!ready.await(10,TimeUnit.SECONDS)||binder[0]==null)throw new IOException("BRouter: apri o installa BRouter e scarica le mappe necessarie.");
                Bundle params=new Bundle();
                params.putDoubleArray("lats",new double[]{a.lat,b.lat});
                params.putDoubleArray("lons",new double[]{a.lng,b.lng});
                params.putString("profile",PROFILE);
                params.putString("trackFormat","json");
                params.putString("maxRunningTime","120");
                params.putString("timode","0");
                params.putString("acceptCompressedResult","true");
                params.putString("waypointCatchingRange","350");
                Parcel data=Parcel.obtain(),reply=Parcel.obtain();
                String output;
                try{
                    // Wire format of IBRouterService.getTrackFromParams(in Bundle).
                    data.writeInterfaceToken(DESCRIPTOR);
                    data.writeInt(1);
                    params.writeToParcel(data,0);
                    if(!binder[0].transact(IBinder.FIRST_CALL_TRANSACTION,data,reply,0))throw new IOException("BRouter: interfaccia non compatibile.");
                    reply.readException();
                    output=reply.readString();
                }catch(RemoteException e){throw new IOException("BRouter: risposta non disponibile o troppo grande. Aggiorna BRouter o prova una tappa più breve.",e);}
                finally{data.recycle();reply.recycle();}
                if(Thread.currentThread().isInterrupted())throw new InterruptedException();
                return convert(decode(output));
            }finally{if(bound)try{context.unbindService(connection);}catch(IllegalArgumentException ignored){}}
        }
    }

    private static String decode(String value)throws Exception{
        if(value==null||value.trim().isEmpty())throw new IOException("BRouter: nessun percorso. Controlla le mappe.");
        if(value.trim().startsWith("{"))return value;
        byte[] raw=null;
        if(value.length()<MAX_BYTES)try{raw=Base64.decode(value,Base64.DEFAULT);}catch(IllegalArgumentException ignored){}
        if(raw!=null&&raw.length>3&&raw[0]=='z'&&raw[1]=='6'&&raw[2]=='4'){
            try(InputStream in=new GZIPInputStream(new ByteArrayInputStream(raw,3,raw.length-3))){
                ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] buffer=new byte[8192];int n;
                while((n=in.read(buffer))!=-1){if(out.size()+n>MAX_BYTES)throw new IOException("BRouter: percorso troppo grande.");out.write(buffer,0,n);}
                return out.toString("UTF-8");
            }
        }
        throw new IOException("BRouter: percorso non disponibile. Controlla segmenti stradali, profilo car-fast e lunghezza della tappa.");
    }

    // BRouter reports aggregated distance in metres and OSM way tags. Missing metadata is unknown, not zero.
    static double tollDistance(JSONArray rows,double distance){
        if(rows==null||rows.length()<2||!Double.isFinite(distance)||distance<=0)return Double.NaN;
        JSONArray header=rows.optJSONArray(0);if(header==null)return Double.NaN;
        int d=-1,w=-1,n=-1;for(int i=0;i<header.length();i++){String h=header.optString(i);if("Distance".equals(h))d=i;else if("WayTags".equals(h))w=i;else if("NodeTags".equals(h))n=i;}
        if(d<0||w<0)return Double.NaN;
        double covered=0,paid=0;boolean fixed=false;
        for(int i=1;i<rows.length();i++){
            JSONArray row=rows.optJSONArray(i);if(row==null||row.length()<=Math.max(d,w))return Double.NaN;
            double metres=row.optDouble(d,Double.NaN);String tags=row.optString(w,"");if(!Double.isFinite(metres)||metres<0||tags.trim().isEmpty())return Double.NaN;
            covered+=metres;
            java.util.List<String> tokens=java.util.Arrays.asList(tags.trim().split("\\s+"));
            if(tokens.contains("toll=yes")||tokens.contains("toll=true"))paid+=metres;
            if(tokens.contains("highway=toll_bridge")||tokens.contains("highway=toll_gantry")||(n>=0&&row.optString(n,"").contains("barrier=toll_booth")))fixed=true;
        }
        if(Math.abs(covered-distance)>Math.max(100,distance*.05)||(fixed&&paid==0))return Double.NaN;
        return Math.min(paid,distance)/1000.0;
    }

    // Adapt BRouter GeoJSON to the existing validated route schema, preserving road distances.
    static JSONObject convert(String json)throws Exception{
        JSONObject root=new JSONObject(json);
        JSONArray features=root.getJSONArray("features");
        for(int i=0;i<features.length();i++){
            JSONObject feature=features.getJSONObject(i),geometry=feature.optJSONObject("geometry");
            if(geometry==null||!"LineString".equals(geometry.optString("type")))continue;
            JSONObject props=feature.getJSONObject("properties");
            double distance=props.getDouble("track-length"),duration=props.getDouble("total-time");
            JSONArray coords=geometry.getJSONArray("coordinates");
            if(!(distance>0)||!Double.isFinite(distance)||!(duration>0)||!Double.isFinite(duration)||coords.length()<2)throw new IOException("BRouter: percorso non valido.");
            JSONArray clean=new JSONArray();
            for(int j=0;j<coords.length();j++){
                JSONArray p=coords.getJSONArray(j);double lon=p.getDouble(0),lat=p.getDouble(1);
                if(!Double.isFinite(lon)||!Double.isFinite(lat)||Math.abs(lon)>180||Math.abs(lat)>90)throw new IOException("BRouter: coordinate non valide.");
                clean.put(new JSONArray().put(lon).put(lat));
            }
            JSONObject leg=new JSONObject().put("distance",distance).put("duration",duration);
            JSONObject route=new JSONObject().put("distance",distance).put("duration",duration).put("geometry",new JSONObject().put("coordinates",clean)).put("legs",new JSONArray().put(leg));
            double tollKm=tollDistance(props.optJSONArray("messages"),distance);
            if(Double.isFinite(tollKm))route.put("toll_km",tollKm);
            return new JSONObject().put("code","Ok").put("routes",new JSONArray().put(route));
        }
        throw new IOException("BRouter: geometria stradale assente.");
    }
}
