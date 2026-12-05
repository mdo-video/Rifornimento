package com.mdovideo.rifornimento;
import java.util.*;
import java.util.regex.*;
/** Model-specific verified body periods, independent of engine variant.
 * A photo date can rule out a later facelift; it cannot establish one. */
final class PhotoEra{
 private static final Pattern YEAR=Pattern.compile("(?<![0-9])(?:19|20)[0-9]{2}(?![0-9])");
 static int firstYear(String text){Matcher m=YEAR.matcher(text==null?"":text);return m.find()?Integer.parseInt(m.group()):0;}
 static int era(String model,int year){
  if(model==null||year<=0)return 0;
  if(model.equalsIgnoreCase("Lancia Ypsilon")){
   if(year>=2021&&year<=2023)return 2021;
   if(year>=2015&&year<=2020)return 2015;
   if(year>=2011&&year<=2014)return 2011;
   if(year>=2003&&year<=2010)return 2003;
   // 2024 overlaps the new generation; do not infer from year alone.
  }
  return 0;
 }
 static String category(String model,int era){return era==2021||era==2015||era==2011?"Lancia Ypsilon (2011)":era==2003?"Lancia Ypsilon (2003)":model;}
 static int[] colorPriorities(int color,int era){
  int[] colors=PhotoColor.priorities(color);
  if(era==0||color==0)return colors;
  int[] out=Arrays.copyOf(colors,colors.length+1);out[out.length-1]=0;return out;
 }
 static boolean compatible(int era,String title,String description,String captured){
  if(era==0)return true;
  String t=(title+" "+description).toLowerCase(Locale.ROOT);
  int date=firstYear(captured);
  if(date>0&&date<era)return false;
  // Only explicit body/model-year evidence, never a recent upload date or
  // a generic category name. Known file MY'21 documents the 2021 facelift.
  if(era==2021)return t.matches("(?s).*\\bmy\\s*['’]?\\s*(?:20)?21\\b.*")||
      t.matches("(?s).*\\b(?:2021|2022|2023)\\s+(?:lancia\\s+ypsilon\\s+)?(?:facelift|restyle|restyling)\\b.*")||
      t.matches("(?s).*\\b(?:facelift|restyle|restyling)\\s+(?:2021|2022|2023)\\b.*");
  if(era==2015)return t.matches("(?s).*\\b(?:2015|2016|2017|2018|2019|2020)\\b.*")&&t.contains("facelift");
  if(era==2011)return date>=2011&&date<=2014;
  if(era==2003)return date>=2003&&date<=2010;
  return false;
 }
}
