package com.mdovideo.rifornimento;
import java.io.*;
import java.net.*;
import java.util.*;
import org.json.*;
/** On-demand EEA registration lookup. No VIN, plate, GPS or profile identifiers are sent. */
final class EeaVehicleCatalog {
 static final String CREDIT="EEA · immatricolazioni europee · CC BY 4.0";
 private static final String TABLE="[CO2Emission].[latest].[co2cars]";
 private static final String URL="https://discodata.eea.europa.eu/sql";
 private static JSONArray get(String sql)throws Exception{
  java.net.URL u=new URL(URL+"?query="+URLEncoder.encode(sql,"UTF-8")+"&p=1&nrOfHits=250");
  HttpURLConnection c=(HttpURLConnection)u.openConnection();
  c.setConnectTimeout(10000);c.setReadTimeout(18000);c.setInstanceFollowRedirects(false);
  c.setRequestProperty("Accept","application/json");
  try{
   if(c.getResponseCode()!=200)throw new IOException("EEA HTTP "+c.getResponseCode());
   ByteArrayOutputStream out=new ByteArrayOutputStream();
   try(InputStream in=c.getInputStream()){byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1){if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();if(out.size()+n>1500000)throw new IOException("Risposta EEA troppo grande");out.write(b,0,n);}}
   JSONArray rows=new JSONObject(out.toString("UTF-8")).optJSONArray("results");
   if(rows==null)throw new IOException("Formato EEA non disponibile");
   return rows;
  }finally{c.disconnect();}
 }
 private static String col(JSONObject schema,String... names)throws IOException{
  for(String name:names){Iterator<String> it=schema.keys();while(it.hasNext()){String k=it.next();if(k.equalsIgnoreCase(name)&&k.matches("[A-Za-z0-9 ()_/.-]+"))return "["+k+"]";}}
  throw new IOException("Schema EEA aggiornato: "+names[0]);
 }
 private static volatile String[] columns;
 private static String[] schema()throws Exception{
  String[] cached=columns;if(cached!=null)return cached;
  JSONArray rows=get("SELECT TOP 1 * FROM "+TABLE);JSONObject s=rows.optJSONObject(0);if(s==null)throw new IOException("Schema EEA non disponibile");
  return columns=new String[]{col(s,"Mk","Make"),col(s,"Cn","Commercial Name"),col(s,"year"),col(s,"ec (cm3)","ec","Engine capacity"),col(s,"ep (KW)","ep","Engine power"),col(s,"Ft","Fuel type"),col(s,"Status")};
 }
 static List<VehicleCatalog.Car> search(String text)throws Exception{
  VehicleCatalog.Query q=new VehicleCatalog.Query(text);
  if(q.year>0&&q.year<2010)throw new IOException("EEA disponibile dal 2010. Per auto precedenti usa il catalogo locale.");
  if(q.generation!=null)throw new IOException("Il catalogo EEA non identifica i codici di carrozzeria: usa la ricerca locale.");
  if(q.words.size()<2||q.words.size()>8)throw new IOException("Inserisci marca e modello (es. Fiat Panda 2024)");
  int latest=Calendar.getInstance().get(Calendar.YEAR);
  int from=q.year>0?q.year:latest-5,to=q.year>0?q.year:latest;
  if(from<2010||to>latest)throw new IOException("Archivio EEA dal 2010: verifica anno");
  String[] c=schema();
  StringBuilder sql=new StringBuilder("SELECT DISTINCT TOP 250 ").append(c[0]).append(" AS make,").append(c[1]).append(" AS model,").append(c[2]).append(" AS yr,").append(c[3]).append(" AS cc,").append(c[4]).append(" AS kw,").append(c[5]).append(" AS fuel FROM ").append(TABLE).append(" WHERE ").append(c[2]).append(" BETWEEN ").append(from).append(" AND ").append(to).append(" AND ").append(c[6]).append(" = 'F'");
  // Only short normalized make/model tokens; numeric technical filters are applied locally.
  for(String w:q.words){
   if(!w.matches("[a-z0-9.]{1,32}"))throw new IOException("Usa marca e modello senza dati personali");
   sql.append(" AND LOWER(CONCAT(").append(c[0]).append(",' ',").append(c[1]).append(")) LIKE '%").append(w).append("%'");
  }
  sql.append(" ORDER BY yr DESC,make,model,cc,kw,fuel");
  JSONArray rows=get(sql.toString());List<VehicleCatalog.Car> out=new ArrayList<>();
  for(int i=0;i<rows.length();i++){
   JSONObject r=rows.optJSONObject(i);if(r==null)continue;
   VehicleCatalog.Car car=fromRow(r);
   if(car==null)continue;
   int year=VehicleCatalog.number(car.year);
   car.score=q.score(car,"",year,year);
   if(car.score>=0)out.add(car);
  }
  return VehicleCatalog.merge(out,Collections.emptyList());
 }
 private static String label(String s){return s.replaceAll("[\\p{Cntrl}]"," ").trim();}
 static VehicleCatalog.Car fromRow(JSONObject r){
  String make=label(r.optString("make","")),model=label(r.optString("model",""));
  if(make.isEmpty()||model.isEmpty()||make.length()>80||model.length()>150||make.equalsIgnoreCase("null")||model.equalsIgnoreCase("null"))return null;
  int y=r.optInt("yr",0),cc=r.optInt("cc",0);double kw=r.optDouble("kw",0);
  if(y<2010||y>2100||cc<=0||cc>15000||!Double.isFinite(kw)||kw<=0||kw>2000)return null;
  String f=r.optString("fuel","").trim().toLowerCase(Locale.ROOT);
  String fuel;switch(f){
   case "petrol":case "gasoline":fuel="Benzina";break;
   case "diesel":fuel="Diesel";break;
   case "lpg":case "petrol/lpg":case "lpg/petrol":fuel="GPL";break;
   case "ng":case "cng":case "natural gas":case "petrol/ng":case "petrol/cng":fuel="Metano";break;
   default:return null; // No EV/PHEV guesses; four existing fuel types only.
  }
  VehicleCatalog.Car c=new VehicleCatalog.Car();c.name=make+" "+model;c.year=""+y;c.cc=""+cc;c.power=""+Math.round(kw*1.3596216);c.fuel=fuel;c.source=CREDIT;c.consumption=0;return c;
 }
}
