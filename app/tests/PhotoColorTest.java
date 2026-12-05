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
  check(java.util.Arrays.equals(PhotoColor.priorities(3),new int[]{3,4}),"gray before silver");
  check(java.util.Arrays.equals(PhotoColor.priorities(4),new int[]{4,3}),"silver before gray");
  check(PhotoColor.priorities(5).length==1,"no unrelated color fallback");
  check(PhotoColor.query("Fiat Qubo",3).contains("grey"),"British gray search");
  check(PhotoColor.matches(4,"Category:Silver minivans"),"category evidence");
  System.out.println("Photo color query and evidence tests OK");
 }
 static void check(boolean b,String m){if(!b)throw new AssertionError(m);}
}
