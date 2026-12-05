package com.mdovideo.rifornimento;
import java.io.*;
import java.net.*;
import java.util.*;
import org.json.*;
final class TripRouting {
    static final String BASE="https://api.openrouteservice.org";
    static final class Place{
        final String label;final TripLogic.Point point;
        Place(String s,double a,double b){label=s;point=new TripLogic.Point(a,b);}
    }
    private final String key;
    TripRouting(String k){key=k;}
    private JSONObject request(String path,JSONObject body)throws Exception{
        HttpURLConnection c=(HttpURLConnection)new URL(BASE+path).openConnection();
        try{
            c.setConnectTimeout(12000);c.setReadTimeout(20000);c.setInstanceFollowRedirects(false);c.setUseCaches(false);
            c.setRequestProperty("Accept","application/json, application/geo+json");c.setRequestProperty("Authorization",key);
            if(body!=null){c.setRequestMethod("POST");c.setDoOutput(true);c.setRequestProperty("Content-Type","application/json");OutputStream out=c.getOutputStream();try{out.write(body.toString().getBytes("UTF-8"));}finally{out.close();}}
            int code=c.getResponseCode();
            if(code==401||code==403)throw new IOException("Chiave OpenRouteService non valida o non autorizzata.");
            if(code==429)throw new IOException("Limite richieste OpenRouteService raggiunto. Riprova più tardi.");
            if(code!=200)throw new IOException("Servizio percorso non disponibile (HTTP "+code+").");
            InputStream in=c.getInputStream();try{ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] buf=new byte[16384];int n;while((n=in.read(buf))!=-1){if(Thread.currentThread().isInterrupted())throw new IOException("Calcolo annullato");if(out.size()+n>16*1024*1024)throw new IOException("Risposta troppo grande");out.write(buf,0,n);}return new JSONObject(out.toString("UTF-8"));}finally{in.close();}
        }finally{c.disconnect();}
    }
    List<Place> search(String query)throws Exception{
        JSONObject root=request("/geocode/search?api_key="+URLEncoder.encode(key,"UTF-8")+"&boundary.country=ITA&size=5&text="+URLEncoder.encode(query,"UTF-8"),null);
        JSONArray rows=root.getJSONArray("features");List<Place> out=new ArrayList<Place>();
        for(int i=0;i<rows.length();i++){JSONObject f=rows.getJSONObject(i);JSONArray p=f.getJSONObject("geometry").getJSONArray("coordinates");String label=f.getJSONObject("properties").optString("label","");double lat=p.getDouble(1),lng=p.getDouble(0);if(!label.isEmpty()&&lat>=35&&lat<=48&&lng>=6&&lng<=19)out.add(new Place(label,lat,lng));}
        return out;
    }
    TripLogic.Route route(TripLogic.Point... points)throws Exception{
        JSONArray coords=new JSONArray();for(TripLogic.Point p:points)coords.put(new JSONArray().put(p.lng).put(p.lat));
        JSONObject body=new JSONObject().put("coordinates",coords).put("instructions",false).put("preference","fastest");
        JSONArray radii=new JSONArray();for(int i=0;i<points.length;i++)radii.put(i>0&&i<points.length-1?80:350);
        body.put("radiuses",radii);
        JSONObject feature=request("/v2/directions/driving-car/geojson",body).getJSONArray("features").getJSONObject(0);
        JSONObject properties=feature.getJSONObject("properties"),summary=properties.getJSONObject("summary");
        JSONArray coordsOut=feature.getJSONObject("geometry").getJSONArray("coordinates"),segments=properties.getJSONArray("segments");
        List<TripLogic.Point> geometry=new ArrayList<TripLogic.Point>();for(int i=0;i<coordsOut.length();i++){JSONArray p=coordsOut.getJSONArray(i);geometry.add(new TripLogic.Point(p.getDouble(1),p.getDouble(0)));}
        double[] km=new double[segments.length()],minutes=new double[km.length];
        for(int i=0;i<km.length;i++){km[i]=segments.getJSONObject(i).getDouble("distance")/1000;minutes[i]=segments.getJSONObject(i).getDouble("duration")/60;}
        double total=summary.getDouble("distance")/1000,time=summary.getDouble("duration")/60;
        if(geometry.size()<2||km.length!=points.length-1||!(total>0)||!Double.isFinite(time))throw new IOException("Percorso non valido");
        return new TripLogic.Route(geometry,total,time,km,minutes);
    }
}
