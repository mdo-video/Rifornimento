package com.mdovideo.rifornimento;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.graphics.LinearGradient;
import android.graphics.Shader;

/** MDO Fluid native Views adapter. Shares geometry and visual roles with Compose. */
final class FluidEngine {
    private FluidEngine() {}
    static int mix(int a,int b,float f){
        return Color.rgb(Math.round(Color.red(a)*(1-f)+Color.red(b)*f),
            Math.round(Color.green(a)*(1-f)+Color.green(b)*f),
            Math.round(Color.blue(a)*(1-f)+Color.blue(b)*f));
    }
    static GradientDrawable panel(Context c,int surface,int background,int accent,int outline,int radius,boolean light,boolean hero){
        int top=mix(surface,accent,hero?(light?.08f:.15f):(light?.025f:.065f));
        int bottom=mix(surface,background,light?.10f:.26f);
        GradientDrawable d=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{top,bottom});
        d.setCornerRadius(Ui.dp(c,radius));d.setStroke(Ui.dp(c,1),outline);return d;
    }
    static Shader progressGradient(float width,float height,int color,boolean light){
        return new LinearGradient(0,0,width,height,new int[]{mix(color,Color.WHITE,light?.10f:.38f),color,mix(color,Color.BLACK,light?.08f:.20f)},null,Shader.TileMode.CLAMP);
    }
}
