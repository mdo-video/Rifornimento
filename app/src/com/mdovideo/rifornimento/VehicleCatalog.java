package com.mdovideo.rifornimento;
import java.util.*;
import java.io.*;
import java.text.Normalizer;
import android.content.Context;
/** Offline catalog, imported from supplied vehicle-data-csv archive. */
final class VehicleCatalog {
 static final class Car {
  String name,year,cc,power,fuel; double consumption;
  public String toString(){return name+"\n"+year+" · "+fuel+" · "+power+" CV · "+cc+" cm³";}
  int fuelIndex(){String x=fuel==null?"":fuel.trim().toLowerCase(Locale.ROOT); if(x.equals("gasolio")||x.equals("diesel"))return 1; if(x.equals("benzina"))return 0; if(x.equals("gpl"))return 2; if(x.equals("metano"))return 3; return -1;}
 }
 static final java.util.regex.Pattern MARKS=java.util.regex.Pattern.compile("\\p{M}"), SEP=java.util.regex.Pattern.compile("[^\\p{L}\\p{N}.]+"), YEAR=java.util.regex.Pattern.compile("(?:19|20)\\d{2}");
 static String norm(String s){return SEP.matcher(MARKS.matcher(Normalizer.normalize(s,Normalizer.Form.NFD)).replaceAll("").toLowerCase(Locale.ROOT)).replaceAll(" ").trim();}
 static int number(String s){try{return Integer.parseInt(s);}catch(Exception e){return 0;}}
 // Strict exact name/engine/year/fuel matching. Conflicting rows are not averaged.
 static double exactConsumption(InputStream stream,String model,String details,int fuel)throws IOException{
  TankCatalog.Spec spec=TankCatalog.Spec.parse(details);if(spec==null||spec.hp<=0){stream.close();return 0;}
  String target=norm(model);double found=0;
  try(BufferedReader reader=new BufferedReader(new InputStreamReader(stream,"UTF-8"))){String line;
   while((line=reader.readLine())!=null){
    if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
    String[] r=line.split("\t",-1);if(r.length<10||!norm(r[0]+" "+r[1]).equals(target))continue;
    int start=number(r[2]),end=number(r[3]);
    if(start<=0||spec.start<start||(end>0&&spec.end>end)||number(r[4])!=spec.cc||number(r[5])!=spec.hp)continue;
    Car car=new Car();car.fuel=r[6];if(car.fuelIndex()!=fuel)continue;
    double v;try{v=Double.parseDouble(r[7]);}catch(Exception ex){continue;}
    if(!Double.isFinite(v)||v<=0||v>50)continue;
    if(found>0&&Math.abs(found-v)>.05)return 0;
    found=v;
   }
  }return found;
 }
 static List<Car> search(Context context,String query) throws IOException {
  return search(context.getAssets().open("vehicles.tsv"),query);
 }
 static List<Car> search(InputStream stream,String query) throws IOException {
  List<Car> out=new ArrayList<Car>(); Map<String,Car> seen=new LinkedHashMap<>();Set<String> conflicts=new HashSet<>();
  String[] tokens=norm(query).split(" +"); int year=0; List<String> words=new ArrayList<String>(); for(String t:tokens)if(YEAR.matcher(t).matches())year=number(t);else words.add(t);
  try(BufferedReader reader=new BufferedReader(new InputStreamReader(stream,"UTF-8"))){String line;
   while((line=reader.readLine())!=null){if(Thread.currentThread().isInterrupted())break;String[] r=line.split("\t",-1);if(r.length<10)continue;
    int start=number(r[2]),end=number(r[3]);if(year>0&&(start==0||year<start||(end>0&&year>end)))continue;
    String hay=r.length>10?r[10]:norm(r[0]+" "+r[1]+" "+r[4]+" "+r[5]+" "+r[6]+" "+r[8]+" "+r[9]);boolean ok=true;
    for(String t:words)if(!hay.contains(t)){ok=false;break;}if(!ok)continue;
    Car c=new Car();c.name=r[0]+" "+r[1];c.year=year>0?String.valueOf(year):r[2]+(r[3].isEmpty()?"–":"–"+r[3]);c.cc=r[4].isEmpty()?"—":r[4];c.power=r[5].isEmpty()?"—":r[5];c.fuel=r[6];try{c.consumption=Double.parseDouble(r[7]);}catch(Exception e){}
    if(!Double.isFinite(c.consumption)||c.consumption<=0||c.consumption>50)c.consumption=0;
    String key=norm(c.name)+"|"+c.year+"|"+c.cc+"|"+c.power+"|"+c.fuelIndex();
    Car previous=seen.get(key);
    if(previous==null){seen.put(key,c);out.add(c);}
    else if(!conflicts.contains(key)){
     if(previous.consumption>0&&c.consumption>0&&Math.abs(previous.consumption-c.consumption)>.05){previous.consumption=0;conflicts.add(key);}
     else if(previous.consumption<=0&&c.consumption>0)previous.consumption=c.consumption;
    }
   }
  }
  Collections.sort(out,new Comparator<Car>(){public int compare(Car a,Car b){int x=a.name.compareToIgnoreCase(b.name);return x!=0?x:a.year.compareTo(b.year);}});
  return out.size()>200?new ArrayList<Car>(out.subList(0,200)):out;
 }
}
