package com.mdovideo.rifornimento;
public class PhotoPreviewTest{
 static void check(boolean b,String m){if(!b)throw new AssertionError(m);}
 public static void main(String[] args){
  int blue=0xff1e449b,black=PhotoPreview.blackPixel(blue);
  check(black!=blue,"blue paint transformed");
  check(((black>>16)&255)==(black&255),"saturated paint neutralized");
  for(int original:new int[]{0xffded8cb,0xffdddddd,0xff302f2f,0xffa62016})check(PhotoPreview.blackPixel(original)==original,"other colors preserved");
  check(PhotoPreview.inside(.3,.55),"hood in mask");
  check(!PhotoPreview.inside(.02,.02),"background excluded");
  int[] pixels=new int[100*100];java.util.Arrays.fill(pixels,blue);
  int changed=PhotoPreview.blackYpsilon(pixels,100,100);
  check(changed>1000&&changed<9000,"bounded region");
  check(pixels[0]==blue,"outside unchanged");
  System.out.println("Licensed paint preview tests OK");
 }
}
