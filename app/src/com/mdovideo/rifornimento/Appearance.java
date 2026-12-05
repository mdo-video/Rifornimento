package com.mdovideo.rifornimento;
import android.content.Context;
import android.content.res.Configuration;
/** Device-local appearance preference; not a vehicle parameter or a backup migration. */
final class Appearance {
    static int mode(Context c){int n=c.getSharedPreferences("appearance",Context.MODE_PRIVATE).getInt("mode",0);return n>=0&&n<=2?n:0;}
    static void set(Context c,int n){if(n>=0&&n<=2)c.getSharedPreferences("appearance",Context.MODE_PRIVATE).edit().putInt("mode",n).apply();}
    static int accent(Context c){int n=c.getSharedPreferences("appearance",Context.MODE_PRIVATE).getInt("accent",0);return n>=0&&n<=2?n:0;}
    static void setAccent(Context c,int n){if(n>=0&&n<=2)c.getSharedPreferences("appearance",Context.MODE_PRIVATE).edit().putInt("accent",n).apply();}
    static String accentLabel(Context c){return new String[]{"Verde menta","Blu","Lavanda"}[accent(c)];}
    static String label(Context c){return new String[]{"Scuro","Chiaro","Automatico"}[mode(c)];}
    static boolean isLight(Context c){int m=mode(c);return m==1||(m==2&&(c.getResources().getConfiguration().uiMode&Configuration.UI_MODE_NIGHT_MASK)==Configuration.UI_MODE_NIGHT_NO);}
}
