package com.mdovideo.rifornimento;
import android.content.Context;
import org.json.*;
import java.io.*;
import java.net.*;
import java.util.*;

/** One zone lookup; national CSV remains the offline and out-of-zone fallback. */
final class LivePrices {
    static final String URL="https://carburanti.mise.gov.it/ospzApi/search/zone";
    static final long INTERVAL=30L*60*1000,MAX_AGE=6L*60*60*1000;
    static final int RADIUS=10;
    private static File file(File dir){return new File(dir,"live-zone.json");}
    static long stamp(File dir){return file(dir).lastModified();}
    static void clear(File dir){file(dir).delete();}
    private static String read(InputStream in)throws IOException{
        ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] b=new byte[16384];int n;
        while((n=in.read(b))!=-1){if(out.size()+n>8*1024*1024)throw new IOException("Risposta troppo grande");out.write(b,0,n);}
        return out.toString("UTF-8");
    }
    private static JSONObject cached(File dir)throws Exception{
        InputStream in=new FileInputStream(file(dir));try{return new JSONObject(read(in));}finally{in.close();}
    }
    static boolean due(File dir,double lat,double lng,long now){
        try{JSONObject c=cached(dir);return now-c.getLong("time")>=INTERVAL||Fuel.haversine(lat,lng,c.getDouble("lat"),c.getDouble("lng"))>3;}catch(Exception e){return true;}
    }
    static synchronized void fetch(Context context,double lat,double lng)throws Exception{
        if(!Prefs.livePrices(context))return;
        // Only approximate coordinates, never the address or vehicle information.
        lat=Math.round(lat*100.0)/100.0;lng=Math.round(lng*100.0)/100.0;
        JSONObject request=new JSONObject();request.put("points",new JSONArray().put(new JSONObject().put("lat",lat).put("lng",lng)));
        request.put("fuelType","0-x");request.put("priceOrder","asc");request.put("radius",RADIUS);
        HttpURLConnection c=(HttpURLConnection)new java.net.URL(URL).openConnection();
        JSONObject response;
        try{
            c.setConnectTimeout(12000);c.setReadTimeout(18000);c.setUseCaches(false);c.setInstanceFollowRedirects(false);
            c.setRequestMethod("POST");c.setDoOutput(true);c.setRequestProperty("Content-Type","application/json");c.setRequestProperty("Accept","application/json");c.setRequestProperty("User-Agent","Rifornimento/1.44");c.setRequestProperty("Cache-Control","no-cache");
            OutputStream out=c.getOutputStream();try{out.write(request.toString().getBytes("UTF-8"));}finally{out.close();}
            int code=c.getResponseCode();if(code!=200)throw new IOException("Osservaprezzi HTTP "+code);
            InputStream in=c.getInputStream();try{response=new JSONObject(read(in));}finally{in.close();}
        }finally{c.disconnect();}
        JSONArray results=response.optJSONArray("results");
        if(!response.optBoolean("success",false)||results==null||results.length()==0)throw new IOException("Risposta Osservaprezzi non utilizzabile");
        JSONObject envelope=new JSONObject().put("time",System.currentTimeMillis()).put("lat",lat).put("lng",lng).put("results",results);
        // Reject payloads with no usable dated prices before replacing previous cache.
        Fuel.Dataset probe=new Fuel.Dataset();merge(probe,envelope,lat,lng);
        if(probe.livePrices==0)throw new IOException("Nessun prezzo con data valida");
        if(!Prefs.livePrices(context))return;
        File dir=context.getFilesDir(),tmp=new File(dir,"live-zone.tmp");FileOutputStream out=new FileOutputStream(tmp);
        try{out.write(envelope.toString().getBytes("UTF-8"));}finally{out.close();}
        if(!tmp.renameTo(file(dir))){tmp.delete();throw new IOException("Cache Osservaprezzi");}
    }
    static void overlay(Fuel.Dataset d,File dir,double lat,double lng){
        try{
            JSONObject c=cached(dir);long age=System.currentTimeMillis()-c.getLong("time");
            if(age<0||age>MAX_AGE||Fuel.haversine(lat,lng,c.getDouble("lat"),c.getDouble("lng"))>5)return;
            merge(d,c,lat,lng);
        }catch(Exception ignored){}
    }
    static void merge(Fuel.Dataset d,JSONObject envelope,double lat,double lng)throws JSONException{
        JSONArray results=envelope.getJSONArray("results");
        double centerLat=envelope.getDouble("lat"),centerLng=envelope.getDouble("lng");
        Map<String,Fuel.Station> byId=new HashMap<String,Fuel.Station>();
        for(Fuel.Station s:d.stations)byId.put(s.id,s);
        long now=System.currentTimeMillis();
        for(int i=0;i<results.length();i++){
            JSONObject row=results.optJSONObject(i);if(row==null)continue;
            String id=row.optString("id","");if(!id.matches("[0-9]+"))continue;
            JSONObject loc=row.optJSONObject("location");if(loc==null)continue;
            double la=loc.optDouble("lat",Double.NaN),lo=loc.optDouble("lng",Double.NaN);
            if(!(la>=35&&la<=48&&lo>=6&&lo<=19)||Fuel.haversine(centerLat,centerLng,la,lo)>RADIUS+0.5||Fuel.haversine(lat,lng,la,lo)>Fuel.LOAD_KM)continue;
            JSONArray fuels=row.optJSONArray("fuels");if(fuels==null)continue;
            Fuel.Station s=byId.get(id);boolean added=s==null;
            if(added){
                s=new Fuel.Station();s.id=id;s.lat=la;s.lng=lo;s.air=Fuel.haversine(lat,lng,la,lo);
                String brand=row.optString("brand",""),name=row.optString("name","");
                s.title=Fuel.tidy(brand.isEmpty()||brand.toLowerCase(Locale.ITALY).startsWith("pompe bianche")?name:brand);
                if(s.title.isEmpty())s.title="Distributore";s.address=Fuel.tidy(row.optString("address",""));
            }
            boolean updated=false;
            for(int j=0;j<fuels.length();j++){
                JSONObject f=fuels.optJSONObject(j);if(f==null)continue;
                int idFuel=f.optInt("fuelId",-1);int fuel=idFuel==1?0:idFuel==2?1:idFuel==4?2:idFuel==3?3:-1;
                Object self=f.opt("isSelf");if(!(self instanceof Boolean)||fuel<0)continue;
                long stamp=Fuel.communicationTime(f.optString("insertDate",""));boolean stationDate=stamp<=0;
                if(stationDate)stamp=Fuel.communicationTime(row.optString("insertDate",""));
                if(stamp>now+5*60*1000||stamp<now-8L*24*60*60*1000)continue;
                if(Fuel.mergeLivePrice(s,fuel,((Boolean)self)?Fuel.SELF:Fuel.FULL,f.optDouble("price",Double.NaN),stamp,stationDate)){updated=true;}
            }
            if(updated&&added){d.stations.add(s);byId.put(id,s);}
        }
        d.livePrices=0;for(Fuel.Station s:d.stations)for(int f=0;f<4;f++)for(int k=0;k<2;k++)if(s.live[f][k])d.livePrices++;
        d.liveStamp=envelope.getLong("time");
    }
}
