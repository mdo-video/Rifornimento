package com.mdovideo.rifornimento;
public class PhotoEraTest{
 public static void main(String[] args){
  check(PhotoEra.era("Lancia Ypsilon",2023)==2021,"2023 facelift");
  check(PhotoEra.era("Lancia Ypsilon",2024)==0,"overlap");
  check(PhotoEra.compatible(2021,"File:Lancia Ypsilon MY'21.jpg","calandra a listelli verticali","2021-02-20"),"verified file");
  check(!PhotoEra.compatible(2021,"Lancia Ypsilon III facelift.jpg","facelift","2018-07-30"),"reject old facelift");
  check(!PhotoEra.compatible(2021,"Lancia Ypsilon black","black car","2023-02-01"),"recent photo not proof");
  check(!PhotoEra.compatible(2021,"Lancia Ypsilon MY'21.jpg","", "2018-01-01"),"contradictory capture");
  check(java.util.Arrays.equals(PhotoEra.colorPriorities(2,2021),new int[]{2,0}),"body before color");
  check(java.util.Arrays.equals(PhotoEra.colorPriorities(2,0),new int[]{2}),"unchanged unknown model");
  System.out.println("Vehicle photo era tests OK");
 }
 static void check(boolean b,String m){if(!b)throw new AssertionError(m);}
}
