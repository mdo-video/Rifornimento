package com.mdovideo.rifornimento;
import java.util.List;
/** Normalized confirmed region, useful only when the framing is similar. Never stores the old percentage. */
final class GaugeCalibration {
    final double x,y,width,aspect;
    GaugeCalibration(double x,double y,double width,double aspect){this.x=x;this.y=y;this.width=width;this.aspect=aspect;}
    static GaugeCalibration from(GaugeReader.Hit h,int w,int height){
        if(h==null||w<=0||height<=0)return null;
        return new GaugeCalibration((h.left+h.right)/2.0/w,h.y((h.left+h.right)/2.0)/height,(h.right-h.left)/(double)w,w/(double)height);
    }
    boolean valid(){return Double.isFinite(x)&&Double.isFinite(y)&&Double.isFinite(width)&&Double.isFinite(aspect)&&x>=0&&x<=1&&y>=0&&y<=1&&width>.015&&width<=1&&aspect>=.2&&aspect<=5;}
    String encode(){return x+","+y+","+width+","+aspect;}
    static GaugeCalibration decode(String raw){try{String[] a=raw.split(",");if(a.length!=4)return null;GaugeCalibration c=new GaugeCalibration(Double.parseDouble(a[0]),Double.parseDouble(a[1]),Double.parseDouble(a[2]),Double.parseDouble(a[3]));return c.valid()?c:null;}catch(RuntimeException ex){return null;}}
    GaugeReader.Hit match(List<GaugeReader.Hit> hits,int w,int h){
        if(!valid()||w<=0||h<=0||Math.abs(Math.log((w/(double)h)/aspect))>.12)return null;
        GaugeReader.Hit match=null;
        for(GaugeReader.Hit hit:hits){GaugeCalibration c=from(hit,w,h);if(c==null||!c.valid())continue;
            if(Math.abs(c.x-x)>.045||Math.abs(c.y-y)>.045||Math.abs(Math.log(c.width/width))>.22)continue;
            if(match!=null)return null;match=hit;
        }
        return match;
    }
}
