package com.mdovideo.rifornimento;
import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;
final class PhotoColor{
 private static final String[] LABELS={"Qualsiasi","Bianco","Nero","Grigio","Argento","Rosso","Blu","Verde","Giallo","Marrone","Arancione"};
 private static final String[][] WORDS={{},{"white","bianco","bianca","weiss","blanc","blanche"},{"black","nero","nera","schwarz","noir","noire"},{"gray","grey","grigio","grigia","grau","gris","grise"},{"silver","argento","silber","argent","argente"},{"red","rosso","rossa","rot","rouge"},{"blue","blu","azzurro","azzurra","blau","bleu","bleue"},{"green","verde","grun","vert","verte"},{"yellow","giallo","gialla","gelb","jaune"},{"brown","marrone","braun","brun","brune"},{"orange","arancione","arancio"}};
 static int valid(int color){return color>=0&&color<LABELS.length?color:0;}
 static String label(int color){return LABELS[valid(color)];}
 static String query(String model,int color){color=valid(color);return color==0?model:model+" "+(color==3?"(gray OR grey)":WORDS[color][0]);}
 static int[] priorities(int color){color=valid(color);return color==3?new int[]{3,4}:color==4?new int[]{4,3}:new int[]{color};}
 static boolean matches(int color,String metadata){
  color=valid(color);if(color==0)return true;if(metadata==null)return false;
  String normalized=Normalizer.normalize(metadata,Normalizer.Form.NFD).replaceAll("\\p{M}","").toLowerCase(Locale.ROOT);
  for(String word:WORDS[color])if(Pattern.compile("(?<![\\p{L}\\p{N}])"+Pattern.quote(word)+"(?![\\p{L}\\p{N}])").matcher(normalized).find())return true;
  return false;
 }
}
