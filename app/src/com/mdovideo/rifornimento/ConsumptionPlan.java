package com.mdovideo.rifornimento;
import java.util.Locale;
import java.util.regex.*;
/** Planning estimates, never measured consumption. Raw catalog values stay saved.
 * Fleet evidence: EC COM(2024)122 (2021 registrations: petrol +23.7%, diesel +18.1%);
 * ICCT From Laboratory to Road 2018 (2017 NEDC fleet gap 39%).
 * Transition/older-year margins are a product policy, not a model-specific statistic.
 * No fleet-derived correction for LPG/CNG: different units and insufficient evidence. */
final class ConsumptionPlan {
 static final String CATALOG="Catalogo · consumo misto";
 static boolean catalog(String source){return CATALOG.equals(source)||"Catalogo locale · variante e carburante corrispondenti".equals(source);}
 static boolean valid(double n){return Double.isFinite(n)&&n>0&&n<=50;}
 static int year(String details){
  Matcher m=Pattern.compile("/\\s*((?:19|20)\\d{2})").matcher(details==null?"":details);
  return m.find()?Integer.parseInt(m.group(1)):0;
 }
 static double round(double n){return Math.round(n*10)/10.0;}
 static boolean specific(String model,String details,int fuel,double raw){
  return specificValue(model,details,fuel,raw)>0;
 }
 private static double specificValue(String model,String details,int fuel,double raw){
  String m=model==null?"":model.trim().toLowerCase(Locale.ROOT);
  int y=year(details);
  if(Math.abs(raw-4.2)>.051||details==null)return 0;
  if(fuel==0&&m.equals("alfa romeo mito 0.9l 6mt fwd (105 hp)")&&y>=2016&&y<=2018&&details.matches("875\\s*/.*·\\s*105\\s*CV"))return 7.0;
  if(fuel==1&&m.equals("fiat 500x 1.3l multijet ii 5mt fwd (95 hp)")&&y>=2018&&y<=2024&&details.matches("1248\\s*/.*·\\s*95\\s*CV"))return 5.6;
  return 0;
 }
 static double estimate(String model,String details,int fuel,double raw){
  if(!valid(raw))return 0;
  if(fuel<0||fuel>1)return raw;
  double exact=specificValue(model,details,fuel,raw);if(exact>0)return exact;
  int year=year(details);
  double margin=year>=2021?(fuel==0?.24:.18):year>=2018?(fuel==0?.30:.25):year>=2010?.39:year>0?.25:(fuel==0?.30:.25);
  return Math.min(50,Math.max(raw,round(raw*(1+margin))));
 }
 static double effective(String model,String details,int fuel,double raw,String source){
  if(!valid(raw))return 0;
  return catalog(source)?estimate(model,details,fuel,raw):raw;
 }
 static String explanation(String model,String details,int fuel,double raw){
  if(fuel>=2)return "Dato catalogo · verifica unità e alimentazione";
  return specific(model,details,fuel,raw)?"Stima di viaggio da riscontri esterni · non misurata":"Stima di viaggio con margine statistico · non misurata";
 }
}
