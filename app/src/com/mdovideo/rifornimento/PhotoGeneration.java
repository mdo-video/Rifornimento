package com.mdovideo.rifornimento;
import java.util.*;
import java.io.*;
import java.util.regex.*;
import java.text.Normalizer;
/** Conservative generation interval matching; no model-specific year defaults. */
final class PhotoGeneration {
 static String norm(String s){return Normalizer.normalize(s==null?"":s,Normalizer.Form.NFD).replaceAll("\\p{M}","").toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+"," ").trim().replaceAll(" +"," ");}
 static String slug(String s){return norm(s).replace(' ','-');}
 static String family(String car){
  String name=car==null?"":car.trim();
  // Family aliases must preserve body derivatives (Cross, Touring, Gran Coupe).
  name=name.replaceFirst("(?i)^BMW\\s+Serie\\s+([1-8])\\b","BMW $1 Series")
      .replaceFirst("(?i)^BMW\\s+([1-8])\\s*[- ]?\\s*Series\\b","BMW $1 Series");
  Matcher b=Pattern.compile("(?i)^(BMW [1-8] Series)\\s+(?:[1-8]\\d{2}[di](?:xDrive)?|M[1-8]\\d{2}[di])(?:\\s+(?:xdrive|sdrive|fwd|rwd|awd|\\d+\\s*(?:mt|at)|\\(?\\d+\\s*(?:hp|cv)\\)?))*$").matcher(name);
  if(b.matches())return b.group(1);
  return name.replaceFirst("(?i)\\s+\\d[.,]\\d+\\s*(?:L\\b|\\s|$).*","").trim();
 }
 // The first field of the bundled vehicle catalog is the source's model family,
 // not an engine designation. Only accept an exact full-row identity, and
 // never replace a more specific body family with a brand-only match.
 static String catalogFamily(InputStream in,String car)throws IOException{
  String target=norm(car),found="";
  try(BufferedReader br=new BufferedReader(new InputStreamReader(in,"UTF-8"))){
   String line;while((line=br.readLine())!=null){
    if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
    String[] r=line.split("\\t",-1);if(r.length<2||!norm(r[0]+" "+r[1]).equals(target))continue;
    String candidate=family(r[0]);
    if(norm(candidate).split(" ").length<2)continue;
    if(!found.isEmpty()&&!norm(found).equals(norm(candidate)))return "";
    found=candidate;
   }
  }return found;
 }
 static String articleName(String model,String language){
  Matcher m=Pattern.compile("(?i)^BMW ([1-8]) Series$").matcher(model);
  return m.matches()&&"it".equals(language)?"BMW Serie "+m.group(1):model;
 }
 static boolean articleMatches(String model,String title){return norm(family(model)).equals(norm(family(title)));}

 static final String[] ORD={"first","second","third","fourth","fifth","sixth","seventh","eighth","ninth","tenth","eleventh","twelfth"};
 static final String[] IT={"prima","seconda","terza","quarta","quinta","sesta","settima","ottava","nona","decima","undicesima","dodicesima"};
 static final String[] ROM={"i","ii","iii","iv","v","vi","vii","viii","ix","x","xi","xii"};
 static final Pattern RANGE=Pattern.compile("(?<!\\d)((?:19|20)\\d{2})\\s*[-–—−]\\s*((?:19|20)\\d{2}|present|presente|oggi|current|attuale|in produzione)(?!\\d)",Pattern.CASE_INSENSITIVE);
 static final Pattern YEAR=Pattern.compile("(?<!\\d)(?:19|20)\\d{2}(?!\\d)");
 static final class Period {
  final String section,heading;final int start,end,ordinal;
  Period(String s,String h,int a,int b,int o){section=s;heading=h;start=a;end=b;ordinal=o;}
 }
 static int ordinal(String heading){
  String t=norm(heading);
  for(int i=0;i<ORD.length;i++){
   String group="(?:"+ORD[i]+"|"+IT[i]+"|"+ROM[i]+"|"+(i+1)+"(?:st|nd|rd|th)?)";
   if(t.matches(".*\\b"+group+"\\s+(?:generation|generazione|serie|series)\\b.*")||t.matches(".*\\b(?:generation|generazione|serie|series|mk|mark)\\s+"+group+"\\b.*")||t.matches(".*\\bmk"+(i+1)+"\\b.*"))return i+1;
  }
  return 0;
 }
 static Period period(String section,String heading,String model,int now){
  String n=norm(heading),m=norm(model);if(n.isEmpty()||m.isEmpty())return null;
  String family=m.substring(m.indexOf(' ')+1);
  // A dated model heading, or an explicitly named generation/series.
  if(!(n.contains("generation")||n.contains("generazione")||n.contains("serie")||n.contains("series")||n.contains("facelift")||n.contains("restyling")||n.contains("mk")||(" "+n+" ").contains(" "+family+" ")||!bodyCode(heading).isEmpty()))return null;
  if(n.matches(".*\\b(?:sales|vendite|recall|richiami|motori|engines|motorizzazioni|motorsport|concept|awards|premi|production figures|sicurezza|safety)\\b.*"))return null;
  Matcher r=RANGE.matcher(heading);
  if(r.find()){
   int start=Integer.parseInt(r.group(1)),end=r.group(2).matches("\\d{4}")?Integer.parseInt(r.group(2)):now;
   if(start<=end&&end<=now+1)return new Period(section,heading,start,end,ordinal(heading));
  }
  Matcher y=YEAR.matcher(heading);if(y.find())return new Period(section,heading,Integer.parseInt(y.group()),0,ordinal(heading));
  return null;
 }
 static Period select(List<Period> input,int start,int end){
  if(start<1886||end<start)return null;
  ArrayList<Period> sorted=new ArrayList<>(input);sorted.sort((x,y)->Integer.compare(x.start,y.start));
  Period best=null;
  for(int i=0;i<sorted.size();i++){
   Period p=sorted.get(i);int limit=p.end;
   if(limit==0){for(int j=i+1;j<sorted.size();j++)if(sorted.get(j).start>p.start){limit=sorted.get(j).start-1;break;}}
   if(limit==0||start<p.start||end>limit)continue;
   if(best!=null)return null; // competing intervals, not a confident identification
   best=new Period(p.section,p.heading,p.start,limit,p.ordinal);
  }
  return best;
 }
 static int[] years(String details){
  Matcher y=Pattern.compile("/\\s*((?:19|20)\\d{2})(?:\\s*[-–—]\\s*((?:19|20)\\d{2})?)?").matcher(details==null?"":details);
  if(!y.find())return new int[]{0,0};
  int start=Integer.parseInt(y.group(1));return new int[]{start,y.group(2)==null?start:Integer.parseInt(y.group(2))};
 }
 static boolean modelMatch(String model,String evidence){
  String e=" "+norm(evidence)+" ";for(String word:norm(model).split(" "))if(!word.isEmpty()&&!e.contains(" "+word+" "))return false;return true;
 }
 // Lettered generations (e.g. Model A/B) may use the ordinal index only
 // when the complete dated sequence starts at A and follows A, B, C...
 static Period resolveOrdinal(Period chosen,List<Period> input,String model){
  if(chosen.ordinal>0)return chosen;
  String family=norm(model);family=family.substring(family.indexOf(' ')+1);
  ArrayList<Period> sorted=new ArrayList<>(input);sorted.sort((x,y)->Integer.compare(x.start,y.start));
  if(sorted.size()<2||sorted.size()>ORD.length)return chosen;
  int result=0;
  for(int i=0;i<sorted.size();i++){
   Period p=sorted.get(i);
   if(p.end==0||!norm(p.heading).matches(".*\\b"+Pattern.quote(family)+" "+(char)('a'+i)+"\\b.*"))return chosen;
   if(i>0&&p.start<sorted.get(i-1).end)return chosen;
   if(p.section.equals(chosen.section))result=i+1;
  }
  return result==0?chosen:new Period(chosen.section,chosen.heading,chosen.start,chosen.end,result);
 }
 static String category(String model,Period p){return p.ordinal>0&&p.ordinal<=ORD.length?model+" ("+ORD[p.ordinal-1]+" generation)":"";}
 static String bodyCode(String heading){
  Matcher m=Pattern.compile("(?i)\\b([a-z]{1,3}\\d{2,4})\\b").matcher(heading==null?"":heading);
  while(m.find()){String code=m.group(1).toUpperCase(Locale.ROOT);if(!code.matches("(?:MK|MY)\\d+"))return code;}
  return "";
 }
 static List<String> categories(String model,Period p){
  LinkedHashSet<String> out=new LinkedHashSet<>();
  String code=bodyCode(p.heading);if(!code.isEmpty()){out.add(model+" ("+code+")");if(model.matches("(?i)^BMW [1-8] Series$"))for(String c:bodyCodes(p.heading))out.add("BMW "+c);}
  String ordinal=category(model,p);if(!ordinal.isEmpty())out.add(ordinal);
  return new ArrayList<>(out);
 }
 static Set<String> bodyCodes(String heading){
  Set<String> result=new LinkedHashSet<>();
  Matcher m=Pattern.compile("(?i)\\b([a-z]{1,3}\\d{2,4})\\b").matcher(heading==null?"":heading);
  while(m.find()){String code=m.group(1).toUpperCase(Locale.ROOT);if(!code.matches("(?:MK|MY)\\d+"))result.add(code);}
  return result;
 }
 static boolean conflictingCode(Period p,String evidence){
  Set<String> expected=bodyCodes(p.heading),actual=bodyCodes(evidence);
  for(String other:actual)if(!expected.contains(other))for(String code:expected)
    if(code.replaceAll("\\d","").equals(other.replaceAll("\\d","")))return true;
  return false;
 }
 static boolean generationModelMatch(String model,Period p,String evidence){
  if(modelMatch(model,evidence))return true;
  // Some Commons files name a trim and series code, not the series name.
  // Limit this fallback to explicit BMW body codes in the chosen generation.
  if(!model.matches("(?i)^BMW [1-8] Series$")||!modelMatch("BMW",evidence)||conflictingCode(p,evidence))return false;
  Set<String> codes=bodyCodes(evidence);for(String code:bodyCodes(p.heading))if(codes.contains(code))return true;
  return false;
 }
 static int colorTier(int color,String evidence){
  if(color==0)return 0;
  if(PhotoColor.matches(color,evidence))return 2;
  for(int alternative:PhotoColor.priorities(color))if(alternative!=color&&PhotoColor.matches(alternative,evidence))return 1;
  return 0;
 }
 static boolean referenceMatches(String[] row,String model,int[] years,int color){return referenceMatches(row,model,years,color,"","");}
 static boolean referenceMatches(String[] row,String model,int[] years,int color,String vehicle,String details){
  if((row.length!=5&&row.length!=6)||years.length!=2||years[0]<=0||years[1]<years[0]||!slug(model).equals(row[0]))return false;
  if(row.length==6){String evidence=" "+norm(vehicle+" "+details)+" ";for(String token:norm(row[5]).split(" "))if(!token.isEmpty()&&!evidence.contains(" "+token+" "))return false;}
  try{
   int start=Integer.parseInt(row[1]),end=Integer.parseInt(row[2]),actual=Integer.parseInt(row[3]);
   if(years[0]<start||years[1]>end)return false;
   if(row[4].equals("Lancia Ypsilon MY'21.jpg"))return color==2;
   if(color==0||color==actual)return true;
   for(int shade:PhotoColor.priorities(color))if(shade==actual)return true;
   return false;
  }catch(NumberFormatException ex){return false;}
 }
 static boolean ordinalMatch(Period p,String slug){
  if(p.ordinal<=0||p.ordinal>ORD.length)return false;
  return norm(slug).equals(ORD[p.ordinal-1])||norm(slug).equals("mk"+p.ordinal)||norm(slug).equals("mk "+p.ordinal);
 }
 static int score(String title,String description,int color){
  String t=norm(title),d=norm(description);
  if((" "+t+" ").matches(".*\\b(?:interior|engine|logo|dashboard|wheel|brochure|badge|wordmark|diagram|drawing|concept|instrument|cockpit|seat|seats|chassis|crash|steering|motor|innenraum|schema)\\b.*"))return -1;
  int score=10;
  if((t+" "+d).matches(".*\\b(?:front|frontal|frontale|vorne|avant)\\b.*"))score+=40;
  if((t+" "+d).matches(".*\\b(?:rear|heck|posteriore|arriere)\\b.*"))score-=8;
  if(color>0&&PhotoColor.matches(color,title+" "+description))score+=100;
  return score;
 }
}
