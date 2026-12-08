package com.mdovideo.rifornimento;
import android.content.Context;
import android.graphics.*;
import android.view.*;
import java.util.*;
final class GaugeSelection extends View {
    interface Listener{void onEstimate(int percent);void onHint(String text);default void onRegion(GaugeReader.Hit hit){}}
    private final Bitmap image; private final Listener listener;
    private final DashboardVision.Kind kind;
    private final int[] ax=new int[4],ay=new int[4];private int analogStep;
    private List<GaugeReader.Hit> hits=new ArrayList<GaugeReader.Hit>();
    private List<String> namedLabels;
    private final Paint p=new Paint(3);
    private final ScaleGestureDetector pinch;
    private float zoom=1,tx,ty,lastX,lastY,downX,downY;
    private boolean moved,scaled,initial=true,manual;
    private int startX=-1,startY=-1;
    GaugeSelection(Context c,Bitmap b,DashboardVision.Kind k,Listener l){
        super(c);image=b;kind=k;listener=l;setContentDescription("Foto quadro strumenti con indicatori rilevati. Tocca un indicatore per scegliere il livello.");
        pinch=new ScaleGestureDetector(c,new ScaleGestureDetector.SimpleOnScaleGestureListener(){
            @Override public boolean onScale(ScaleGestureDetector d){
                float old=zoom;zoom=Math.max(1,Math.min(8,zoom*d.getScaleFactor()));
                tx=d.getFocusX()-(d.getFocusX()-tx)*zoom/old;ty=d.getFocusY()-(d.getFocusY()-ty)*zoom/old;
                constrain();scaled=true;invalidate();return true;
            }
        });
    }
    private float base(){return Math.min((float)getWidth()/image.getWidth(),(float)getHeight()/image.getHeight());}
    private float scale(){return base()*zoom;}
    private void constrain(){
        float w=image.getWidth()*scale(),h=image.getHeight()*scale();
        tx=w<=getWidth()?(getWidth()-w)/2:Math.max(getWidth()-w,Math.min(0,tx));
        ty=h<=getHeight()?(getHeight()-h)/2:Math.max(getHeight()-h,Math.min(0,ty));
    }
    void setHits(List<GaugeReader.Hit> list){namedLabels=null;hits=list;focus();invalidate();}
    void setNamedHits(List<GaugeReader.Hit> list,List<String> labels){manual=false;namedLabels=labels;hits=list;focus();invalidate();}
    void startManual(){namedLabels=null;manual=true;startX=startY=-1;analogStep=0;hits=new ArrayList<GaugeReader.Hit>();focus();listener.onHint(kind==DashboardVision.Kind.ANALOG?"Ingrandisci il quadrante benzina e tocca il perno della lancetta.":"Tocca il centro del primo segmento della barra del carburante, poi l'ultimo.");invalidate();}
    void focus(){
        if(getWidth()<=0||getHeight()<=0){initial=true;return;}
        zoom=1;constrain();
        if(!hits.isEmpty()){
            float l=image.getWidth(),r=0,t=image.getHeight(),b=0;
            for(GaugeReader.Hit h:hits){l=Math.min(l,h.left);r=Math.max(r,h.right);t=Math.min(t,(float)Math.min(h.y(h.left),h.y(h.right)));b=Math.max(b,(float)Math.max(h.y(h.left),h.y(h.right)));}
            zoom=Math.max(1,Math.min(5,Math.min(getWidth()*.72f/Math.max(1,(r-l)*base()),getHeight()*.65f/Math.max(1,(b-t+40)*base()))));
            tx=getWidth()/2f-(l+r)/2*scale();ty=getHeight()/2f-(t+b)/2*scale();constrain();
        }
        initial=false;
    }
    @Override protected void onSizeChanged(int w,int h,int ow,int oh){focus();}
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);if(initial)focus();
        p.setColor(Color.WHITE);p.setStyle(Paint.Style.FILL);
        c.drawBitmap(image,null,new RectF(tx,ty,tx+image.getWidth()*scale(),ty+image.getHeight()*scale()),p);
        if(manual&&startX>=0){p.setColor(Color.rgb(83,230,173));p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(3);c.drawCircle(tx+startX*scale(),ty+startY*scale(),10,p);}
        if(manual&&kind==DashboardVision.Kind.ANALOG){p.setColor(Color.rgb(83,230,173));p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(3);for(int i=0;i<analogStep;i++)c.drawCircle(tx+ax[i]*scale(),ty+ay[i]*scale(),9,p);}
        int n=0;for(GaugeReader.Hit h:hits){
            n++;float l=tx+h.left*scale(),r=tx+h.right*scale(),y1=ty+(float)h.y(h.left)*scale(),y2=ty+(float)h.y(h.right)*scale();
            float pad=Math.max(10,(h.bottom-h.top)*scale()/2+5);
            RectF outline=new RectF(l-5,Math.min(y1,y2)-pad,r+5,Math.max(y1,y2)+pad);
            p.setColor(Color.rgb(83,230,173));p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(3);c.drawRoundRect(outline,8,8,p);
            p.setStyle(Paint.Style.FILL);p.setTextSize(Ui.dp(getContext(),15));p.setTypeface(Typeface.DEFAULT_BOLD);
            String label=(namedLabels!=null&&n<=namedLabels.size()?namedLabels.get(n-1):String.valueOf(n))+" · "+h.percent+"%";float tw=p.measureText(label),th=Ui.dp(getContext(),24),x=outline.left,y=Math.max(th,outline.top-4);
            p.setColor(Color.rgb(16,54,41));c.drawRoundRect(new RectF(x,y-th,x+tw+16,y),6,6,p);
            p.setColor(Color.WHITE);c.drawText(label,x+8,y-7,p);
        }
    }
    @Override public boolean onTouchEvent(MotionEvent e){
        if(getParent()!=null)getParent().requestDisallowInterceptTouchEvent(true);
        pinch.onTouchEvent(e);int action=e.getActionMasked();
        if(action==MotionEvent.ACTION_DOWN){lastX=downX=e.getX();lastY=downY=e.getY();moved=false;scaled=false;return true;}
        if(action==MotionEvent.ACTION_POINTER_DOWN||action==MotionEvent.ACTION_POINTER_UP){scaled=true;return true;}
        if(action==MotionEvent.ACTION_MOVE&&!pinch.isInProgress()&&e.getPointerCount()==1){
            float x=e.getX(),y=e.getY();if(Math.hypot(x-downX,y-downY)>Ui.dp(getContext(),8))moved=true;
            if(moved&&!scaled){tx+=x-lastX;ty+=y-lastY;constrain();invalidate();}lastX=x;lastY=y;
        }
        if(action==MotionEvent.ACTION_UP&&!moved&&!scaled){
            if(manual){
                int x=Math.round((e.getX()-tx)/scale()),y=Math.round((e.getY()-ty)/scale());
                if(x<0||y<0||x>=image.getWidth()||y>=image.getHeight())return true;
                if(kind==DashboardVision.Kind.ANALOG){
                    ax[analogStep]=x;ay[analogStep]=y;analogStep++;
                    if(analogStep<4){listener.onHint(new String[]{"","Tocca la tacca E (vuoto).","Tocca la tacca F (pieno).","Tocca la punta della lancetta benzina."}[analogStep]);invalidate();return true;}
                    int value=DashboardVision.analog(ax[0],ay[0],ax[1],ay[1],ax[2],ay[2],ax[3],ay[3]);analogStep=0;
                    if(value>=0){manual=false;listener.onEstimate(value);}else listener.onHint("Lettura incerta. Riprova dal perno della lancetta o usa il cursore.");invalidate();performClick();return true;
                }
                if(startX<0){startX=x;startY=y;listener.onHint("Ora tocca il centro dell'ultimo segmento della stessa barra.");invalidate();return true;}
                int w=image.getWidth(),h=image.getHeight();int[] rgb=new int[w*h];image.getPixels(rgb,0,w,0,0,w,h);
                int percent=GaugeReader.estimateLine(rgb,w,h,startX,startY,x,y);
                startX=startY=-1;invalidate();
                if(percent>=0){manual=false;listener.onEstimate(percent);}

                else listener.onHint("Lettura incerta. Riprova toccando gli estremi interni della barra o usa il cursore.");
                performClick();return true;
            }
            if(namedLabels!=null){performClick();return true;}
            GaugeReader.Hit best=null;double distance=Double.MAX_VALUE;
            for(GaugeReader.Hit h:hits){float x=(e.getX()-tx)/scale();double yy=ty+h.y(Math.max(h.left,Math.min(h.right,x)))*scale();
                double dx=Math.max(0,Math.max(tx+h.left*scale()-e.getX(),e.getX()-tx-h.right*scale())),dy=Math.abs(yy-e.getY());
                double d=Math.hypot(dx,dy);if(d<distance&&d<Ui.dp(getContext(),36)){best=h;distance=d;}}
            if(best!=null){listener.onEstimate(best.percent);listener.onRegion(best);}
            performClick();
        }return true;
    }
    @Override public boolean performClick(){super.performClick();return true;}
}
