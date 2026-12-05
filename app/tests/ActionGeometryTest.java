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
        System.out.println("Action geometry OK");
    }
}
