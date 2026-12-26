package com.mdovideo.rifornimento;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.text.InputType;
import android.widget.Toast;
import android.widget.TextView;

import java.util.Locale;

/**
 * Componenti in stile Material 3 (tema scuro) costruiti sui soli widget di Android.
 * Da Android 12 i colori principali seguono lo sfondo del telefono (Material You).
 */
final class Ui {

    static final int FILLED = 0;
    static final int TONAL = 1;
    static final int OUTLINED = 2;
    static final int TEXT_ONLY = 3;

    static int SURFACE = Color.parseColor("#141218");
    static int CONTAINER = Color.parseColor("#211F26");
    static int CONTAINER_HIGH = Color.parseColor("#2B2930");
    static int CONTAINER_HIGHEST = Color.parseColor("#36343B");
    static int TEXT = Color.parseColor("#E6E0E9");
    static int MUTED = Color.parseColor("#CAC4D0");
    static int OUTLINE = Color.parseColor("#938F99");
    static int OUTLINE_VARIANT = Color.parseColor("#49454F");
    static int DANGER = Color.parseColor("#FFB4AB");
    static int HERO, NAV_ACTIVE, SUCCESS, SUCCESS_BORDER, SUCCESS_BG, WARNING, WARNING_BG, DANGER_BG;
    static boolean light;

    static int ACCENT = Color.parseColor("#A8C7FA");
    static int ON_ACCENT = Color.parseColor("#062E6F");
    static int PRIMARY_CONTAINER = Color.parseColor("#0842A0");
    static int ON_PRIMARY_CONTAINER = Color.parseColor("#D3E3FD");
    static int SECONDARY_CONTAINER = Color.parseColor("#3E4759");
    static int ON_SECONDARY_CONTAINER = Color.parseColor("#DAE2F9");

    private Ui() { }

    static void init(Context c) {
        light=Appearance.isLight(c);
        // Neutral surfaces: changing the accent never recolors the whole screen.
        if(light){
            SURFACE=Color.parseColor("#F3F7F4");CONTAINER=Color.parseColor("#FFFFFF");CONTAINER_HIGH=Color.parseColor("#E7F0EA");CONTAINER_HIGHEST=Color.parseColor("#DCE9DF");
            TEXT=Color.parseColor("#1B1E1C");MUTED=Color.parseColor("#525954");OUTLINE=Color.parseColor("#68716B");OUTLINE_VARIANT=Color.parseColor("#D1D7D3");
            SUCCESS=Color.parseColor("#236B40");SUCCESS_BORDER=Color.parseColor("#528C65");SUCCESS_BG=Color.parseColor("#E1F1E5");WARNING=Color.parseColor("#865000");WARNING_BG=Color.parseColor("#F7E7CE");DANGER=Color.parseColor("#B3261E");DANGER_BG=Color.parseColor("#F9DEDC");
        }else{
            SURFACE=Color.parseColor("#101D19");CONTAINER=Color.parseColor("#172B24");CONTAINER_HIGH=Color.parseColor("#20382D");CONTAINER_HIGHEST=Color.parseColor("#294437");
            TEXT=Color.parseColor("#F1F6F3");MUTED=Color.parseColor("#B4C7BC");OUTLINE=Color.parseColor("#89918B");OUTLINE_VARIANT=Color.parseColor("#304A3D");
            SUCCESS=Color.parseColor("#81C995");SUCCESS_BORDER=Color.parseColor("#477B58");SUCCESS_BG=Color.parseColor("#1F4A33");WARNING=Color.parseColor("#F5B971");WARNING_BG=Color.parseColor("#4A3A22");DANGER=Color.parseColor("#FFB4AB");DANGER_BG=Color.parseColor("#5C2B27");
        }
        int accent=Appearance.accent(c);
        String[] day={"#176B45","#305DA8","#6545A4"};
        String[] night={"#68D39D","#A8C7FA","#D0BCFF"};
        String[] onNight={"#103D22","#062E6F","#381E72"};
        ACCENT=Color.parseColor((light?day:night)[accent]);
        ON_ACCENT=light?Color.WHITE:Color.parseColor(onNight[accent]);
        PRIMARY_CONTAINER=blend(CONTAINER,ACCENT,light?.15f:.21f);
        ON_PRIMARY_CONTAINER=light?TEXT:ACCENT;
        SECONDARY_CONTAINER=blend(CONTAINER_HIGH,ACCENT,light?.09f:.10f);
        ON_SECONDARY_CONTAINER=TEXT;
        HERO=CONTAINER;
        NAV_ACTIVE=ACCENT;
    }

    private static int blend(int a,int b,float f){
        return Color.rgb(Math.round(Color.red(a)*(1-f)+Color.red(b)*f),Math.round(Color.green(a)*(1-f)+Color.green(b)*f),Math.round(Color.blue(a)*(1-f)+Color.blue(b)*f));
    }
    private static int dynamic(Context c, String name, int fallback) {
        int id = c.getResources().getIdentifier(name, "color", "android");
        return id == 0 ? fallback : c.getResources().getColor(id, null);
    }

    static int dp(Context c, int v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    // ---------- Struttura di pagina ----------

    static boolean wideTablet(Context c){
        android.content.res.Configuration cfg=c.getResources().getConfiguration();
        return ActionGeometry.tabletLandscape(cfg.smallestScreenWidthDp,cfg.screenWidthDp,cfg.screenHeightDp,cfg.fontScale);
    }
    static int dialogWidth(Context c){
        int width=c.getResources().getConfiguration().screenWidthDp;
        return width>=600?dp(c,Math.min(560,width-32)):-1;
    }
    // Both panes are present in compact and expanded modes, so reflow never
    // reparents interactive form controls or discards entered data.
    static LinearLayout[] split(LinearLayout parent,float leftWeight){
        AdaptiveSplit split=new AdaptiveSplit(parent.getContext(),leftWeight);
        parent.addView(split,wide(parent.getContext(),0));
        return new LinearLayout[]{split.first,split.second};
    }
    private static final class AdaptiveSplit extends LinearLayout{
        final LinearLayout first,second;
        final float leftWeight;
        private boolean horizontal;
        AdaptiveSplit(Context c,float leftWeight){
            super(c);this.leftWeight=leftWeight;first=column(c);second=column(c);
            setGravity(Gravity.TOP);addView(first);addView(second);arrange(false);
        }
        private void arrange(boolean side){
            horizontal=side;setOrientation(side?HORIZONTAL:VERTICAL);
            first.setLayoutParams(new LayoutParams(side?0:-1,-2,side?leftWeight:0));
            LayoutParams right=new LayoutParams(side?0:-1,-2,side?1-leftWeight:0);
            if(side)right.setMarginStart(dp(getContext(),20));
            second.setLayoutParams(right);
        }
        @Override protected void onMeasure(int widthSpec,int heightSpec){
            boolean side=wideTablet(getContext())&&View.MeasureSpec.getSize(widthSpec)>=dp(getContext(),620);
            if(side!=horizontal)arrange(side);
            super.onMeasure(widthSpec,heightSpec);
        }
    }
    private static final class AdaptiveScroll extends ScrollView{
        AdaptiveScroll(Context c){super(c);}
        @Override protected void onMeasure(int widthSpec,int heightSpec){
            int width=View.MeasureSpec.getSize(widthSpec);
            int cap=dp(getContext(),ActionGeometry.contentWidth(2000,wideTablet(getContext())));
            int inset=Math.max(0,(width-cap)/2);
            if(getPaddingLeft()!=inset||getPaddingRight()!=inset)setPadding(inset,0,inset,0);
            super.onMeasure(widthSpec,heightSpec);
        }
    }

    static final class Page {
        FrameLayout root;
        LinearLayout bar;
        TextView title;
        LinearLayout content;
        LinearLayout bottom,railHost;
        Activity activity;
        int selected=-1;
        boolean rail;

        void setNavigation(int tab){selected=tab;reflowNavigation();}
        void reflow(){if(selected>=0&&rail!=wideTablet(activity))reflowNavigation();root.requestLayout();}
        private void reflowNavigation(){
            rail=wideTablet(activity);railHost.removeAllViews();bottom.removeAllViews();
            railHost.setVisibility(rail?View.VISIBLE:View.GONE);bottom.setVisibility(rail?View.GONE:View.VISIBLE);
            LinearLayout holder=column(activity);navigation(activity,holder,selected,rail);
            (rail?railHost:bottom).addView(holder,new LinearLayout.LayoutParams(-1,-2));
        }

        ImageButton action(int icon, String description, View.OnClickListener l) {
            ImageButton b = iconButton(bar.getContext(), icon, description, MUTED);
            b.setOnClickListener(l);
            bar.addView(b);
            return b;
        }
    }

    /** Barra in alto, contenuto scorrevole e barra in basso. Se back è true c'è la freccia. */
    static Page page(final Activity a, String title, boolean back) {
        init(a);
        a.getWindow().setStatusBarColor(SURFACE);a.getWindow().setNavigationBarColor(CONTAINER);
        // Light navigation bar flag was added in API 26; compile SDK is 23.
        View decor=a.getWindow().getDecorView();int flags=decor.getSystemUiVisibility();int bars=View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|(android.os.Build.VERSION.SDK_INT>=26?0x10:0);decor.setSystemUiVisibility(light?flags|bars:flags&~bars);
        if(light&&android.os.Build.VERSION.SDK_INT<26)a.getWindow().setNavigationBarColor(Color.BLACK);
        Page p = new Page();
        p.activity=a;
        p.root = new FrameLayout(a);
        p.root.setBackgroundColor(SURFACE);
        LinearLayout shell=row(a);shell.setGravity(Gravity.TOP);
        p.root.addView(shell,new FrameLayout.LayoutParams(-1,-1));
        p.railHost=column(a);p.railHost.setGravity(Gravity.CENTER_VERTICAL|Gravity.CENTER_HORIZONTAL);p.railHost.setVisibility(View.GONE);
        p.railHost.setPadding(dp(a,8),dp(a,12),dp(a,8),dp(a,12));
        shell.addView(p.railHost,new LinearLayout.LayoutParams(dp(a,a.getResources().getConfiguration().fontScale>1.3f?120:88),-1));
        LinearLayout column = column(a);
        shell.addView(column,new LinearLayout.LayoutParams(0,-1,1));

        p.bar = row(a);
        p.bar.setPadding(dp(a, 4), dp(a, 2), dp(a, 4), dp(a, 2));
        p.bar.setMinimumHeight(dp(a, 62));
        if (back) {
            ImageButton b = iconButton(a, R.drawable.i_back, "Indietro", TEXT);
            b.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    a.onBackPressed();
                }
            });
            p.bar.addView(b);
        }
        p.title = text(a, title, back ? 23 : 30, TEXT);
        p.title.setTypeface(medium());
        p.title.setSingleLine(true);
        p.title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        p.title.setPadding(dp(a, back ? 4 : 12), 0, dp(a, 8), 0);
        if(!back&&a instanceof MainActivity&&"Rifornimento".equals(title)){
            ImageView mark=new ImageView(a);mark.setImageResource(R.drawable.i_fuel);mark.setColorFilter(ACCENT);mark.setScaleType(ImageView.ScaleType.CENTER);
            mark.setBackground(shape(a,PRIMARY_CONTAINER,17));LinearLayout.LayoutParams icon=new LinearLayout.LayoutParams(dp(a,54),dp(a,50));icon.leftMargin=dp(a,12);icon.rightMargin=dp(a,14);p.bar.addView(mark,icon);
            LinearLayout labels=column(a);p.title.setPadding(0,0,0,0);labels.addView(p.title);
            labels.addView(text(a,"Il pieno più conveniente",13,MUTED),wide(a,4));p.bar.addView(labels,new LinearLayout.LayoutParams(0,-2,1));
        }else p.bar.addView(p.title, new LinearLayout.LayoutParams(0, -2, 1));
        column.addView(p.bar, new LinearLayout.LayoutParams(-1, -2));

        ScrollView scroll = new AdaptiveScroll(a);
        p.content = column(a);
        p.content.setPadding(dp(a, 16), dp(a, 10), dp(a, 16), dp(a, 24));
        scroll.setClipToPadding(false);
        scroll.setFillViewport(true);
        scroll.addView(p.content);
        column.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        p.bottom = row(a);
        p.bottom.setBackgroundColor(SURFACE);
        p.bottom.setPadding(dp(a, 16), dp(a, 7), dp(a, 16), dp(a, 9));
        p.bottom.setVisibility(View.GONE);
        column.addView(p.bottom, new LinearLayout.LayoutParams(-1, -2));

        a.setContentView(p.root);
        if(a instanceof ThemedActivity)((ThemedActivity)a).layoutPage=p;
        return p;
    }

    static void navigation(final Activity a, LinearLayout parent, int selected) {navigation(a,parent,selected,false);}
    private static void navigation(final Activity a, LinearLayout parent, int selected,boolean rail) {
        if(!rail && a instanceof ThemedActivity){
            final int tab=selected==0?0:selected==1?1:selected==3?2:selected==4?3:4;
            parent.addView(FluidCompose.navigation(a,tab,dest->{
                if(dest==tab&&!(a instanceof GarageActivity))return;
                Class<?> target=dest==0?MainActivity.class:dest==1?HistoryActivity.class:dest==2?TripActivity.class:dest==3?HealthActivity.class:SettingsActivity.class;
                android.content.Intent intent=new android.content.Intent(a,target);
                if(dest==0)intent.addFlags(android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP|android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP);
                if(dest==2&&a instanceof MainActivity)((MainActivity)a).attachTripLocation(intent);
                a.startActivity(intent);
                if(!(a instanceof MainActivity))a.finish();
            }),new LinearLayout.LayoutParams(-1,-2));
            return;
        }
        LinearLayout panel=column(a);
        panel.setBackground(glass(a,CONTAINER,rail?22:26));
        panel.setPadding(dp(a,rail?4:5),dp(a,rail?12:5),dp(a,rail?4:5),dp(a,rail?12:5));
        LinearLayout nav=rail?column(a):row(a);nav.setGravity(Gravity.CENTER);
        panel.addView(nav,new LinearLayout.LayoutParams(-1,-2));
        a.getWindow().setNavigationBarColor(light&&android.os.Build.VERSION.SDK_INT<26?Color.BLACK:SURFACE);
        String[] names={"Home","Rifornimenti","Viaggi","Salute","Altro"};
        int[] icons={R.drawable.i_home,R.drawable.i_fuel,R.drawable.i_route,R.drawable.i_health,R.drawable.i_settings};
        final int tab=selected==0?0:selected==1?1:selected==3?2:selected==4?3:4;
        for(int i=0;i<names.length;i++){
            final int dest=i;
            LinearLayout item=column(a);
            item.setGravity(Gravity.CENTER);
            item.setMinimumHeight(dp(a,rail?64:60));
            item.setPadding(0,dp(a,3),0,dp(a,3));
            ImageView image=new ImageView(a);
            image.setImageResource(icons[i]);
            image.setColorFilter(i==tab?ACCENT:MUTED);
            image.setScaleType(ImageView.ScaleType.CENTER);
            
            FrameLayout iconWell=new FrameLayout(a);
            if(i==tab)iconWell.setBackground(shape(a,PRIMARY_CONTAINER,16));
            FrameLayout.LayoutParams glyphParams=new FrameLayout.LayoutParams(dp(a,24),dp(a,24),Gravity.CENTER);
            iconWell.addView(image,glyphParams);
            item.addView(iconWell,new LinearLayout.LayoutParams(dp(a,52),dp(a,30)));
            TextView label=text(a,names[i],11,i==tab?ACCENT:MUTED);if(i==tab)label.setTypeface(medium());label.setPadding(0,dp(a,4),0,0);
            label.setMaxLines(2);label.setBreakStrategy(android.text.Layout.BREAK_STRATEGY_SIMPLE);
            label.setGravity(Gravity.CENTER);
            item.addView(label,new LinearLayout.LayoutParams(-1,-2));
            item.setContentDescription(names[i]+(i==tab?", selezionato":""));
            item.setFocusable(true);item.setSelected(i==tab);
            item.setBackground(ripple(null,shape(a,Color.WHITE,20)));
            item.setOnClickListener(new View.OnClickListener(){public void onClick(View view){
                if(dest==tab&&!(a instanceof GarageActivity))return;
                Class<?> target=dest==0?MainActivity.class:dest==1?HistoryActivity.class:dest==2?TripActivity.class:dest==3?HealthActivity.class:SettingsActivity.class;
                android.content.Intent intent=new android.content.Intent(a,target);
                if(dest==0)intent.addFlags(android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP|android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP);
                if(dest==2&&a instanceof MainActivity)((MainActivity)a).attachTripLocation(intent);
                a.startActivity(intent);
                if(!(a instanceof MainActivity))a.finish();
            }});
            LinearLayout.LayoutParams navLp=new LinearLayout.LayoutParams(rail?-1:0,-2,rail?0:1);if(rail&&i>0)navLp.topMargin=dp(a,6);nav.addView(item,navLp);
        }
        parent.addView(panel,new LinearLayout.LayoutParams(-1,-2));
    }

    // Presentation only; retain the complete catalog identifier in storage and matching.
    static String shortVehicle(String name){
        if(name==null)return "";
        String shortName=name.trim().replaceFirst("(?i)\\s+\\d+\\s*(?:MT|AT|DCT|CVT|AMT)\\b.*$","").replaceFirst("(?i)\\s*\\(\\d+\\s*(?:HP|CV|PS|KW)\\)\\s*$","");
        shortName=shortName.replaceAll("(?i)(\\d[.,]\\d+)L(?=\\s|$)","$1");
        return shortName.isEmpty()?name:shortName;
    }
    static LinearLayout column(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    static LinearLayout.LayoutParams wide(Context c, int topDp) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(c, topDp);
        return p;
    }

    // ---------- Testi, schede, forme ----------

    static TextView text(Context c, String s, int sp, int color) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setIncludeFontPadding(false);
        return t;
    }

    static Typeface medium() {
        return Typeface.create("sans-serif-medium", Typeface.NORMAL);
    }

    /** Titolo di sezione. */
    static TextView label(Context c, String s) {
        TextView t = text(c, s, 18, TEXT);
        t.setTypeface(medium());
        t.setPadding(0, dp(c, 16), 0, dp(c, 8));
        return t;
    }

    // Shared roles, not screen-specific decoration. Navigation deliberately unchanged.
    static int fuelColor(int f){return Color.parseColor(light?(f==0?"#8A5700":f==1?"#285B9B":f==2?"#6545A4":"#236B54"):(f==0?"#D6A557":f==1?"#A8C7FA":f==2?"#B9A5E8":"#81B9A1"));}
    static LinearLayout recommended(Context c){LinearLayout l=card(c);GradientDrawable bg=shape(c,CONTAINER,24);bg.setStroke(dp(c,1),SUCCESS_BORDER);l.setBackground(bg);return l;}
    static TextView heading(Context c,String title,int sp){TextView v=text(c,title,sp,TEXT);v.setTypeface(medium());return v;}
    static TextView value(Context c,String value,boolean primary){TextView v=text(c,value,primary?38:24,TEXT);v.setTypeface(medium());return v;}
    static LinearLayout hero(Context c){LinearLayout l=card(c);l.setPadding(dp(c,16),dp(c,16),dp(c,16),dp(c,16));l.setBackground(FluidEngine.panel(c,HERO,SURFACE,ACCENT,OUTLINE_VARIANT,24,light,true));return l;}
    /** Read-only gauge: unknown levels show an empty track, never a fake percentage. */
    static View fuelRing(Context c,int percent){
        final int value=percent<0?-1:Math.min(100,percent);
        final int track=OUTLINE_VARIANT,color=value>=0&&value<=15?WARNING:ACCENT,textColor=TEXT,muted=MUTED;
        View ring=new View(c){
            final android.graphics.Paint p=new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
            final android.graphics.RectF arc=new android.graphics.RectF();
            @Override protected void onDraw(android.graphics.Canvas canvas){
                super.onDraw(canvas);
                float x=getWidth()/2f,y=getHeight()/2f,stroke=dp(c,8),r=Math.min(x,y)-stroke;
                if(r<=0)return;
                arc.set(x-r,y-r,x+r,y+r);
                p.setStyle(android.graphics.Paint.Style.STROKE);p.setStrokeWidth(stroke);p.setStrokeCap(android.graphics.Paint.Cap.ROUND);
                p.setColor(track);canvas.drawCircle(x,y,r,p);
                if(value>0){p.setColor(color);p.setShader(FluidEngine.progressGradient(getWidth(),getHeight(),color,light));canvas.drawArc(arc,-90,360f*value/100f,false,p);p.setShader(null);}
                p.setStyle(android.graphics.Paint.Style.FILL);p.setTextAlign(android.graphics.Paint.Align.CENTER);
                p.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));p.setTextSize(25*c.getResources().getDisplayMetrics().scaledDensity);
                p.setColor(textColor);canvas.drawText(value<0?"—":value+"%",x,y+dp(c,1),p);
                p.setTextSize(11*c.getResources().getDisplayMetrics().scaledDensity);p.setColor(muted);canvas.drawText("Serbatoio",x,y+dp(c,18),p);
            }
        };
        ring.setContentDescription(percent<0?"Livello non impostato":"Serbatoio "+value+" per cento");
        return ring;
    }
    // Shared determinate fuel indicator: round track with exact symmetric insets.
    static View meter(Context c,int percent,int color){
        final int value=Math.max(0,Math.min(100,percent)),track=OUTLINE_VARIANT;
        View meter=new View(c){
            final android.graphics.Paint paint=new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
            final android.graphics.RectF bounds=new android.graphics.RectF();
            @Override protected void onDraw(android.graphics.Canvas canvas){
                super.onDraw(canvas);
                float left=getPaddingLeft(),right=getWidth()-getPaddingRight();
                float top=getPaddingTop(),bottom=getHeight()-getPaddingBottom();
                if(right<=left||bottom<=top)return;
                float radius=(bottom-top)/2f;
                bounds.set(left,top,right,bottom);paint.setColor(track);canvas.drawRoundRect(bounds,radius,radius,paint);
                if(value>0){
                    float amount=(right-left)*value/100f;
                    if(getLayoutDirection()==View.LAYOUT_DIRECTION_RTL)bounds.set(right-amount,top,right,bottom);
                    else bounds.set(left,top,left+amount,bottom);
                    float r=Math.min(radius,amount/2f);
                    paint.setColor(color);paint.setShader(FluidEngine.progressGradient(right-left,bottom-top,color,light));canvas.drawRoundRect(bounds,r,r,paint);paint.setShader(null);
                }
            }
        };
        meter.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        meter.setMinimumHeight(dp(c,8));return meter;
    }
    static void rule(LinearLayout parent,int top){Context c=parent.getContext();View v=new View(c);v.setBackgroundColor(OUTLINE_VARIANT);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(c,1));lp.topMargin=dp(c,top);parent.addView(v,lp);}
    static void plainRow(LinearLayout r){Context c=r.getContext();r.setBackground(ripple(null,shape(c,Color.WHITE,12)));r.setMinimumHeight(dp(c,52));r.setPadding(dp(c,4),dp(c,8),dp(c,4),dp(c,8));}
    static LinearLayout disclosure(LinearLayout parent,String title,String subtitle,boolean open){
        Context c=parent.getContext();LinearLayout container=card(c);
        LinearLayout header=row(c);header.setMinimumHeight(dp(c,48));
        LinearLayout labels=column(c);labels.addView(heading(c,title,16));
        if(subtitle!=null&&!subtitle.isEmpty())labels.addView(text(c,subtitle,12,MUTED),wide(c,3));
        header.addView(labels,new LinearLayout.LayoutParams(0,-2,1));
        TextView arrow=text(c,open?"▴":"▾",22,MUTED);header.addView(arrow);
        LinearLayout body=column(c);body.setVisibility(open?View.VISIBLE:View.GONE);
        header.setBackground(ripple(null,shape(c,Color.WHITE,12)));header.setFocusable(true);
        header.setContentDescription(title+(open?", aperto":", chiuso"));
        header.setOnClickListener(v->{boolean show=body.getVisibility()!=View.VISIBLE;body.setVisibility(show?View.VISIBLE:View.GONE);arrow.setText(show?"▴":"▾");header.setContentDescription(title+(show?", aperto":", chiuso"));});
        container.addView(header);container.addView(body,wide(c,4));parent.addView(container,wide(c,8));return body;
    }
    static GradientDrawable shape(Context c, int color, int radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(c, radiusDp));
        return g;
    }

    // MDO Fluid 1.0: soft borders, opaque surfaces for predictable performance.
    static GradientDrawable glass(Context c,int color,int radiusDp){return FluidEngine.panel(c,color,SURFACE,ACCENT,OUTLINE_VARIANT,radiusDp,light,false);}

    static Drawable ripple(Drawable content, Drawable mask) {
        return new RippleDrawable(ColorStateList.valueOf(light?0x19000000:0x26FFFFFF), content, mask);
    }

    static LinearLayout card(Context c) {
        LinearLayout l = column(c);
        int p = dp(c, 14);
        l.setPadding(p, p, p, p);
        l.setBackground(glass(c, CONTAINER, 24));
        return l;
    }

    static LinearLayout shortcut(Context c,int icon,String title,View.OnClickListener action){
        LinearLayout tile=column(c);tile.setGravity(Gravity.CENTER);tile.setMinimumHeight(dp(c,68));
        tile.setPadding(dp(c,4),dp(c,10),dp(c,4),dp(c,10));
        ImageView glyph=new ImageView(c);glyph.setImageResource(icon);glyph.setColorFilter(ACCENT);
        tile.addView(glyph,new LinearLayout.LayoutParams(dp(c,24),dp(c,24)));
        TextView label=text(c,title,12,TEXT);label.setGravity(Gravity.CENTER);tile.addView(label,wide(c,6));
        tile.setBackground(ripple(glass(c,CONTAINER,18),shape(c,Color.WHITE,18)));
        tile.setFocusable(true);tile.setContentDescription(title);tile.setOnClickListener(action);return tile;
    }
    static void clickable(View v) {
        Context c = v.getContext();
        v.setClickable(true);
        v.setBackground(ripple(glass(c, CONTAINER, 20), shape(c, Color.WHITE, 20)));
    }

    // ---------- Pulsanti, chip, icone ----------

    static Button button(Context c, String s, int style) {
        Button b = new Button(c);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextSize(style==FILLED?16:14);
        b.setTypeface(medium());
        b.setGravity(Gravity.CENTER);
        b.setSingleLine(false);b.setHorizontallyScrolling(false);
        b.setMinWidth(0);b.setMinimumWidth(0);
        b.setStateListAnimator(null);
        int fill = style == FILLED ? ACCENT : style == TONAL ? SECONDARY_CONTAINER : Color.TRANSPARENT;
        GradientDrawable bg = shape(c, fill, 24);
        if (style == OUTLINED) bg.setStroke(dp(c, 1), OUTLINE);
        android.graphics.drawable.StateListDrawable states=new android.graphics.drawable.StateListDrawable();
        GradientDrawable disabled=shape(c,style==FILLED||style==TONAL?CONTAINER_HIGHEST:Color.TRANSPARENT,24);
        if(style==OUTLINED)disabled.setStroke(dp(c,1),OUTLINE_VARIANT);
        states.addState(new int[]{-android.R.attr.state_enabled},disabled);
        states.addState(new int[]{},ripple(bg,shape(c,Color.WHITE,24)));
        b.setBackground(states);
        b.setTextColor(new ColorStateList(new int[][]{new int[]{-android.R.attr.state_enabled},new int[]{}},new int[]{blend(TEXT,SURFACE,.55f),style == FILLED ? ON_ACCENT : style == TONAL ? ON_SECONDARY_CONTAINER : ACCENT}));
        b.setMinHeight(dp(c, style==FILLED?52:48));
        b.setMinimumHeight(dp(c, style==FILLED?52:48));
        b.setPadding(dp(c, 12), dp(c, 10), dp(c, 12), dp(c, 10));
        return b;
    }

    /** Reserve native compound-drawable space, but paint next to the actual centered label.
     * TextView otherwise positions its icon at the edge, independently of text gravity.
     * Retains native text measurement, multiline layout, accessibility and click behavior.
     */
    private static final class CenteredActionIcon extends Drawable {
        private final Button button;
        private final Drawable glyph;
        CenteredActionIcon(Button button,Drawable glyph){this.button=button;this.glyph=glyph;}
        @Override public void draw(android.graphics.Canvas canvas){
            android.text.Layout layout=button.getLayout();
            boolean rtl=button.getLayoutDirection()==View.LAYOUT_DIRECTION_RTL;
            float offset=0;
            if(layout!=null&&layout.getLineCount()>0){
                float left=layout.getWidth(),right=0;
                for(int i=0;i<layout.getLineCount();i++){
                    left=Math.min(left,layout.getLineLeft(i));right=Math.max(right,layout.getLineRight(i));
                }
                offset=ActionGeometry.iconOffset(layout.getWidth(),left,right,rtl);
            }
            glyph.setTint(button.getCurrentTextColor());
            glyph.setBounds(getBounds());
            int save=canvas.save();canvas.translate(offset,0);glyph.draw(canvas);canvas.restoreToCount(save);
        }
        @Override public void setAlpha(int alpha){glyph.setAlpha(alpha);}
        @Override public void setColorFilter(android.graphics.ColorFilter filter){glyph.setColorFilter(filter);}
        @Override public int getOpacity(){return android.graphics.PixelFormat.TRANSLUCENT;}
    }
    static void icon(Button b, int icon) {
        Context c=b.getContext();
        Drawable d=new CenteredActionIcon(b,c.getDrawable(icon).mutate());
        d.setBounds(0,0,dp(c,20),dp(c,20));
        b.setGravity(Gravity.CENTER);
        b.setCompoundDrawablesRelative(d,null,null,null);
        b.setCompoundDrawablePadding(dp(c,8));
    }

    /** Equal-width actions where the labels fit; otherwise full-width, without shrinking text. */
    static LinearLayout actionPair(Context c,Button first,Button second){return new ActionPair(c,first,second);}
    private static final class ActionPair extends LinearLayout{
        private final Button first,second;
        private boolean stacked;
        ActionPair(Context c,Button first,Button second){
            super(c);this.first=first;this.second=second;setGravity(Gravity.CENTER);
            addView(first);addView(second);arrange(false);
        }
        private void arrange(boolean vertical){
            stacked=vertical;setOrientation(vertical?VERTICAL:HORIZONTAL);
            first.setLayoutParams(new LayoutParams(vertical?-1:0,vertical?-2:-1,vertical?0:1));
            LayoutParams lp=new LayoutParams(vertical?-1:0,vertical?-2:-1,vertical?0:1);
            if(vertical)lp.topMargin=dp(getContext(),8);else lp.setMarginStart(dp(getContext(),8));
            second.setLayoutParams(lp);
        }
        private float needed(Button b){
            return android.text.Layout.getDesiredWidth(b.getText(),b.getPaint())+b.getCompoundPaddingLeft()+b.getCompoundPaddingRight()+dp(getContext(),2);
        }
        @Override protected void onMeasure(int widthSpec,int heightSpec){
            int available=View.MeasureSpec.getSize(widthSpec)-getPaddingLeft()-getPaddingRight();
            boolean vertical=View.MeasureSpec.getMode(widthSpec)!=View.MeasureSpec.UNSPECIFIED&&!ActionGeometry.sideBySide(available,dp(getContext(),8),needed(first),needed(second));
            if(vertical!=stacked)arrange(vertical);
            super.onMeasure(widthSpec,heightSpec);
        }
    }

    static ImageButton iconButton(Context c, int icon, String description, int tint) {
        ImageButton b = new ImageButton(c);
        b.setImageResource(icon);
        b.setColorFilter(tint);
        b.setContentDescription(description);
        b.setBackground(ripple(null, shape(c, Color.WHITE, 24)));
        b.setScaleType(ImageView.ScaleType.CENTER);
        b.setLayoutParams(new LinearLayout.LayoutParams(dp(c, 48), dp(c, 48)));
        return b;
    }

    static TextView chip(Context c, String s, boolean selected) {
        TextView t = text(c, s, 14, selected ? ON_PRIMARY_CONTAINER : MUTED);
        t.setTypeface(medium());
        t.setGravity(Gravity.CENTER);
        t.setMinHeight(dp(c, 44));
        t.setPadding(dp(c, 16), dp(c, 4), dp(c, 16), dp(c, 4));
        GradientDrawable bg = shape(c, selected ? PRIMARY_CONTAINER : Color.TRANSPARENT, 14);
        if (!selected) bg.setStroke(dp(c, 1), OUTLINE_VARIANT);
        t.setBackground(ripple(bg, shape(c, Color.WHITE, 14)));
        t.setClickable(true);
        t.setFocusable(true);
        return t;
    }

    /** Targa disegnata come una targa. */
    static TextView plate(Context c, String s) {
        TextView t = text(c, s, 18, Color.parseColor("#111111"));
        t.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
        t.setPadding(dp(c, 10), dp(c, 2), dp(c, 10), dp(c, 2));
        GradientDrawable bg = shape(c, Color.parseColor("#F4F4F4"), 6);
        bg.setStroke(dp(c, 2), Color.parseColor("#2C5AA0"));
        t.setBackground(bg);
        return t;
    }

    /** Immagine con angoli arrotondati; se bitmap è null mostra l'icona. */
    static ImageView picture(Context c, android.graphics.Bitmap bitmap, int icon, int radiusDp) {
        ImageView v = new ImageView(c);
        v.setBackground(shape(c, CONTAINER_HIGHEST, radiusDp));
        v.setClipToOutline(true);
        if (bitmap != null) {
            v.setImageBitmap(bitmap);
            v.setScaleType(ImageView.ScaleType.CENTER_CROP);
        } else {
            v.setImageResource(icon);
            v.setColorFilter(OUTLINE);
            v.setScaleType(ImageView.ScaleType.CENTER);
        }
        return v;
    }

    // ---------- Campo di testo ----------

    /** Campo "filled" con etichetta; trailing (facoltativo) sta a destra. */
    static LinearLayout field(Context c, String label, EditText input, View trailing) {
        LinearLayout box = row(c);
        GradientDrawable unfocused=shape(c,CONTAINER_HIGH,12);unfocused.setStroke(dp(c,1),OUTLINE_VARIANT);box.setBackground(unfocused);
        box.setPadding(dp(c, 16), dp(c, 8), dp(c, 8), dp(c, 4));
        LinearLayout inner = column(c);
        final TextView name = text(c, label, 12, MUTED);
        inner.addView(name);
        input.setBackground(null);
        input.setPadding(0, dp(c, 4), 0, dp(c, 6));
        input.setTextColor(TEXT);
        input.setHintTextColor(OUTLINE);
        input.setSingleLine(true);
        input.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            public void onFocusChange(View v, boolean focus) {
                name.setTextColor(focus ? ACCENT : MUTED);
                GradientDrawable bg=shape(c,CONTAINER_HIGH,12);bg.setStroke(dp(c,focus?2:1),focus?ACCENT:OUTLINE_VARIANT);box.setBackground(bg);
            }
        });
        inner.addView(input, new LinearLayout.LayoutParams(-1, -2));
        box.addView(inner, new LinearLayout.LayoutParams(0, -2, 1));
        if (trailing != null) box.addView(trailing);
        return box;
    }


    // ---------- Impostazioni (liste Material 3) ----------

    /** Titolo di sezione delle impostazioni. */
    static void section(LinearLayout parent, String title) {
        TextView t = label(parent.getContext(), title);
        t.setPadding(0, dp(parent.getContext(), 20), 0, dp(parent.getContext(), 8));
        parent.addView(t);
    }

    /** Riga con icona in un cerchio, titolo, descrizione e (facoltativo) un elemento a destra. */
    static LinearLayout settingRow(Context c, int icon, String headline, String supporting, int tint,
                                   View trailing, View.OnClickListener l) {
        LinearLayout r = row(c);
        r.setMinimumHeight(dp(c, 56));
        r.setPadding(dp(c, 6), dp(c, 8), dp(c, 6), dp(c, 8));
        r.setBackground(ripple(null, shape(c, Color.WHITE, 12)));
        if (l != null) {
            r.setClickable(true);
            r.setOnClickListener(l);
        }
        ImageView i = new ImageView(c);
        i.setImageResource(icon);
        i.setColorFilter(tint == DANGER ? DANGER : ACCENT);
        i.setScaleType(ImageView.ScaleType.CENTER);
        i.setBackground(shape(c,tint==DANGER?DANGER_BG:PRIMARY_CONTAINER,12));
        r.addView(i, new LinearLayout.LayoutParams(dp(c,38), dp(c,38)));
        LinearLayout mid = column(c);
        mid.setPadding(dp(c, 12), 0, dp(c, 8), 0);
        TextView h = text(c, headline, 16, tint == DANGER ? DANGER : TEXT);
        h.setTypeface(medium());mid.addView(h);
        if (supporting != null && supporting.length() > 0) {
            TextView sp = text(c, supporting, 13, MUTED);
            sp.setPadding(0, dp(c, 2), 0, 0);
            mid.addView(sp);
        }
        r.addView(mid, new LinearLayout.LayoutParams(0, -2, 1));
        if (trailing != null) r.addView(trailing);
        return r;
    }

    /** Interruttore in stile Material 3. */
    static Switch toggle(Context c, boolean on) {
        Switch sw = new Switch(c);
        sw.setChecked(on);
        sw.setClickable(false);
        sw.setFocusable(false);
        int[][] states = {{android.R.attr.state_checked}, {}};
        sw.setThumbTintList(new ColorStateList(states, new int[]{ON_ACCENT, OUTLINE}));
        sw.setTrackTintList(new ColorStateList(states, new int[]{ACCENT, CONTAINER_HIGHEST}));
        return sw;
    }

    interface NumberCallback {
        void onNumber(double value);
    }

    /** Dialogo con un campo numerico. Accetta virgola e punto. */

    /** Shared Material-3-inspired modal bottom sheet: no platform AlertDialog chrome. */
    static Dialog choiceSheet(final Activity a,String title,String subtitle,String[] names,String[] details,int[] icons,int selected,final DialogInterface.OnClickListener callback){
        init(a);
        final Dialog d=new Dialog(a);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout outer=column(a);
        GradientDrawable surface=shape(a,CONTAINER_HIGH,0);
        float r=dp(a,28);float lower=wideTablet(a)?r:0;surface.setCornerRadii(new float[]{r,r,r,r,lower,lower,lower,lower});
        outer.setBackground(surface);
        outer.setPadding(dp(a,16),dp(a,12),dp(a,16),dp(a,16));
        View handle=new View(a);handle.setBackground(shape(a,OUTLINE,4));
        LinearLayout.LayoutParams hp=new LinearLayout.LayoutParams(dp(a,32),dp(a,4));hp.gravity=Gravity.CENTER_HORIZONTAL;outer.addView(handle,hp);
        TextView heading=text(a,title,22,TEXT);heading.setTypeface(medium());
        outer.addView(heading,wide(a,18));
        if(subtitle!=null&&!subtitle.isEmpty())outer.addView(text(a,subtitle,14,MUTED),wide(a,5));
        LinearLayout items=column(a);
        boolean confirmChoice="Carburante da cercare".equals(title);
        final int[] pending={selected};
        final LinearLayout[] choices=new LinearLayout[names.length];
        final TextView[] ticks=new TextView[names.length];
        for(int i=0;i<names.length;i++){
            final int choice=i;boolean active=i==selected;
            LinearLayout item=row(a);
            item.setMinimumHeight(dp(a,details==null?52:64));item.setPadding(dp(a,14),dp(a,10),dp(a,14),dp(a,10));
            if(confirmChoice){GradientDrawable bg=glass(a,active?PRIMARY_CONTAINER:CONTAINER,18);if(active)bg.setStroke(dp(a,1),ACCENT);item.setBackground(ripple(bg,shape(a,Color.WHITE,18)));}
            else item.setBackground(ripple(active?shape(a,SECONDARY_CONTAINER,16):null,shape(a,Color.WHITE,16)));
            int fg=active?ON_SECONDARY_CONTAINER:TEXT;
            if(icons!=null&&i<icons.length&&icons[i]!=0){
                ImageView icon=new ImageView(a);icon.setImageResource(icons[i]);icon.setColorFilter(active?ON_SECONDARY_CONTAINER:MUTED);
                LinearLayout.LayoutParams ip=new LinearLayout.LayoutParams(dp(a,24),dp(a,24));ip.rightMargin=dp(a,14);item.addView(icon,ip);
            }
            LinearLayout labels=column(a);TextView name=text(a,names[i],16,fg);name.setTypeface(medium());labels.addView(name);
            if(details!=null&&i<details.length&&details[i]!=null&&!details[i].isEmpty())labels.addView(text(a,details[i],13,active?ON_SECONDARY_CONTAINER:MUTED),wide(a,4));
            item.addView(labels,new LinearLayout.LayoutParams(0,-2,1));
            TextView arrow=text(a,active?"✓":"›",23,active?ON_SECONDARY_CONTAINER:MUTED);arrow.setPadding(dp(a,8),0,0,0);item.addView(arrow);
            item.setFocusable(true);item.setContentDescription(names[i]+(active?", selezionato":""));
            choices[i]=item;ticks[i]=arrow;
            if(confirmChoice){arrow.setText(active?"✓":"");arrow.setTextColor(ACCENT);}
            item.setOnClickListener(v->{
                if(!confirmChoice){d.dismiss();callback.onClick(d,choice);return;}
                pending[0]=choice;
                for(int j=0;j<choices.length;j++){boolean on=j==choice;GradientDrawable bg=glass(a,on?PRIMARY_CONTAINER:CONTAINER,18);if(on)bg.setStroke(dp(a,1),ACCENT);choices[j].setBackground(ripple(bg,shape(a,Color.WHITE,18)));ticks[j].setText(on?"✓":"");choices[j].setContentDescription(names[j]+(on?", selezionato":""));}
            });
            if(i>0&&!confirmChoice)rule(items,0);items.addView(item,wide(a,confirmChoice&&i>0?8:0));
        }
        ScrollView list=new ScrollView(a);list.setFillViewport(false);list.addView(items);
        int heightLimit=Math.round(a.getResources().getDisplayMetrics().heightPixels*.48f);
        int estimated=dp(a,(details==null?62:78)*names.length);
        outer.addView(list,new LinearLayout.LayoutParams(-1,Math.min(heightLimit,estimated)));
        Button cancel=button(a,"Annulla",confirmChoice?OUTLINED:TEXT_ONLY);cancel.setOnClickListener(v->d.dismiss());
        if(confirmChoice){LinearLayout buttons=row(a);buttons.addView(cancel,new LinearLayout.LayoutParams(0,-2,1));Button ok=button(a,"Conferma",FILLED);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-2,1);p.leftMargin=dp(a,12);buttons.addView(ok,p);ok.setOnClickListener(v->{if(pending[0]>=0){d.dismiss();callback.onClick(d,pending[0]);}});outer.addView(buttons,wide(a,14));}
        else outer.addView(cancel,wide(a,8));
        d.setContentView(outer);d.setCanceledOnTouchOutside(true);
        Window win=d.getWindow();
        if(win!=null){win.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));win.setGravity(wideTablet(a)?Gravity.CENTER:Gravity.BOTTOM);win.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);WindowManager.LayoutParams p=win.getAttributes();p.dimAmount=.45f;win.setAttributes(p);win.setWindowAnimations(R.style.SheetMotion);}
        d.show();if(win!=null)win.setLayout(dialogWidth(a),-2);return d;
    }

    static void askNumber(final Activity a, String title, String message, String label, String current,
                          final double max, final NumberCallback cb) {
        final EditText input = new EditText(a);
        input.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        input.setText(current);
        input.setSelection(0, input.getText().length());
        LinearLayout box = column(a);
        box.setPadding(dp(a, 24), dp(a, 8), dp(a, 24), 0);
        if (message != null) {
            TextView m = text(a, message, 14, MUTED);
            m.setPadding(0, 0, 0, dp(a, 16));
            box.addView(m);
        }
        box.addView(field(a, label, input, null), new LinearLayout.LayoutParams(-1, -2));
        final AlertDialog dlg = new AlertDialog.Builder(a)
                .setTitle(title)
                .setView(box)
                .setNegativeButton("Annulla", null)
                .setPositiveButton("Salva", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) {
                        double v;
                        try {
                            v = Double.parseDouble(input.getText().toString().trim().replace(',', '.'));
                        } catch (NumberFormatException e) {
                            Toast.makeText(a, "Numero non valido", Toast.LENGTH_SHORT).show();
                            return;
                        }
                        if (v <= 0 || v > max) {
                            Toast.makeText(a, "Numero non valido", Toast.LENGTH_SHORT).show();
                            return;
                        }
                        cb.onNumber(v);
                    }
                })
                .create();
        // La tastiera numerica si apre da sola, senza toccare il campo.
        input.requestFocus();
        dlg.show();
        if(dlg.getWindow()!=null)dlg.getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
    }

    static void askRefuel(final Activity a, final NumberCallback cb) {
        final StringBuilder amount = new StringBuilder();
        final LinearLayout box = column(a);
        box.setPadding(dp(a,20),dp(a,12),dp(a,20),dp(a,20));
        TextView heading = text(a,"Ho fatto rifornimento",22,TEXT);
        heading.setGravity(android.view.Gravity.CENTER);
        box.addView(heading);
        TextView hint = text(a,"Quanto hai speso?",14,MUTED);
        hint.setGravity(android.view.Gravity.CENTER);
        box.addView(hint,wide(a,6));
        final TextView display = text(a,"0 €",38,TEXT);
        display.setGravity(android.view.Gravity.CENTER);
        display.setPadding(0,dp(a,14),0,dp(a,14));
        display.setBackground(shape(a,CONTAINER_HIGHEST,20));
        box.addView(display,wide(a,16));
        final android.widget.ScrollView scroll=new android.widget.ScrollView(a);
        scroll.addView(box);
        final AlertDialog dialog = new AlertDialog.Builder(a).setView(scroll).create();
        final Button save = button(a,"Registra rifornimento",FILLED);
        save.setEnabled(false);
        String[] keys={"1","2","3","4","5","6","7","8","9",",","0","⌫"};
        for(int i=0;i<4;i++){
            LinearLayout line=row(a);
            for(int j=0;j<3;j++){
                final String key=keys[i*3+j];
                Button b=button(a,key,TONAL);
                b.setTextSize(24);
                if(key.equals("⌫"))b.setContentDescription("Cancella ultima cifra");
                LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(a,52),1);
                lp.setMargins(dp(a,3),0,dp(a,3),0);
                line.addView(b,lp);
                b.setOnClickListener(new View.OnClickListener(){public void onClick(View view){
                    if(key.equals("⌫")){if(amount.length()>0)amount.deleteCharAt(amount.length()-1);}
                    else if(key.equals(",")){if(amount.indexOf(",")<0){if(amount.length()==0)amount.append("0");amount.append(",");}}
                    else if(amount.length()<7 && (amount.indexOf(",")<0 || amount.length()-amount.indexOf(",")<=2)){
                        if(amount.toString().equals("0"))amount.setLength(0);
                        amount.append(key);
                    }
                    display.setText((amount.length()==0?"0":amount.toString())+" €");
                    double n=0;try{n=Double.parseDouble(amount.toString().replace(',','.'));}catch(Exception ignored){}
                    save.setEnabled(n>0&&n<=500);
                }});
            }
            box.addView(line,wide(a,6));
        }
        box.addView(save,wide(a,16));
        save.setOnClickListener(new View.OnClickListener(){public void onClick(View view){
            double n;try{n=Double.parseDouble(amount.toString().replace(',','.'));}catch(Exception e){return;}
            if(n>0&&n<=500){dialog.dismiss();cb.onNumber(n);}
        }});
        Button cancel=button(a,"Annulla",TEXT_ONLY);
        box.addView(cancel,wide(a,4));
        cancel.setOnClickListener(new View.OnClickListener(){public void onClick(View view){dialog.dismiss();}});
        dialog.show();
    }

    static String initialCaps(String s) {
        return s.length() == 0 ? s : s.substring(0, 1).toUpperCase(Locale.ITALIAN) + s.substring(1);
    }
}
