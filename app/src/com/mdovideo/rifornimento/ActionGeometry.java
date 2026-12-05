package com.mdovideo.rifornimento;
/** Pure geometry shared by the action components and host-side tests. */
final class ActionGeometry {
    static float iconOffset(float width,float left,float right,boolean rtl){
        if(!Float.isFinite(width)||!Float.isFinite(left)||!Float.isFinite(right))return 0;
        return rtl?-Math.max(0,Math.min(width,width-right)):Math.max(0,Math.min(width,left));
    }
    static boolean sideBySide(float available,float gap,float first,float second){
        return available>=gap+2*Math.max(first,second);
    }
}
