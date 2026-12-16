package com.mdovideo.rifornimento;
import android.content.Context;
import android.location.Address;
import android.location.Geocoder;
import java.io.*;
import java.net.*;
import java.util.*;
import org.json.*;

/** Limited interactive beta: no credentials, no background routing. */
final class TripRouting {
    static final String BASE="https://routing.openstreetmap.de/routed-car/route/v1/driving/";
    static final String CREDIT="OSRM / FOSSGIS · © OpenStreetMap contributors";
    static final long REQUEST_SPACING=1200,CACHE_AGE=24L*60*60*1000;
    static final int DAILY_REQUESTS=60, MAX_POINTS=8;
    private static long nextRequest,blockedUntil;
    private final LinkedHashMap<String,Cached> routes=new LinkedHashMap<String,Cached>(16,.75f,true);
    private int cachedPoints;
    private static final Object DISK_CACHE_LOCK=new Object();
    private static final class Cached{
        final long time;final TripLogic.Route route;
        Cached(TripLogic.Route r){time=System.currentTimeMillis();route=r;}
    }
    static final class Place{
        final String label,displayName;final TripLogic.Point point;final boolean locality;final int alternativeMeters;
        Place(String s,double a,double b){this(s,a,b,false,s,-1);}
        Place(String s,double a,double b,boolean city){this(s,a,b,city,s,-1);}
        Place(String s,double a,double b,boolean city,String display,int meters){label=s;point=new TripLogic.Point(a,b);locality=city;displayName=display;alternativeMeters=meters;}
        String displayLabel(){return alternativeMeters<0?displayName:displayName+" · arrivo alternativo ("+alternativeMeters+" m circa)";}
    }
    private final Context context;
    private final String base;
    private final boolean offline,embedded;
    private final String profile;
    TripRouting(Context c){context=c.getApplicationContext();base=endpoint(c);offline=offline(c);embedded=embedded(c);profile=TripLogic.profile(c.getSharedPreferences("trip_private",Context.MODE_PRIVATE).getInt("trip_policy",0));}
    static boolean embedded(Context c){return offline(c)&&c.getSharedPreferences("trip_private",Context.MODE_PRIVATE).getBoolean("routing_embedded",true);}
    static boolean offline(Context c){return c.getSharedPreferences("trip_private",Context.MODE_PRIVATE).getBoolean("routing_brouter",true);}
    static String attribution(Context c){return embedded(c)?"Percorsi: BRouter integrato · © OpenStreetMap contributors":offline(c)?"Percorsi: BRouter offline · © OpenStreetMap contributors":BASE.equals(endpoint(c))?"Percorsi: "+CREDIT:"Percorsi: OSRM dedicato · © OpenStreetMap contributors";}
    static String endpoint(Context c){String saved=c.getSharedPreferences("trip_private",Context.MODE_PRIVATE).getString("routing_endpoint","");try{return saved.isEmpty()?BASE:validateEndpoint(saved);}catch(Exception e){return BASE;}}
    static String validateEndpoint(String value)throws Exception{
        String s=value.trim();if(s.isEmpty())return BASE;
        URI u=new URI(s);String host=u.getHost();String path=u.getPath();
        if(!"https".equalsIgnoreCase(u.getScheme())||host==null||u.getUserInfo()!=null||u.getQuery()!=null||u.getFragment()!=null||path==null||!path.endsWith("/route/v1/driving/"))throw new IOException("Usa un endpoint HTTPS OSRM che termini con /route/v1/driving/.");
        String lower=host.toLowerCase(Locale.ROOT);while(lower.endsWith("."))lower=lower.substring(0,lower.length()-1);
        if(lower.equals("openstreetmap.de")||lower.endsWith(".openstreetmap.de")||lower.equals("project-osrm.org")||lower.endsWith(".project-osrm.org"))throw new IOException("Per il server pubblico usa la modalità beta.");
        return u.toASCIIString();
    }
    static int remaining(Context context){android.content.SharedPreferences prefs=context.getSharedPreferences("trip_private",Context.MODE_PRIVATE);String day=new java.text.SimpleDateFormat("yyyy-MM-dd",Locale.ITALY).format(new Date());return day.equals(prefs.getString("routing_request_day",""))?Math.max(0,DAILY_REQUESTS-prefs.getInt("routing_request_count",0)):DAILY_REQUESTS;}
    private static synchronized void slot(Context context,boolean community)throws Exception{
        long now=android.os.SystemClock.elapsedRealtime();
        if(now<blockedUntil)throw new IOException("Limite richieste del servizio raggiunto. Riprova più tardi.");
        if(now<nextRequest)Thread.sleep(nextRequest-now);
        if(Thread.currentThread().isInterrupted())throw new InterruptedException();
        android.content.SharedPreferences prefs=context.getSharedPreferences("trip_private",Context.MODE_PRIVATE);
        String day=new java.text.SimpleDateFormat("yyyy-MM-dd",Locale.ITALY).format(new Date());
        int count=day.equals(prefs.getString("routing_request_day",""))?prefs.getInt("routing_request_count",0):0;
        if(community){if(count>=DAILY_REQUESTS)throw new IOException("Limite richieste beta: 60 al giorno. Usa percorsi già in cache oppure riprova domani. Un server OSRM dedicato è configurabile in Informazioni e fonti.");
        prefs.edit().putString("routing_request_day",day).putInt("routing_request_count",count+1).apply();}
        nextRequest=android.os.SystemClock.elapsedRealtime()+REQUEST_SPACING;
    }
    private static synchronized void backoff(){blockedUntil=android.os.SystemClock.elapsedRealtime()+5L*60*1000;}
    private JSONObject request(String suffix)throws Exception{
        slot(context,BASE.equals(base));
        HttpURLConnection c=(HttpURLConnection)new URL(base+suffix).openConnection();
        try{
            c.setConnectTimeout(12000);c.setReadTimeout(18000);c.setInstanceFollowRedirects(false);c.setUseCaches(false);
            c.setRequestProperty("Accept","application/json");
            c.setRequestProperty("User-Agent","Rifornimento/1.69 (+https://github.com/mdo-video/Rifornimento)");
            int code=c.getResponseCode();
            if(code==429||code==403){backoff();throw new IOException("Limite richieste del servizio raggiunto. Riprova più tardi.");}
            if(code!=200&&code!=400)throw new IOException("Servizio percorso non disponibile (HTTP "+code+").");
            InputStream in=code==200?c.getInputStream():c.getErrorStream();
            if(in==null)throw new IOException("Percorso non disponibile.");
            try{ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] buf=new byte[16384];int n;while((n=in.read(buf))!=-1){if(Thread.currentThread().isInterrupted())throw new IOException("Calcolo annullato");if(out.size()+n>8*1024*1024)throw new IOException("Risposta troppo grande");out.write(buf,0,n);}return new JSONObject(out.toString("UTF-8"));}finally{in.close();}
        }finally{c.disconnect();}
    }
    private static boolean italy(double a,double b){return a>=35&&a<=48&&b>=6&&b<=19;}
    List<Place> search(String query)throws Exception{
        List<Place> out=new ArrayList<Place>();
        String[] parts=query.trim().split("\\s*[,;]\\s*");
        if(parts.length==2)try{
            double a=Double.parseDouble(parts[0]),b=Double.parseDouble(parts[1]);
            if(italy(a,b)){out.add(new Place(query,a,b));return out;}
        }catch(NumberFormatException ignored){}
        if(!Geocoder.isPresent())throw new IOException("Ricerca indirizzi Android non disponibile. Inserisci coordinate latitudine, longitudine.");
        Geocoder geo=new Geocoder(context,Locale.ITALY);
        List<Address> rows=geo.getFromLocationName(query+", Italia",5,35,6,48,19);
        if(rows!=null)for(Address ad:rows){
            if(!ad.hasLatitude()||!ad.hasLongitude()||!italy(ad.getLatitude(),ad.getLongitude()))continue;
            String label=ad.getAddressLine(0);if(label==null||label.trim().isEmpty())label=query;
            boolean duplicate=false;for(Place p:out)if(Fuel.haversine(p.point.lat,p.point.lng,ad.getLatitude(),ad.getLongitude())<.015)duplicate=true;
            boolean city=TripLogic.localityQuery(query,ad.getLocality());
            if(!duplicate)out.add(new Place(label,ad.getLatitude(),ad.getLongitude(),city,city?ad.getLocality():label,-1));
        }
        return out;
    }
    private File cacheFile(String suffix)throws Exception{
        File dir=new File(context.getCacheDir(),"trip-routes");
        if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException("Cache non disponibile");
        byte[] digest=java.security.MessageDigest.getInstance("SHA-256").digest(suffix.getBytes("UTF-8"));
        StringBuilder name=new StringBuilder();for(byte n:digest)name.append(String.format(Locale.US,"%02x",n&255));
        return new File(dir,name+".json");
    }
    private JSONObject readCache(String suffix){
        try{
            File file=cacheFile(suffix);long age=System.currentTimeMillis()-file.lastModified();
            if(!file.isFile()||age<0||age>CACHE_AGE||file.length()>4*1024*1024)return null;
            ByteArrayOutputStream out=new ByteArrayOutputStream();
            try(InputStream in=new FileInputStream(file)){byte[] buf=new byte[8192];int n;while((n=in.read(buf))!=-1)out.write(buf,0,n);}
            return new JSONObject(out.toString("UTF-8"));
        }catch(Exception e){return null;}
    }
    private void saveCache(String suffix,JSONObject root){
        synchronized(DISK_CACHE_LOCK){try{
            byte[] data=root.toString().getBytes("UTF-8");if(data.length>4*1024*1024)return;
            File file=cacheFile(suffix),tmp=File.createTempFile("route-",".tmp",file.getParentFile());
            try{
                try(FileOutputStream out=new FileOutputStream(tmp)){out.write(data);}
                if(!tmp.renameTo(file))return;
            }finally{tmp.delete();}
            File[] files=file.getParentFile().listFiles();if(files==null)return;
            Arrays.sort(files,new Comparator<File>(){public int compare(File a,File b){return Long.compare(b.lastModified(),a.lastModified());}});
            int kept=0;long bytes=0;
            for(File f:files)if(f.getName().endsWith(".json")){
                long age=System.currentTimeMillis()-f.lastModified();
                if(age<0||age>CACHE_AGE||kept>=40||bytes+f.length()>32L*1024*1024)f.delete();
                else{kept++;bytes+=f.length();}
            }
        }catch(Exception ignored){}}
    }
    private TripLogic.Route memory(String key){
        Cached c=routes.get(key);if(c==null)return null;
        long age=System.currentTimeMillis()-c.time;if(age>=0&&age<CACHE_AGE)return c.route;
        routes.remove(key);cachedPoints-=c.route.points.size();return null;
    }
    private void remember(String key,TripLogic.Route route){
        if(route.points.size()>80000)return;
        Cached old=routes.remove(key);if(old!=null)cachedPoints-=old.route.points.size();
        routes.put(key,new Cached(route));cachedPoints+=route.points.size();
        while(routes.size()>24||cachedPoints>80000){String first=routes.keySet().iterator().next();cachedPoints-=routes.remove(first).route.points.size();}
    }
    private static String coordinate(TripLogic.Point p){return String.format(Locale.US,"%.6f,%.6f",p.lng,p.lat);}
    interface LegProgress{void completed(int done,int total);}
    TripLogic.Route route(TripLogic.Point... points)throws Exception{return routeWithProgress(null,points);}
    TripLogic.Route routeWithProgress(LegProgress callback,TripLogic.Point... points)throws Exception{
        TripLogic.Route result=routeInternal(callback,points);
        if(!offline&&callback!=null)callback.completed(points.length-1,points.length-1);
        return result;
    }
    private TripLogic.Route routeInternal(LegProgress callback,TripLogic.Point... points)throws Exception{
        if(points.length<2||points.length>MAX_POINTS)throw new IOException("Percorso non valido");
        StringBuilder coords=new StringBuilder(),radii=new StringBuilder();
        for(int i=0;i<points.length;i++){
            if(!italy(points[i].lat,points[i].lng))throw new IOException("Percorso non valido");
            if(i>0){coords.append(';');radii.append(';');}
            coords.append(coordinate(points[i]));radii.append(i>0&&i<points.length-1?"80":"350");
        }
        if(offline)return offlineRoute(callback,points);
        String suffix=coords+"?overview=full&geometries=geojson&steps=false&alternatives=false&generate_hints=false&radiuses="+radii+"&continue_straight=false";
        String key=BASE.equals(base)?suffix:base+"|"+suffix;
        TripLogic.Route cached=memory(key);if(cached!=null)return cached;
        JSONObject root=readCache(key);
        if(root!=null){
            try{TripLogic.Route parsed=parseRoute(root,points.length);remember(key,parsed);return parsed;}catch(Exception e){try{cacheFile(key).delete();}catch(Exception ignored){}}
        }
        root=request(suffix);
        TripLogic.Route result=parseRoute(root,points.length);
        saveCache(key,root);
        remember(key,result);
        return result;
    }
    // Local recovery never changes the requested destination without confirmation.
    // City-centre searches allow a wider radius than precise addresses.
    Place recoverArrival(Place from,Place target,boolean round,LegProgress callback)throws Exception{
        if(!embedded)throw new IOException("BRouter: recupero disponibile solo nel motore integrato.");
        List<TripLogic.Point> candidates=target.locality?TripLogic.cityArrival(target.point):TripLogic.nearbyArrival(target.point);int checked=0;
        for(TripLogic.Point point:candidates){
            if(Thread.currentThread().isInterrupted())throw new InterruptedException();
            if(callback!=null)callback.completed(checked,candidates.size());
            try{
                if(!italy(point.lat,point.lng)||!new File(EmbeddedRouting.segments(context),EmbeddedRouting.tile(point)).isFile())continue;
                TripLogic.Route out=route(from.point,point);
                TripLogic.Point road=out.points.get(out.points.size()-1);
                if(!TripLogic.acceptableArrival(target.point,point,road,target.locality))continue;
                if(round){
                    TripLogic.Route back=route(point,from.point);
                    if(!TripLogic.acceptableArrival(target.point,point,back.points.get(0),target.locality))continue;
                }
                int meters=(int)Math.round(Fuel.haversine(target.point.lat,target.point.lng,point.lat,point.lng)*1000);
                return new Place(target.label+" · arrivo alternativo ("+meters+" m circa)",point.lat,point.lng,false,target.displayName,meters);
            }catch(RoutingFailure e){
                if(e.kind==RoutingFailure.MEMORY||e.kind==RoutingFailure.TIMEOUT||e.kind==RoutingFailure.DAMAGED||e.kind==RoutingFailure.MISSING||e.kind==RoutingFailure.UNKNOWN)throw e;
            }catch(IOException e){
                if(!"BRouter: punto troppo distante dalla strada.".equals(e.getMessage()))throw e;
            }finally{checked++;if(callback!=null)callback.completed(checked,candidates.size());}
        }
        return null;
    }
    private TripLogic.Route offlineRoute(LegProgress callback,TripLogic.Point[] points)throws Exception{
        List<TripLogic.Route> legs=new ArrayList<TripLogic.Route>();
        for(int i=0;i<points.length-1;i++){
            if(Thread.currentThread().isInterrupted())throw new InterruptedException();
            String key=(embedded?"embedded-"+EmbeddedRouting.VERSION+"-"+profile+"-v2-"+RoutingMapStore.revision(context)+"|":"brouter-car-fast-v2|")+coordinate(points[i])+";"+coordinate(points[i+1]);
            JSONObject root=null;TripLogic.Route leg=memory(key);boolean fetched=false;
            if(leg==null){root=readCache(key);if(root!=null)try{leg=parseRoute(root,2);}catch(Exception e){try{cacheFile(key).delete();}catch(Exception ignored){}}}
            if(leg==null){root=embedded?EmbeddedRouting.leg(context,points[i],points[i+1],profile):BRouterRouting.leg(context,points[i],points[i+1]);leg=parseRoute(root,2);fetched=true;}
            double startLimit=i==0?.35:.08,endLimit=i==points.length-2?.35:.08;
            if(Fuel.haversine(points[i].lat,points[i].lng,leg.points.get(0).lat,leg.points.get(0).lng)>startLimit)throw new RoutingFailure(RoutingFailure.START,"","aggancio iniziale oltre la distanza consentita","partenza troppo distante dalla strada utilizzabile.");
            if(Fuel.haversine(points[i+1].lat,points[i+1].lng,leg.points.get(leg.points.size()-1).lat,leg.points.get(leg.points.size()-1).lng)>endLimit)throw new RoutingFailure(RoutingFailure.END,"","aggancio finale oltre la distanza consentita","destinazione troppo distante dalla strada utilizzabile.");
            if(fetched)saveCache(key,root);remember(key,leg);
            legs.add(leg);if(callback!=null)callback.completed(i+1,points.length-1);
        }
        return TripLogic.joinLegs(legs);
    }
    private static TripLogic.Route parseRoute(JSONObject root,int count)throws Exception{
        if(!"Ok".equals(root.optString("code")))throw new IOException("Percorso non disponibile.");
        JSONObject route=root.getJSONArray("routes").getJSONObject(0);
        JSONArray coordsOut=route.getJSONObject("geometry").getJSONArray("coordinates"),segments=route.getJSONArray("legs");
        List<TripLogic.Point> geometry=new ArrayList<TripLogic.Point>();for(int i=0;i<coordsOut.length();i++){JSONArray p=coordsOut.getJSONArray(i);double lat=p.getDouble(1),lng=p.getDouble(0);if(!Double.isFinite(lat)||!Double.isFinite(lng)||Math.abs(lat)>90||Math.abs(lng)>180)throw new IOException("Percorso non valido: coordinate");geometry.add(new TripLogic.Point(lat,lng));}
        double[] km=new double[segments.length()],minutes=new double[km.length];
        for(int i=0;i<km.length;i++){km[i]=segments.getJSONObject(i).getDouble("distance")/1000;minutes[i]=segments.getJSONObject(i).getDouble("duration")/60;if(!(km[i]>=0)||!Double.isFinite(km[i])||!Double.isFinite(minutes[i])||minutes[i]<0)throw new IOException("Percorso non valido");}
        double total=route.getDouble("distance")/1000,time=route.getDouble("duration")/60;
        if(!TripLogic.validRouteShape(count,km.length,geometry.size(),total,time))throw new IOException("Percorso non valido");
        double sum=0,duration=0;for(int i=0;i<km.length;i++){sum+=km[i];duration+=minutes[i];}
        if(Math.abs(sum-total)>Math.max(.05,total*.001)||Math.abs(duration-time)>Math.max(.1,time*.001))throw new IOException("Percorso non valido: totali incoerenti");
        double toll=route.optDouble("toll_km",Double.NaN);
        if(!Double.isFinite(toll)||toll<0||toll>total+.1)toll=Double.NaN;
        return new TripLogic.Route(geometry,total,time,km,minutes,toll);
    }
}
