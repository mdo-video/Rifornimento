package com.mdovideo.rifornimento;
import java.util.*;
import java.io.*;
import java.text.Normalizer;
import android.content.Context;
/** Offline catalog, imported from supplied vehicle-data-csv archive. */
final class VehicleCatalog {
 static final class Car {
  String name,year,cc,power,fuel,family="",source="Catalogo locale"; double consumption; int score;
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
  final String code,family,body;final int first,last,rowFirst,rowLast;
  Generation(String c,String f,String b,int a,int z){this(c,f,b,a,z,a,z);}
  Generation(String c,String f,String b,int a,int z,int r,int t){code=c;family=f;body=b;first=a;last=z;rowFirst=r;rowLast=t;}
  boolean matches(Car car,String extra,int start,int end){
   String n=alias(car.name),e=alias(extra);
   if(!car.family.isEmpty()){if(!alias(car.family).equals(family))return false;}
   else if(!n.startsWith(family+" ")&&!n.equals(family))return false;
   if(start<rowFirst||start>rowLast||(end>0&&end<first)||e.isEmpty())return false;
   if(code.equals("e87")&&start>=2011||code.equals("f20")&&start<2011)return false;
   if(code.equals("e81")&&start>=2012||code.equals("f21")&&start<2012)return false;
   if((" "+n+" "+e+" ").contains(" "+code+" "))return true;
   // An exact model family plus source body label is required. Tank-only
   // rows without body information are not promoted to a chassis match.
   if(e.isEmpty())return false;
   if(body.equals("five")){
    return e.matches(".*\\b1 series\\b.*")&&!e.matches(".*\\b(?:3 doors|3 door|coupe|cabriolet|convertible|gran coupe|touring)\\b.*");
   }
   if(body.equals("*"))return true;
   if(body.startsWith("!"))return !e.matches(".*\\b(?:"+body.substring(1)+")\\b.*");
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
  new Generation("e93","bmw 3 series","cabriolet",2007,2013),
  new Generation("169","fiat panda","*",2003,2012,2003,2010),
  new Generation("319","fiat panda","*",2011,2024,2011,2024),
  new Generation("141","fiat panda","*",1980,2003,1980,2002),
  new Generation("169","fiat panda 4x4","*",2003,2012,2003,2011),
  new Generation("319","fiat panda 4x4","*",2012,2024,2012,2024),
  new Generation("319","fiat panda cross","*",2014,2024,2014,2024),
  new Generation("319","fiat panda city cross","*",2017,2024,2017,2024),
  new Generation("176","fiat punto","*",1993,1999,1993,1998),
  new Generation("188","fiat punto","*",1999,2010,1999,2005),
  new Generation("199","fiat grande punto punto evo","*",2005,2012,2005,2011),
  new Generation("199","fiat punto","*",2012,2018,2012,2018),
  new Generation("312","fiat 500","*",2007,2024,2007,2024),
  new Generation("330","fiat 500l","*",2012,2022,2012,2022),
  new Generation("334","fiat 500x","*",2014,2024,2014,2024),
  new Generation("300","fiat qubo","*",2008,2020,2008,2020),
  new Generation("225","fiat qubo","*",2008,2020,2008,2020),
  new Generation("955","alfa romeo mito","*",2008,2018,2008,2018),
  new Generation("940","alfa romeo giulietta","*",2010,2020,2010,2020),
  new Generation("8l","audi a3","*",1996,2003,1996,2002),
  new Generation("8p","audi a3","*",2003,2013,2003,2011),
  new Generation("8v","audi a3","*",2012,2020,2012,2019),
  new Generation("8y","audi a3","*",2020,2100,2020,2100),
  new Generation("b5","audi a4","*",1994,2001,1994,2000),
  new Generation("b6","audi a4","!cabriolet",2000,2005,2001,2003),
  new Generation("b7","audi a4","!cabriolet",2004,2008,2004,2006),
  new Generation("b8","audi a4","*",2007,2016,2007,2014),
  new Generation("b9","audi a4","*",2015,2025,2015,2025),
  new Generation("b5","audi a4 avant","*",1995,2001,1995,2000),
  new Generation("b6","audi a4 avant","*",2001,2005,2001,2003),
  new Generation("b7","audi a4 avant","*",2004,2008,2004,2006),
  new Generation("b8","audi a4 avant","*",2008,2016,2008,2014),
  new Generation("b9","audi a4 avant","*",2015,2025,2015,2025),
  new Generation("1k","volkswagen golf","*",2003,2012,2003,2008),
  new Generation("1k","volkswagen golf","*",2008,2013,2008,2010),
  new Generation("mk5","volkswagen golf","*",2003,2009,2003,2007),
  new Generation("mk6","volkswagen golf","*",2008,2013,2008,2010),
  new Generation("au","volkswagen golf","*",2012,2020,2012,2017),
  new Generation("mk7","volkswagen golf","*",2012,2020,2012,2017),
  new Generation("mk8","volkswagen golf","*",2019,2100,2019,2100),
  new Generation("mk4","volkswagen golf","*",1997,2003,1997,1997),
  new Generation("9n","volkswagen polo","!sedan|variant",2001,2009,2001,2006),
  new Generation("9n1","volkswagen polo","!sedan|variant",2001,2005,2001,2004),
  new Generation("9n3","volkswagen polo","!sedan|variant",2005,2009,2005,2006),
  new Generation("xp10","toyota yaris","!sedan",1999,2005,1999,2003),
  new Generation("xp90","toyota yaris","!sedan",2005,2011,2006,2008),
  new Generation("xp130","toyota yaris","!sedan",2011,2020,2011,2017),
  new Generation("xp210","toyota yaris","5 doors",2020,2100,2019,2100),
  new Generation("x57","renault clio","*",1990,1998,1990,1996),
  new Generation("x65","renault clio","*",1998,2012,1998,2003),
  new Generation("x85","renault clio","*",2005,2014,2006,2009),
  new Generation("x98","renault clio","*",2012,2019,2012,2016),
  new Generation("bja","renault clio","*",2019,2025,2019,2023),
  new Generation("x64","renault megane","*",1995,2003,1995,1999),
  new Generation("x84","renault megane","*",2002,2009,2002,2006),
  new Generation("x95","renault megane","*",2008,2016,2008,2014),
  new Generation("j87","renault captur","*",2013,2019,2013,2017),
  new Generation("6y","skoda fabia","*",1999,2008,1999,2004),
  new Generation("5j","skoda fabia","*",2007,2015,2007,2010),
  new Generation("nj","skoda fabia","*",2014,2022,2014,2018),
  new Generation("pj","skoda fabia","*",2021,2100,2021,2100),
  new Generation("1u","skoda octavia","*",1996,2010,1996,2000),
  new Generation("1z","skoda octavia","*",2004,2013,2004,2009),
  new Generation("5e","skoda octavia","*",2012,2020,2012,2017),
  new Generation("nx","skoda octavia","*",2019,2100,2019,2100),
  new Generation("6k","seat ibiza","*",1993,2002,1993,1999),
  new Generation("6l","seat ibiza","*",2002,2009,2002,2006),
  new Generation("6j","seat ibiza","*",2008,2017,2008,2008),
  new Generation("kj","seat ibiza","*",2017,2100,2017,2100),
  new Generation("1m","seat leon","*",1999,2006,2000,2000),
  new Generation("1p","seat leon","*",2005,2012,2005,2009),
  new Generation("5f","seat leon","*",2012,2020,2012,2012),
  new Generation("kl","seat leon","*",2020,2100,2020,2100),
  new Generation("b","opel corsa","*",1993,2000,1993,1997),
  new Generation("c","opel corsa","*",2000,2006,2000,2003),
  new Generation("d","opel corsa","*",2006,2014,2006,2010),
  new Generation("e","opel corsa","*",2014,2019,2014,2014),
  new Generation("f","opel corsa","*",2019,2100,2019,2100),
  new Generation("p21","peugeot 208","*",2019,2100,2019,2100)
 };
 static List<Generation> generations(String token,String query){
  List<Generation> out=new ArrayList<>();String padded=" "+query+" ";
  for(Generation g:GENERATIONS){if(!g.code.equals(token))continue;String make=g.family.split(" ")[0];
   boolean model=padded.contains(" "+g.family+" "),brand=padded.contains(" "+make+" ");
   if(token.matches("[a-z]|mk[0-9]+|[0-9]+")&&!model&&!(brand&&token.matches("[0-9]{3}")))continue;
   if(!brand&&!model){if(!token.matches("(?=.*[a-z])(?=.*[0-9])[a-z0-9]+")||query.split(" ").length>2)continue;}
   out.add(g);
  }
  boolean scoped=false;for(Generation g:out)if(padded.contains(" "+g.family.split(" ")[0]+" "))scoped=true;
  if(scoped)out.removeIf(g->!padded.contains(" "+g.family.split(" ")[0]+" "));
  if(!scoped&&out.stream().map(g->g.family.split(" ")[0]).distinct().count()>1)return Collections.emptyList();
  return out;
 }
 static final class Query {
  final List<String> words=new ArrayList<>();int year,cc,hp,fuel=-1;double litres;Generation generation;List<Generation> options=Collections.emptyList();boolean incompatible;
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
    else if(!generations(t,q).isEmpty()){List<Generation> matches=generations(t,q);if(generation!=null&&!generation.code.equals(t))incompatible=true;generation=matches.get(0);options=matches;}
    else if(t.equals("benzina"))fuel=0;else if(t.equals("diesel"))fuel=1;else if(t.equals("gpl"))fuel=2;else if(t.equals("metano"))fuel=3;
    else if(t.matches("[0-9]\\.[0-9]{1,2}l?")){litres=Double.parseDouble(t.replace("l",""));}
    else if(!Arrays.asList("anno","motore","motorizzazione","cv","hp","ps","kw","cc","cm3").contains(t))words.add(t);
   }
   // Keep the original query words. All possible same-code families are filtered by their catalog rows.
  }
  int score(Car c,String extra,int start,int end){
   if(incompatible)return -1;
   if(generation!=null){boolean match=false;for(Generation g:options)if((year==0||year>=g.first&&year<=g.last)&&g.matches(c,extra,start,end)){match=true;break;}if(!match)return -1;}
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
     if(word.length()>=3&&t.startsWith(word)&&!word.matches(".*\\d.*"))prefix=true;
     if(word.length()>=4&&t.length()>=4&&!word.matches(".*\\d.*")&&!t.matches(".*\\d.*")&&oneEdit(word,t))near=true;
    }
    if(prefix){score+=5;continue;}
    if(near&&++typos<=1){score+=1;continue;}
    return -1;
   }
   if(words.isEmpty()&&generation==null)return -1;
   if(generation!=null)score+=25;
   if(name.startsWith(String.join(" ",words)+" ")||name.equals(String.join(" ",words)))score+=8;
   if(hp>0&&hp==power)score+=3;
   return score;
  }
 }
 static String alias(String s){
  return norm(s==null?"":s).replaceAll("\\bvw\\b","volkswagen").replaceAll("\\bmercedes(?: benz)?\\b","mercedes benz")
   .replaceAll("\\bskoda skoda\\b","skoda").replaceAll("\\bmercedes benz mercedes benz\\b","mercedes benz").replaceAll("\\bmk +([1-9])\\b","mk$1")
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
    Car c=new Car();c.family=r[0];c.name=r[0]+" "+r[1];c.year=q.year>0?String.valueOf(q.year):r[2]+(r[3].isEmpty()?"–":"–"+r[3]);c.cc=r[4].isEmpty()?"—":r[4];c.power=r[5].isEmpty()?"—":r[5];c.fuel=r[6];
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
