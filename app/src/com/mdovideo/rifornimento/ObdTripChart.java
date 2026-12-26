package com.mdovideo.rifornimento;

import android.content.Context;
import android.graphics.*;
import android.view.*;
import android.widget.TextView;
import java.util.*;

/** Lightweight native chart using the existing Fluid color tokens, no extra dependency. */
final class ObdTripChart extends View {
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final long[] time;
    private final double[] values;
    private final String unit;
    private final TextView cursor;
    private final boolean bars;
    private int[] sources;
    private final Locale locale=Locale.ITALY;
    private int selected=-1;
    private float left,right,top,bottom;
    ObdTripChart(Context c,long[] time,double[] values,String unit,TextView cursor,boolean bars){
        super(c);this.time=time;this.values=values;this.unit=unit;this.cursor=cursor;this.bars=bars;
        setFocusable(true);setContentDescription("Grafico "+unit+". Tocca per leggere un valore.");
    }
    void setSources(int[] sources){this.sources=sources;}
    private boolean estimated(int i){return sources!=null&&i<sources.length&&sources[i]>=2;}
    private float dp(float v){return v*getResources().getDisplayMetrics().density;}
    private String fmt(double v){return String.format(locale,Math.abs(v)>=100?"%.0f":"%.1f",v);}
    private float x(int i){
        if(bars)return left+(right-left)*(i+.5f)/Math.max(1,time.length);
        return left+(right-left)*(time[i]-time[0])/(float)Math.max(1,time[time.length-1]-time[0]);
    }
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);if(values.length==0)return;
        left=dp(49);right=getWidth()-dp(12);top=dp(12);bottom=getHeight()-dp(28);
        if(right<=left||bottom<=top)return;
        double min=0,max=0;
        for(double v:values)if(Double.isFinite(v)){min=Math.min(min,v);max=Math.max(max,v);}
        if(max==min)max=min+1;
        double scale=max-min;
        p.setStrokeWidth(dp(1));p.setTextSize(dp(11));p.setTypeface(Typeface.DEFAULT);
        for(int i=0;i<4;i++){
            float y=bottom-i*(bottom-top)/3;
            p.setColor(Ui.OUTLINE_VARIANT);c.drawLine(left,y,right,y,p);
            p.setColor(Ui.MUTED);c.drawText(fmt(min+i*scale/3),dp(1),y+dp(3),p);
        }
        p.setColor(Ui.ACCENT);p.setStrokeWidth(dp(2.2f));p.setStrokeCap(Paint.Cap.ROUND);
        for(int i=0;i<values.length;i++){
            if(!Double.isFinite(values[i]))continue;
            float xx=x(i),yy=bottom-(float)((values[i]-min)/scale)*(bottom-top);
            p.setColor(estimated(i)?Ui.WARNING:Ui.ACCENT);
            if(bars){float w=Math.min(dp(24),(right-left)/Math.max(1,values.length)*.64f);c.drawRoundRect(xx-w/2,yy,xx+w/2,bottom,dp(3),dp(3),p);}
            else{
                if(i>0&&Double.isFinite(values[i-1])&&time[i]-time[i-1]<=TripRecorder.MAX_STEP_MS+TripRecorder.PLOT_MS){float oldY=bottom-(float)((values[i-1]-min)/scale)*(bottom-top);c.drawLine(x(i-1),oldY,xx,yy,p);}
                else c.drawCircle(xx,yy,dp(2),p);
            }
        }
        p.setColor(Ui.MUTED);
        String first=bars?day(time[0]):"0 min", last=bars?day(time[time.length-1]):String.format(locale,"%.0f min",(time[time.length-1]-time[0])/60000.0);
        c.drawText(first,left,getHeight()-dp(5),p);c.drawText(last,Math.max(left,right-p.measureText(last)),getHeight()-dp(5),p);
        if(selected>=0&&selected<values.length&&Double.isFinite(values[selected])){
            float xx=x(selected),yy=bottom-(float)((values[selected]-min)/scale)*(bottom-top);
            p.setColor(Ui.MUTED);p.setStrokeWidth(dp(1));c.drawLine(xx,top,xx,bottom,p);
            p.setColor(Ui.ACCENT);c.drawCircle(xx,yy,dp(4.5f),p);
        }
    }
    private String day(long value){return new java.text.SimpleDateFormat("d MMM",locale).format(new Date(value));}
    @Override public boolean onTouchEvent(android.view.MotionEvent e){
        int action=e.getActionMasked();
        if(action==MotionEvent.ACTION_DOWN||action==MotionEvent.ACTION_MOVE||action==MotionEvent.ACTION_UP){
            if(values.length==0)return false;
            if(action==MotionEvent.ACTION_DOWN)getParent().requestDisallowInterceptTouchEvent(true);
            float best=Float.MAX_VALUE;int nearest=-1;
            for(int i=0;i<values.length;i++)if(Double.isFinite(values[i])){
                float d=Math.abs(x(i)-e.getX());if(d<best){best=d;nearest=i;}
            }
            selected=nearest;
            if(nearest>=0)cursor.setText((bars?day(time[nearest]):String.format(locale,"%d min %02d s",(time[nearest]-time[0])/60000,((time[nearest]-time[0])/1000)%60))+" · "+fmt(values[nearest])+" "+unit+(sources!=null?(sources[nearest]==1?" · ECU":sources[nearest]==2?" · stima MAF":sources[nearest]==3?" · stima da km":""):""));
            invalidate();
            if(action==MotionEvent.ACTION_UP){getParent().requestDisallowInterceptTouchEvent(false);performClick();}
            return true;
        }
        if(action==MotionEvent.ACTION_CANCEL)getParent().requestDisallowInterceptTouchEvent(false);
        return super.onTouchEvent(e);
    }
    @Override public boolean performClick(){super.performClick();return true;}
}
