package com.mdovideo.rifornimento;

import android.app.Activity;
import android.app.Application;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import java.io.*;
import java.util.Date;

/** Conserva solo l'ultimo errore fatale sul dispositivo, senza telemetria. */
public class CrashLog extends Application {
    private static File report(Context c){return new File(c.getFilesDir(),"last_crash.txt");}
    @Override public void onCreate(){
        super.onCreate();
        if(!BackupStore.recover(this))android.util.Log.e("Rifornimento","Recupero backup in attesa; non sovrascrivere i dati");
        final Thread.UncaughtExceptionHandler original=Thread.getDefaultUncaughtExceptionHandler();
        if(original==null)return;
        Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler(){public void uncaughtException(Thread t,Throwable e){
            try{
                StringWriter sw=new StringWriter();
                PrintWriter pw=new PrintWriter(sw);e.printStackTrace(pw);pw.flush();
                String message="Rifornimento "+Updater.installed(CrashLog.this)+" / Android "+android.os.Build.VERSION.SDK_INT+"\n"+new Date()+"\n"+sw.toString();
                if(message.length()>16000)message=message.substring(0,16000);
                FileOutputStream out=new FileOutputStream(report(CrashLog.this));try{out.write(message.getBytes("UTF-8"));}finally{out.close();}
            }catch(Throwable ignored){}
            original.uncaughtException(t,e);
        }});
    }
    static boolean hasReport(Context c){return report(c).isFile();}
    static void show(final Activity a){
        String data="Nessun errore registrato.";
        if(hasReport(a))try{FileInputStream in=new FileInputStream(report(a));try{byte[] bytes=new byte[32000];int n=in.read(bytes);if(n>0)data=new String(bytes,0,n,"UTF-8");}finally{in.close();}}catch(IOException ignored){}
        final String text=data;
        AlertDialog.Builder b=new AlertDialog.Builder(a).setTitle("Diagnostica locale").setMessage(text).setNegativeButton("Chiudi",null);
        if(hasReport(a))b.setPositiveButton("Copia",new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int w){
            android.content.ClipboardManager cm=(android.content.ClipboardManager)a.getSystemService(Context.CLIPBOARD_SERVICE);
            if(cm!=null)cm.setPrimaryClip(android.content.ClipData.newPlainText("Rifornimento",text));
        }}).setNeutralButton("Cancella",new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int w){report(a).delete();a.recreate();}});
        b.show();
    }
}
