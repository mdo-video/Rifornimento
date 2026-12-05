package com.mdovideo.rifornimento;
public final class ActionGeometryTest{
    static void check(boolean value,String label){if(!value)throw new AssertionError(label);}
    public static void main(String[] args){
        check(ActionGeometry.iconOffset(160,40,120,false)==40,"center label icon offset");
        check(ActionGeometry.iconOffset(160,40,120,true)==-40,"RTL mirrors offset");
        check(ActionGeometry.iconOffset(160,0,160,false)==0,"full width label");
        check(ActionGeometry.iconOffset(160,-4,164,false)==0,"overflow clamped");
        check(ActionGeometry.iconOffset(160,Float.NaN,100,false)==0,"invalid layout");
        check(ActionGeometry.sideBySide(320,8,150,156),"equal width fit");
        check(!ActionGeometry.sideBySide(320,8,120,157),"stack when larger action cannot fit");
        check(!ActionGeometry.sideBySide(240,8,150,120),"narrow screen");
        check(ActionGeometry.tabletLandscape(800,1280,800,1f),"tablet landscape");
        check(ActionGeometry.tabletLandscape(600,960,600,1f),"small tablet landscape");
        check(!ActionGeometry.tabletLandscape(400,960,400,1f),"phone landscape not tablet");
        check(!ActionGeometry.tabletLandscape(800,800,1280,1f),"tablet portrait compact");
        check(!ActionGeometry.tabletLandscape(800,780,700,1f),"split screen compact");
        check(!ActionGeometry.tabletLandscape(600,900,600,1.5f),"large font compact");
        check(ActionGeometry.tabletLandscape(800,1200,800,1.5f),"large font wide");
        check(ActionGeometry.contentWidth(1800,true)==1000,"wide max width");
        check(ActionGeometry.contentWidth(900,false)==720,"compact max width");
        check(ActionGeometry.contentWidth(360,false)==360,"phone no cap");
        System.out.println("Action geometry and tablet breakpoints OK");
    }
}
