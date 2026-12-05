package com.mdovideo.rifornimento;
/** Non-destructive colour preview for a single verified source composition.
 * Original: Andrea Ciolli, Lancia Ypsilon MY'21.jpg, CC BY-SA 4.0.
 * The derived image retains the same license. No changes to the source file. */
final class PhotoPreview{
 // Outline of the car body in the original 330 x 237 preview, normalized
 // independently of the downloaded thumbnail size. Only blue paint pixels
 // inside this region are transformed; the background and trim are retained.
 private static final double[] X={.025,.06,.14,.29,.41,.53,.73,.83,.90,.94,.955,.94,.90,.82,.69,.59,.49,.40,.28,.16,.075,.025};
 private static final double[] Y={.55,.43,.32,.24,.085,.035,.04,.06,.14,.24,.39,.51,.60,.69,.74,.85,.89,.85,.87,.82,.74,.66};
 static boolean inside(double x,double y){
  boolean in=false;
  for(int i=0,j=X.length-1;i<X.length;j=i++){
   if((Y[i]>y)!=(Y[j]>y)&&x<(X[j]-X[i])*(y-Y[i])/(Y[j]-Y[i])+X[i])in=!in;
  }
  return in;
 }
 static int blackPixel(int argb){
  int r=(argb>>16)&255,g=(argb>>8)&255,b=argb&255;
  int max=Math.max(r,Math.max(g,b)),min=Math.min(r,Math.min(g,b));
  if(b<max||b-r<9||max-min<12)return argb;
  double saturation=(max-min)/(double)Math.max(1,max);
  double hue=60.0*(4+(r-g)/(double)(max-min));
  if(hue<195||hue>260||saturation<.12)return argb;
  double weight=Math.min(1,Math.max(0,(saturation-.12)/.20));
  double luma=.2126*r+.7152*g+.0722*b;
  // Preserve specular highlights while reducing the midtone of the paint.
  int neutral=(int)Math.round(luma*(.69+.31*luma/255.0));
  int rr=(int)Math.round(r+(neutral-r)*weight),gg=(int)Math.round(g+(neutral-g)*weight),bb=(int)Math.round(b+(neutral-b)*weight);
  return (argb&0xff000000)|(rr<<16)|(gg<<8)|bb;
 }
 static int blackYpsilon(int[] pixels,int width,int height){
  int changed=0;
  for(int y=0;y<height;y++)for(int x=0;x<width;x++){
   if(!inside((x+.5)/width,(y+.5)/height))continue;
   int i=y*width+x,old=pixels[i],next=blackPixel(old);
   if(next!=old){pixels[i]=next;changed++;}
  }
  return changed;
 }
}
