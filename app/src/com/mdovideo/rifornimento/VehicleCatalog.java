package com.mdovideo.rifornimento;
import java.util.*;
import java.io.*;
import java.text.Normalizer;
import android.content.Context;
/** Offline catalog, imported from supplied vehicle-data-csv archive. */
final class VehicleCatalog {
 static final class Car {
  String name,year,cc,power,fuel,source="Catalogo locale"; double consumption; int score;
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
 // Verified BMW body codes joined to the original catalog's body label and period.
 // Codes never manufacture a trim or override year/fuel/power constraints.
 static final class Generation {
  final String code,family,body;final int first,last;
  Generation(String c,String f,String b,int a,int z){code=c;family=f;body=b;first=a;last=z;}
  boolean matches(Car car,String extra,int start,int end){
   String n=alias(car.name),e=alias(extra);
   if(!n.startsWith(family+" ")&&!n.equals(family))return false;
   if(start<=0||start>last||(end>0&&end<first))return false;
   if(code.equals("e87")&&start>=2011||code.equals("f20")&&start<2011)return false;
   if(code.equals("e81")&&start>=2012||code.equals("f21")&&start<2012)return false;
   if((" "+n+" "+e+" ").contains(" "+code+" "))return true;
   // An exact model family plus source body label is required. Tank-only
   // rows without body information are not promoted to a chassis match.
   if(e.isEmpty())return false;
   if(body.equals("five")){
    return e.matches(".*\\b1 series\\b.*")&&!e.matches(".*\\b(?:3 doors|3 door|coupe|cabriolet|convertible|gran coupe|touring)\\b.*");
   }
   return e.contains(body);
  }
 }
 static final Generation[] GENERATIONS={
  new Generation("e87","bmw 1 series","five",2004,2011),
  new Generation("e81","bmw 1 series","3 door",2007,2011),
  new Generation("e82","bmw 1 series","coupe",2007,2013),
  new Generation("e88","bmw 1 series","cabriolet",2008,2013),
  new Generation("f20","bmw 1 series","five",2011,2019),
  new Generation("f21","bmw 1 series","3 door",2012,2019),
  new Generation("e90","bmw 3 series","sedan",2005,2012),
  new Generation("e91","bmw 3 series","touring",2005,2012),
  new Generation("e92","bmw 3 series","coupe",2006,2013),
  new Generation("e93","bmw 3 series","cabriolet",2007,2013)
 };
 static Generation generation(String token){for(Generation g:GENERATIONS)if(g.code.equals(token))return g;return null;}
 static final class Query {
  final List<String> words=new ArrayList<>();int year,cc,hp,fuel=-1;double litres;Generation generation;boolean incompatible;
  Query(String input){
   String q=alias(input==null?"":input.replaceAll("(?<=\\d),(?=\\d)","."));
   java.util.regex.Matcher m=java.util.regex.Pattern.compile("\\b(\\d{2,4})\\s*(cv|hp|ps|kw|cm3|cc)\\b").matcher(q);
   StringBuffer sb=new StringBuffer();
   while(m.find()){int n=number(m.group(1));String unit=m.group(2);if(unit.equals("cc")||unit.equals("cm3"))cc=n;else hp=unit.equals("kw")?(int)Math.round(n*1.3596216):n;m.appendReplacement(sb," ");}
   m.appendTail(sb);
   for(String t:sb.toString().trim().split(" +")){
    if(t.isEmpty())continue;
    int n=number(t);
    if(YEAR.matcher(t).matches()&&n>=1900&&n<=2100)year=n;
    else if(generation(t)!=null){Generation g=generation(t);if(generation!=null&&generation!=g)incompatible=true;generation=g;}
    else if(t.equals("benzina"))fuel=0;else if(t.equals("diesel"))fuel=1;else if(t.equals("gpl"))fuel=2;else if(t.equals("metano"))fuel=3;
    else if(t.matches("[0-9]\\.[0-9]{1,2}l?")){litres=Double.parseDouble(t.replace("l",""));}
    else if(!Arrays.asList("anno","motore","motorizzazione","cv","hp","ps","kw","cc","cm3").contains(t))words.add(t);
   }
   if(generation!=null){for(String token:generation.family.split(" "))if(!words.contains(token))words.add(token);}
  }
  int score(Car c,String extra,int start,int end){
   if(incompatible||generation!=null&&(year>0&&(year<generation.first||year>generation.last)||!generation.matches(c,extra,start,end)))return -1;
   if(year>0&&(start<=0||year<start||(end>0&&year>end)))return -1;
   if(fuel>=0&&fuel!=c.fuelIndex())return -1;
   int capacity=number(c.cc),power=number(c.power);
   if(cc>0&&capacity!=cc)return -1;
   if(hp>0&&(power<=0||Math.abs(hp-power)>1))return -1;
   if(litres>0&&(capacity<=0||Math.abs(Math.round(capacity/100.0)/10.0-litres)>.051))return -1;
   String name=alias(c.name),hay=alias(c.name+" "+extra);
   Set<String> n=new HashSet<>(Arrays.asList(name.split(" +"))),all=new HashSet<>(Arrays.asList(hay.split(" +")));
   int score=0,typos=0;
   for(String word:words){
    if(n.contains(word)){score+=14;continue;}
    if(all.contains(word)){score+=10;continue;}
    boolean prefix=false,near=false;
    for(String t:all){
     if(word.length()>=3&&t.startsWith(word)&&!word.matches("\\d+"))prefix=true;
     if(word.length()>=4&&t.length()>=4&&!word.matches(".*\\d.*")&&!t.matches(".*\\d.*")&&oneEdit(word,t))near=true;
    }
    if(prefix){score+=5;continue;}
    if(near&&++typos<=1){score+=1;continue;}
    return -1;
   }
   if(words.isEmpty())return -1;
   if(name.startsWith(String.join(" ",words)+" ")||name.equals(String.join(" ",words)))score+=8;
   if(hp>0&&hp==power)score+=3;
   return score;
  }
 }
 static String alias(String s){
  return norm(s==null?"":s).replaceAll("\\bvw\\b","volkswagen").replaceAll("\\bmercedes(?: benz)?\\b","mercedes benz")
   .replaceAll("\\bbmw serie ([1-8])\\b","bmw $1 series").replaceAll("\\balfaromeo\\b","alfa romeo").replaceAll("\\blandrover\\b","land rover").replaceAll("\\bskoda auto\\b","skoda")
   .replaceAll("\\btwin air\\b","twinair").replaceAll("\\b(tdi|t d i)\\b","tdi")
   .replaceAll("\\b(gasolio)\\b","diesel").replaceAll("\\b(petrol|gasoline)\\b","benzina").replaceAll("\\b(lpg)\\b","gpl").replaceAll("\\b(cng|methane)\\b","metano").replaceAll("\\s+"," ").trim();
 }
 private static boolean oneEdit(String a,String b){
  if(Math.abs(a.length()-b.length())>1)return false;
  int i=0,j=0,errors=0;
  while(i<a.length()&&j<b.length()){
   if(a.charAt(i)==b.charAt(j)){i++;j++;continue;}
   if(++errors>1)return false;
   if(a.length()==b.length()){
    if(i+1<a.length()&&a.charAt(i)==b.charAt(j+1)&&a.charAt(i+1)==b.charAt(j)){i+=2;j+=2;}
    else{i++;j++;}
   }else if(a.length()>b.length())i++;else j++;
  }
  return errors+(a.length()-i)+(b.length()-j)<=1;
 }
 static List<Car> search(Context context,String query) throws IOException {
  List<Car> primary=search(context.getAssets().open("vehicles.tsv"),query);
  List<Car> extra=Collections.emptyList();
  try{extra=searchTanks(CatalogFiles.open(context,CatalogFiles.TANKS),query);}catch(IOException ignored){}
  return merge(primary,extra);
 }
 static String identity(Car c){return alias(c.name)+"|"+c.year+"|"+c.cc+"|"+c.power+"|"+c.fuelIndex();}
 static List<Car> merge(List<Car> first,List<Car> second){
  Map<String,Car> all=new LinkedHashMap<>();
  for(Car c:first)all.put(identity(c),c);
  for(Car c:second)if(!all.containsKey(identity(c)))all.put(identity(c),c);
  List<Car> out=new ArrayList<>(all.values());
  Collections.sort(out,(x,y)->{int rank=Integer.compare(y.score,x.score);if(rank!=0)return rank;int source=Boolean.compare(!"Catalogo locale".equals(x.source),!"Catalogo locale".equals(y.source));if(source!=0)return source;int name=x.name.compareToIgnoreCase(y.name);return name!=0?name:y.year.compareTo(x.year);});
  return out.size()>200?new ArrayList<>(out.subList(0,200)):out;
 }
 static List<Car> search(InputStream stream,String query)throws IOException{
  Query q=new Query(query);Map<String,Car> seen=new LinkedHashMap<>();Set<String> conflicts=new HashSet<>();
  try(BufferedReader reader=new BufferedReader(new InputStreamReader(stream,"UTF-8"))){String line;
   while((line=reader.readLine())!=null){
    if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
    String[] r=line.split("\\t",-1);if(r.length<10)continue;
    int start=number(r[2]),end=number(r[3]);
    Car c=new Car();c.name=r[0]+" "+r[1];c.year=q.year>0?String.valueOf(q.year):r[2]+(r[3].isEmpty()?"–":"–"+r[3]);c.cc=r[4].isEmpty()?"—":r[4];c.power=r[5].isEmpty()?"—":r[5];c.fuel=r[6];
    if(c.fuelIndex()<0)continue;
    c.score=q.score(c,r[8]+" "+r[9],start,end);if(c.score<0)continue;
    if(q.generation!=null)c.source="Catalogo locale · "+q.generation.code.toUpperCase(Locale.ROOT);
    try{c.consumption=Double.parseDouble(r[7]);}catch(Exception ignored){}
    if(!Double.isFinite(c.consumption)||c.consumption<=0||c.consumption>50)c.consumption=0;
    String key=identity(c);Car previous=seen.get(key);
    if(previous==null)seen.put(key,c);
    else if(!conflicts.contains(key)){
     if(previous.consumption>0&&c.consumption>0&&Math.abs(previous.consumption-c.consumption)>.05){previous.consumption=0;conflicts.add(key);}
     else if(previous.consumption<=0&&c.consumption>0)previous.consumption=c.consumption;
    }
   }
  }
  return merge(new ArrayList<>(seen.values()),Collections.emptyList());
 }
 static List<Car> searchTanks(InputStream stream,String query)throws IOException{
  Query q=new Query(query);List<Car> out=new ArrayList<>();
  try(BufferedReader reader=new BufferedReader(new InputStreamReader(stream,"UTF-8"))){String line;
   while((line=reader.readLine())!=null){
    if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
    String[] r=line.split("\\t",-1);if(r.length!=7)continue;int f=number(r[5]);
    if(!r[5].matches("[0-3]"))continue;
    int start=number(r[1]),end=number(r[2]);if(start<=0||end<start||number(r[3])<=0||number(r[4])<=0)continue;
    Car c=new Car();c.name=r[0];c.year=q.year>0?String.valueOf(q.year):start+"–"+end;c.cc=r[3];c.power=r[4];c.fuel=new String[]{"Benzina","Diesel","GPL","Metano"}[f];c.source="Archivio serbatoi";c.score=q.score(c,"",start,end);
    if(c.score>=0)out.add(c);
   }
  }
  return merge(out,Collections.emptyList());
 }
}
