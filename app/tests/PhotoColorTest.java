package com.mdovideo.rifornimento;
public class PhotoColorTest{
 public static void main(String[] args){
  check(PhotoColor.query("Alfa Romeo MiTo",5).equals("Alfa Romeo MiTo red"),"color in query");
  check(PhotoColor.matches(5,"Alfa Romeo MiTo rouge"),"French red");
  check(!PhotoColor.matches(5,"Blue Fiat Panda"),"reject wrong color");
  check(!PhotoColor.matches(5,"redesign"),"word boundary");
  check(!PhotoColor.matches(4,"grey Lancia"),"silver is not gray");
  check(PhotoColor.matches(3,"gray car"),"gray alias");
  check(PhotoColor.matches(0,"unknown"),"any color");
  check(PhotoColor.matches(7,"grün"),"accent normalization");
  System.out.println("Photo color query and evidence tests OK");
 }
 static void check(boolean b,String m){if(!b)throw new AssertionError(m);}
}
