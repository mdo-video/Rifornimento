package com.mdovideo.rifornimento;
import java.util.*;
public class PhotoGenerationTest{
 static void check(boolean b,String m){if(!b)throw new AssertionError(m);}
 static void periods(String model,String a,String b,int y,int expected){
  ArrayList<PhotoGeneration.Period> list=new ArrayList<>();
  list.add(PhotoGeneration.period("1",a,model,2026));list.add(PhotoGeneration.period("2",b,model,2026));
  check(!list.contains(null),model+" headings");
  PhotoGeneration.Period p=PhotoGeneration.select(list,y,y);
  check(p!=null&&p.start==expected,model+" "+y);
 }
 public static void main(String[] args){
  // Synthetic section fixtures: regression tests, not live photo verification.
  String[][] cases={
   {"Opel Agila","Agila A (2000–2007)","Agila B (2008–2014)","2002","2000"},
   {"Volkswagen Golf","First generation (1974–1983)","Second generation (1983–1992)","1980","1974"},
   {"Ford Fiesta","First generation (1976–1983)","Second generation (1983–1989)","1987","1983"},
   {"Renault Clio","First generation (1990–1998)","Second generation (1998–2005)","2002","1998"},
   {"Toyota Yaris","First generation (1999–2005)","Second generation (2005–2011)","2001","1999"},
   {"Honda Jazz","First generation (2001–2008)","Second generation (2008–2014)","2011","2008"},
   {"Nissan Micra","First generation (1982–1992)","Second generation (1992–2002)","1999","1992"},
   {"Peugeot 208","First generation (2012–2019)","Second generation (2019–present)","2022","2019"},
   {"Citroen C3","First generation (2002–2009)","Second generation (2009–2016)","2006","2002"},
   {"Hyundai i20","First generation (2008–2014)","Second generation (2014–2020)","2018","2014"},
   {"Kia Rio","First generation (1999–2005)","Second generation (2005–2011)","2008","2005"},
   {"Dacia Sandero","First generation (2008–2012)","Second generation (2012–2020)","2017","2012"},
   {"Skoda Fabia","First generation (1999–2007)","Second generation (2007–2014)","2003","1999"},
   {"Suzuki Swift","First generation (2004–2010)","Second generation (2010–2017)","2014","2010"},
   {"Fiat Punto","Prima generazione (1993–1999)","Seconda generazione (1999–2005)","1996","1993"},
   {"Audi A3","First generation (1996–2003)","Second generation (2003–2013)","2008","2003"},
   {"BMW 3 Series","First generation (1975–1983)","Second generation (1982–1994)","1988","1982"},
   {"Mercedes Benz Classe A","Prima serie (1997–2004)","Seconda serie (2004–2012)","2009","2004"},
   {"Seat Ibiza","First generation (1984–1993)","Second generation (1993–2002)","1996","1993"},
   {"Mini Cooper","First generation (2001–2006)","Second generation (2006–2013)","2004","2001"},
   {"Mazda 2","First generation (2002–2007)","Second generation (2007–2014)","2010","2007"},
   {"Mitsubishi Colt","First generation (1978–1984)","Second generation (1984–1988)","1986","1984"},
   {"Volvo V40","First generation (1995–2004)","Second generation (2012–2019)","2015","2012"},
   {"Chevrolet Spark","First generation (1998–2005)","Second generation (2005–2009)","2007","2005"}
  };
  for(String[] r:cases)periods(r[0],r[1],r[2],Integer.parseInt(r[3]),Integer.parseInt(r[4]));
  PhotoGeneration.Period a=PhotoGeneration.period("1","First generation (2000–2007)","Opel Agila",2026),b=PhotoGeneration.period("2","Second generation (2007–2014)","Opel Agila",2026);
  check(PhotoGeneration.select(Arrays.asList(a,b),2007,2007)==null,"overlap rejected");
  check(PhotoGeneration.select(Arrays.asList(a,b),2002,2010)==null,"cross-generation interval rejected");
  check(PhotoGeneration.select(Arrays.asList(a,b),1999,1999)==null,"out of range");
  check(PhotoGeneration.ordinalMatch(a,"first")&&!PhotoGeneration.ordinalMatch(a,"second"),"manifest ordinal");
  check(PhotoGeneration.period("3","Sales (2000–2007)","Opel Agila",2026)==null,"non generation excluded");
  check(PhotoGeneration.score("Opel Agila interior","",0)<0,"reject interior");
  check(PhotoGeneration.score("Opel Agila front","black",2)>PhotoGeneration.score("Opel Agila rear","blue",2),"color and view ranking");
  check(Arrays.equals(PhotoGeneration.years("973 / 2002 · 58 CV"),new int[]{2002,2002}),"profile year");
  check(PhotoGeneration.modelMatch("Opel Agila","Opel Agila A")&&!PhotoGeneration.modelMatch("Opel Agila","Opel Astra"),"model exact words");
  PhotoGeneration.Period letterA=PhotoGeneration.period("1","Agila A (2000–2007)","Opel Agila",2026),letterB=PhotoGeneration.period("2","Agila B (2008–2014)","Opel Agila",2026);
  PhotoGeneration.Period resolved=PhotoGeneration.resolveOrdinal(letterA,Arrays.asList(letterA,letterB),"Opel Agila");
  check(resolved.ordinal==1&&PhotoGeneration.ordinalMatch(resolved,"first"),"lettered first generation joins index");
  check(PhotoGeneration.category("Opel Agila",resolved).equals("Opel Agila (first generation)"),"actual category query");
  check(PhotoGeneration.resolveOrdinal(letterA,Arrays.asList(letterA),"Opel Agila").ordinal==0,"no incomplete sequence inference");
  check(PhotoGeneration.colorTier(3,"Category:Silver Opel hatchbacks")==1,"silver compatible with grey");
  check(PhotoGeneration.colorTier(3,"Category:Grey Opel automobiles")==2,"exact grey first");
  check(PhotoGeneration.colorTier(3,"Category:Red Opel hatchbacks")==0,"reject unrelated color");
  String[] mito={"alfa-romeo-mito","2016","2018","1","2018 Alfa Romeo Mito facelift.jpg"};
  check(PhotoGeneration.referenceMatches(mito,"Alfa Romeo MiTo",new int[]{2016,2018},1),"dated reference");
  check(!PhotoGeneration.referenceMatches(mito,"Alfa Romeo MiTo",new int[]{2009,2012},1),"reject older restyling");
  check(!PhotoGeneration.referenceMatches(mito,"Alfa Romeo MiTo",new int[]{2016,2018},5),"reject wrong color");
  check(!PhotoGeneration.referenceMatches(mito,"Fiat Punto",new int[]{2016,2018},1),"reject wrong model");
  String[] qubo={"fiat-qubo","2008","2019","4","Fiat Qubo 1.4 Natural Power.JPG"};
  check(PhotoGeneration.referenceMatches(qubo,"Fiat Qubo",new int[]{2008,2019},3),"near shade reference");
  PhotoGeneration.Period yaris=PhotoGeneration.period("4","Fourth generation (XP210; 2020–present)","Toyota Yaris",2026);
  check(PhotoGeneration.categories("Toyota Yaris",yaris).contains("Toyota Yaris (XP210)"),"actual series code category");
  check(PhotoGeneration.conflictingCode(yaris,"Toyota Yaris XP130")&&!PhotoGeneration.conflictingCode(yaris,"Toyota Yaris XP210"),"different series rejected");
  String[] yarisRef={"toyota-yaris","2020","2020","1","Toyota Yaris Hybrid (XP210) IMG 4912.jpg","ecvt 1490"};
  check(PhotoGeneration.referenceMatches(yarisRef,"Toyota Yaris",new int[]{2020,2020},1,"Toyota Yaris 1.5 eCVT FWD","1490 / 2020 · 91 CV"),"2020 hybrid reference");
  check(!PhotoGeneration.referenceMatches(yarisRef,"Toyota Yaris",new int[]{2020,2020},1,"Toyota Yaris 1.0","998 / 2020 · 72 CV"),"overlap model protected");
  check(!PhotoGeneration.referenceMatches(yarisRef,"Toyota Yaris Cross",new int[]{2020,2020},1,"Toyota Yaris Cross 1.5 eCVT","1490 / 2020 · 91 CV"),"cross not hatchback");
  check(PhotoGeneration.family("BMW 1 Series 114d").equals("BMW 1 Series"),"BMW trim removed");
  check(PhotoGeneration.family("BMW Serie 1 114d").equals("BMW 1 Series"),"translated series");
  check(PhotoGeneration.family("BMW 2 Series Gran Coupe").equals("BMW 2 Series Gran Coupe"),"body derivative preserved");
  check(PhotoGeneration.family("Toyota Yaris Cross 1.5L eCVT").equals("Toyota Yaris Cross"),"cross preserved");
  try{
   String rows="BMW 1 Series\t114d\t2012\t2015\t1598\t95\tDiesel\t4.3\tF20\tDiesel\n";
   check(PhotoGeneration.catalogFamily(new java.io.ByteArrayInputStream(rows.getBytes("UTF-8")),"BMW 1 Series 114d").equals("BMW 1 Series"),"catalog family");
   check(PhotoGeneration.catalogFamily(new java.io.ByteArrayInputStream(rows.getBytes("UTF-8")),"BMW 1 Series 118d").isEmpty(),"no fuzzy catalog identity");
  }catch(java.io.IOException e){throw new AssertionError(e);}
  check(PhotoGeneration.articleMatches("BMW 1 Series","BMW Serie 1"),"language alias");
  PhotoGeneration.Period bmw=PhotoGeneration.period("2","Second generation (F20/F21; 2011–2019)","BMW 1 Series",2026);
  check(PhotoGeneration.categories("BMW 1 Series",bmw).contains("BMW F20")&&PhotoGeneration.categories("BMW 1 Series",bmw).contains("BMW F21"),"real Commons categories");
  check(PhotoGeneration.generationModelMatch("BMW 1 Series",bmw,"2014 BMW 116d Category:BMW F20"),"trim and generation evidence");
  check(PhotoGeneration.generationModelMatch("BMW 1 Series",bmw,"BMW 114d F21"),"same generation sibling");
  check(!PhotoGeneration.generationModelMatch("BMW 1 Series",bmw,"BMW 118d F40"),"reject wrong generation");
  String[] bmwRef={"bmw-1-series","2015","2015","1","2014 BMW 116d Sport in Alpine White, front left, 06-08-2025.jpg","114d 1598"};
  check(PhotoGeneration.referenceMatches(bmwRef,"BMW 1 Series",new int[]{2015,2015},0,"BMW 1 Series 114d","1598 / 2015 · 95 CV"),"reported BMW profile");
  check(!PhotoGeneration.referenceMatches(bmwRef,"BMW 1 Series",new int[]{2015,2015},0,"BMW 1 Series 114d","1496 / 2015 · 95 CV"),"transition variant restricted");
  System.out.println("24 generation fixtures + catalog family, BMW and ranking tests OK");
 }
}
