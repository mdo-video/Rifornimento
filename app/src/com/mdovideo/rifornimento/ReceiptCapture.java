package com.mdovideo.rifornimento;
import android.app.*;
import android.content.*;
import android.graphics.*;
import android.net.Uri;
import android.os.Bundle;
import android.widget.Toast;
import java.io.*;

/** Native fragment owns the picker result; no image leaves the device. */
public final class ReceiptCapture extends Fragment {
    interface Callback {void received(String text);}
    private static final int CAMERA=14201,GALLERY=14202;
    private static final String TAG="receipt-capture";
    private Callback callback;
    private boolean dashboard;
    private volatile boolean cancelled;
    static void launch(Activity a,boolean camera,Callback cb){launch(a,camera,false,cb);}
    static void launch(Activity a,boolean camera,boolean dashboard,Callback cb){
        FragmentManager fm=a.getFragmentManager();
        if(fm.findFragmentByTag(TAG)!=null){Toast.makeText(a,"Lettura già in corso",Toast.LENGTH_SHORT).show();return;}
        ReceiptCapture f=new ReceiptCapture();f.callback=cb;f.dashboard=dashboard;
        fm.beginTransaction().add(f,TAG).commitAllowingStateLoss();fm.executePendingTransactions();
        try{
            Intent i;
            if(camera){
                GaugePhotoProvider.receiptFile(a).delete();
                i=new Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE);
                i.putExtra(android.provider.MediaStore.EXTRA_OUTPUT,GaugePhotoProvider.RECEIPT_URI);
                i.setClipData(ClipData.newRawUri("Scontrino",GaugePhotoProvider.RECEIPT_URI));
                i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
            }else{i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("image/*");i.addCategory(Intent.CATEGORY_OPENABLE);}
            f.startActivityForResult(i,camera?CAMERA:GALLERY);
        }catch(Exception e){Toast.makeText(a,"Fotocamera o galleria non disponibile",Toast.LENGTH_LONG).show();f.finishCapture();}
    }
    private void finishCapture(){FragmentManager fm=getFragmentManager();if(fm!=null)fm.beginTransaction().remove(this).commitAllowingStateLoss();}
    @Override public void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request!=CAMERA&&request!=GALLERY)return;
        final Activity a=getActivity();if(a==null)return;
        if(request==CAMERA)a.revokeUriPermission(GaugePhotoProvider.RECEIPT_URI,Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
        if(result!=Activity.RESULT_OK||callback==null){GaugePhotoProvider.receiptFile(a).delete();if(result==Activity.RESULT_OK)Toast.makeText(a,"Modulo chiuso: riapri la registrazione",Toast.LENGTH_LONG).show();finishCapture();return;}
        final Uri uri=request==CAMERA?GaugePhotoProvider.RECEIPT_URI:data==null?null:data.getData();
        if(uri==null){finishCapture();return;}
        final ProgressDialog progress=new ProgressDialog(a);progress.setMessage(dashboard?"Lettura contachilometri sul dispositivo…":"Lettura scontrino sul dispositivo…");progress.setIndeterminate(true);progress.setCancelable(true);progress.setOnCancelListener(d->cancelled=true);progress.show();
        new Thread(()->{
            String text=null;String error=null;File temp=null;Bitmap bitmap=null;
            try{
                temp=File.createTempFile("receipt-",".jpg",a.getCacheDir());
                try(InputStream in=a.getContentResolver().openInputStream(uri);OutputStream out=new FileOutputStream(temp)){
                    if(in==null)throw new IOException("Foto non disponibile");byte[] b=new byte[32768];long total=0;int n;while((n=in.read(b))!=-1){if(cancelled)throw new IOException("Annullato");total+=n;if(total>30L*1024*1024)throw new IOException("Foto troppo grande");out.write(b,0,n);}
                }
                BitmapFactory.Options options=new BitmapFactory.Options();options.inJustDecodeBounds=true;BitmapFactory.decodeFile(temp.getPath(),options);
                if(options.outWidth<=0||options.outHeight<=0)throw new IOException("Foto non leggibile");
                options.inSampleSize=1;while(Math.max(options.outWidth,options.outHeight)/options.inSampleSize>2200)options.inSampleSize*=2;
                options.inJustDecodeBounds=false;options.inPreferredConfig=Bitmap.Config.ARGB_8888;bitmap=BitmapFactory.decodeFile(temp.getPath(),options);
                if(bitmap==null)throw new IOException("Foto non leggibile");
                int orientation=1;try{orientation=new android.media.ExifInterface(temp.getPath()).getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION,1);}catch(IOException ignored){}
                Matrix matrix=new Matrix();if(orientation==2)matrix.setScale(-1,1);else if(orientation==3)matrix.setRotate(180);else if(orientation==4)matrix.setScale(1,-1);else if(orientation==5){matrix.setRotate(90);matrix.postScale(-1,1);}else if(orientation==6)matrix.setRotate(90);else if(orientation==7){matrix.setRotate(-90);matrix.postScale(-1,1);}else if(orientation==8)matrix.setRotate(-90);
                if(!matrix.isIdentity()){Bitmap rotated=Bitmap.createBitmap(bitmap,0,0,bitmap.getWidth(),bitmap.getHeight(),matrix,true);if(rotated!=bitmap)bitmap.recycle();bitmap=rotated;}
                if(!cancelled){
                    text=ReceiptOcr.read(a,bitmap,dashboard?11:6);
                    if(dashboard&&!cancelled&&OdometerReader.parse(text).candidates.isEmpty()){
                        String alternate=ReceiptOcr.read(a,bitmap,6);
                        if(!OdometerReader.parse(alternate).candidates.isEmpty()||text==null||text.trim().isEmpty())text=alternate;
                    }
                }
                if(!cancelled&&com.mdovideo.localai.LocalAi.ready(a)){
                    boolean incomplete=dashboard?OdometerReader.parse(text).candidates.isEmpty():(!Double.isFinite(ReceiptParser.parse(text).total)||!Double.isFinite(ReceiptParser.parse(text).quantity));
                    if(incomplete){
                        try{
                            String ai=com.mdovideo.localai.LocalAi.ask(a,dashboard?"Trascrivi solo i valori km totali e autonomia visibili; scrivi contachilometri: numero e autonomia: numero km, ometti valori illeggibili. Non inventare.":"Trascrivi solo i dati stampati sullo scontrino in italiano: carburante, totale pagato, quantità con unità, prezzo €/L o €/kg, data. Non calcolare o inventare numeri.",bitmap);
                            if(dashboard?!OdometerReader.parse(ai).candidates.isEmpty():Double.isFinite(ReceiptParser.parse(ai).total)&&Double.isFinite(ReceiptParser.parse(ai).quantity)&&!ReceiptParser.parse(ai).conflict)text=ai;
                        }catch(Exception|LinkageError ignored){}
                    }
                }
            }catch(Exception|LinkageError e){android.util.Log.w("Rifornimento","OCR receipt",e);error="Lettura non riuscita. Riprova con una foto nitida oppure incolla il testo.";}
            finally{if(bitmap!=null)bitmap.recycle();if(temp!=null)temp.delete();if(request==CAMERA)GaugePhotoProvider.receiptFile(a).delete();}
            final String output=text,message=error;
            a.runOnUiThread(()->{
                if(!a.isFinishing()&&!a.isDestroyed()){if(progress.isShowing())progress.dismiss();if(!cancelled&&callback!=null){if(output!=null&&!output.trim().isEmpty())callback.received(output);else Toast.makeText(a,message==null?"Nessun testo rilevato":message,Toast.LENGTH_LONG).show();}}
                finishCapture();
            });
        },"receipt-ocr").start();
    }
}
