package com.mdovideo.rifornimento;
/** Pure geometry shared by the action components and host-side tests. */
final class ActionGeometry {
    // Window dimensions are in dp, not physical pixels or device model names.
    static boolean tabletLandscape(int smallest,int width,int height,float fontScale){
        return smallest>=600&&width>=840&&width>height&&(fontScale<=1.3f||width>=1000);
    }
    static int contentWidth(int windowWidth,boolean wide){
        return Math.max(0,Math.min(windowWidth,wide?1000:720));
    }
    static float iconOffset(float width,float left,float right,boolean rtl){
        if(!Float.isFinite(width)||!Float.isFinite(left)||!Float.isFinite(right))return 0;
        return rtl?-Math.max(0,Math.min(width,width-right)):Math.max(0,Math.min(width,left));
    }
    static boolean sideBySide(float available,float gap,float first,float second){
        return available>=gap+2*Math.max(first,second);
    }
}
