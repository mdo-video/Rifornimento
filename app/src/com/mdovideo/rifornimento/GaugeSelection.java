package com.mdovideo.rifornimento;
import android.content.Context;
import android.graphics.*;
import android.view.*;
import android.widget.Toast;

/** User selects the empty and full ends of the bar to avoid reading the wrong gauge. */
final class GaugeSelection extends View {
    interface Listener{void onEstimate(int percent);}
    private final Bitmap image;
    private final Listener listener;
    private final RectF rect=new RectF();
    private final Paint p=new Paint(3);
    private float ax=-1,ay,bx=-1,by;
    GaugeSelection(Context c,Bitmap b,Listener l){super(c);image=b;listener=l;setContentDescription("Foto indicatore. Tocca prima il bordo interno vuoto, poi il bordo interno pieno.");}
    @Override protected void onDraw(Canvas canvas){
        super.onDraw(canvas);
        float scale=Math.min((float)getWidth()/image.getWidth(),(float)getHeight()/image.getHeight());
        float w=image.getWidth()*scale,h=image.getHeight()*scale;
        rect.set((getWidth()-w)/2,(getHeight()-h)/2,(getWidth()+w)/2,(getHeight()+h)/2);
        p.setColor(Color.WHITE);canvas.drawBitmap(image,null,rect,p);
        p.setColor(Color.CYAN);p.setStrokeWidth(3);
        if(ax>=0)canvas.drawCircle(ax,ay,6,p);
        if(bx>=0){canvas.drawCircle(bx,by,6,p);canvas.drawLine(ax,ay,bx,by,p);}
    }
    @Override public boolean onTouchEvent(MotionEvent e){
        if(e.getActionMasked()!=MotionEvent.ACTION_UP)return true;
        float x=e.getX(),y=e.getY();
        if(!rect.contains(x,y))return true;
        if(ax<0){ax=x;ay=y;invalidate();Toast.makeText(getContext(),"Ora tocca il bordo interno destro (pieno)",Toast.LENGTH_SHORT).show();return true;}
        bx=x;by=y;invalidate();
        int result=read();ax=-1;bx=-1;
        listener.onEstimate(result);return true;
    }
    private int read(){
        float x1=(ax-rect.left)*image.getWidth()/rect.width(),x2=(bx-rect.left)*image.getWidth()/rect.width();
        float y1=(ay-rect.top)*image.getHeight()/rect.height(),y2=(by-rect.top)*image.getHeight()/rect.height();
        float width=x2-x1;
        if(width<28||Math.abs(y2-y1)>width*.22)return -1;
        double[] samples=new double[80];
        int half=Math.max(0,Math.min(3,Math.round(width*.012f)));
        for(int i=0;i<samples.length;i++){
            float f=(i+.5f)/samples.length;
            int x=Math.round(x1+f*(x2-x1)),y=Math.round(y1+f*(y2-y1));
            double sum=0;int count=0;
            for(int j=-half;j<=half;j++){
                if(x<0||x>=image.getWidth()||y+j<0||y+j>=image.getHeight())continue;
                int c=image.getPixel(x,y+j);
                sum+=.2126*Color.red(c)+.7152*Color.green(c)+.0722*Color.blue(c);count++;
            }
            if(count==0)return -1;samples[i]=sum/count;
        }
        return GaugeReader.estimate(samples);
    }
}
