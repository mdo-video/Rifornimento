package com.mdovideo.rifornimento;
import android.content.Context;
import android.graphics.Bitmap;
import java.io.*;

/** Tesseract4Android 4.9.0, LSTM Italian model, local only. */
final class ReceiptOcr {
    static String read(Context c,Bitmap bitmap)throws Exception{return read(c,bitmap,6);}
    static String read(Context c,Bitmap bitmap,int pageMode)throws Exception{
        File root=new File(c.getFilesDir(),"receipt-ocr-v1"),dir=new File(root,"tessdata"),model=new File(dir,"ita.traineddata");
        if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException("OCR directory");
        synchronized(ReceiptOcr.class){
            if(model.length()!=2701314){
                File tmp=File.createTempFile("ita-",".tmp",dir);
                try{try(InputStream in=c.getAssets().open("receipt_ocr/ita.traineddata");OutputStream out=new FileOutputStream(tmp)){byte[] b=new byte[32768];int n;while((n=in.read(b))!=-1)out.write(b,0,n);}
                    if(tmp.length()!=2701314||!tmp.renameTo(model))throw new IOException("OCR model incomplete");
                }finally{tmp.delete();}
            }
        }
        Class<?> type=Class.forName("com.googlecode.tesseract.android.TessBaseAPI");
        Object api=type.getConstructor().newInstance();
        try{
            if(!Boolean.TRUE.equals(type.getMethod("init",String.class,String.class,int.class).invoke(api,root.getAbsolutePath(),"ita",1)))throw new IOException("OCR initialization");
            type.getMethod("setPageSegMode",int.class).invoke(api,pageMode);
            type.getMethod("setImage",Bitmap.class).invoke(api,bitmap);
            String text=(String)type.getMethod("getUTF8Text").invoke(api);
            return text==null?"":text;
        }finally{type.getMethod("recycle").invoke(api);}
    }
}
