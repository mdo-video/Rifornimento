package com.mdovideo.rifornimento;
import android.app.*;
import android.content.Context;
import android.widget.Toast;
import java.io.*;
import java.net.*;
import java.util.*;

final class CatalogSync {
    private static final String URL="https://github.com/mdo-video/Rifornimento/releases/download/catalog-2026-v2/catalogs.zip";
    private static final long RETRY=24L*60*60*1000;
    private static boolean running;
    static boolean recent(Context c){
        long ago=System.currentTimeMillis()-c.getSharedPreferences("catalog_sync",0).getLong("attempt",0);
        return ago>=0&&ago<RETRY;
    }
    private static boolean allowed(java.net.URL u){
        String h=u.getHost().toLowerCase(Locale.ROOT);
        return "https".equals(u.getProtocol())&&(h.equals("github.com")||h.equals("release-assets.githubusercontent.com")||h.equals("objects.githubusercontent.com"))&&u.getUserInfo()==null;
    }
    private static void download(Context c)throws Exception{
        File dest=CatalogFiles.installed(c),tmp=File.createTempFile("catalog-",".zip",c.getFilesDir());
        HttpURLConnection conn=null;
        try{
            java.net.URL url=new java.net.URL(URL);
            for(int i=0;i<5;i++){
                if(!allowed(url))throw new IOException("Origine download non autorizzata");
                conn=(HttpURLConnection)url.openConnection();conn.setConnectTimeout(12000);conn.setReadTimeout(15000);conn.setInstanceFollowRedirects(false);
                conn.setRequestProperty("User-Agent","Rifornimento/1.70.4.2");conn.setRequestProperty("Accept-Encoding","identity");
                int code=conn.getResponseCode();
                if(code==301||code==302||code==303||code==307||code==308){String redirect=conn.getHeaderField("Location");conn.disconnect();conn=null;if(redirect==null)throw new IOException("Reindirizzamento non valido");url=new java.net.URL(url,redirect);continue;}
                if(code!=200)throw new IOException("Catalogo online non disponibile (HTTP "+code+")");
                long expected=conn.getContentLengthLong(),n=0;if(expected>CatalogFiles.MAX_BYTES||expected==0)throw new IOException("Dimensione non valida");
                try(InputStream in=conn.getInputStream();FileOutputStream out=new FileOutputStream(tmp)){
                    byte[] buf=new byte[32768];int read;while((read=in.read(buf))!=-1){if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();n+=read;if(n>CatalogFiles.MAX_BYTES)throw new IOException("Catalogo troppo grande");out.write(buf,0,read);}out.getFD().sync();
                }
                if(expected>0&&n!=expected)throw new IOException("Download incompleto");
                CatalogFiles.validateUpdate(c,tmp);
                if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
                if(!tmp.renameTo(dest))throw new IOException("Salvataggio non riuscito");
                c.getSharedPreferences("catalog_sync",0).edit().putLong("updated",System.currentTimeMillis()).apply();
                return;
            }
            throw new IOException("Troppi reindirizzamenti");
        }finally{if(conn!=null)conn.disconnect();tmp.delete();}
    }
    // Called only on a worker; no progress dialog, no blocking user actions.
    static void refreshQuiet(Context c){
        synchronized(CatalogSync.class){if(running||recent(c))return;running=true;}
        try{
            c.getSharedPreferences("catalog_sync",0).edit().putLong("attempt",System.currentTimeMillis()).apply();
            download(c);
        }catch(Exception e){android.util.Log.w("Rifornimento","Cataloghi automatici",e);}
        finally{synchronized(CatalogSync.class){running=false;}}
    }
    static void refresh(final Activity a,final Runnable done){
        synchronized(CatalogSync.class){if(running){Toast.makeText(a,"Aggiornamento già in corso",Toast.LENGTH_SHORT).show();done.run();return;}running=true;}
        final Context app=a.getApplicationContext();app.getSharedPreferences("catalog_sync",0).edit().putLong("attempt",System.currentTimeMillis()).apply();
        final ProgressDialog dialog=new ProgressDialog(a);dialog.setMessage("Cerco aggiornamenti dei dati automobile…");dialog.setIndeterminate(true);dialog.setCancelable(true);
        final Thread worker=new Thread(()->{
            String result;try{download(app);result="Archivi scaricati. Verifico i dati del veicolo…";}catch(Exception e){result=Thread.currentThread().isInterrupted()?"Ricerca annullata":"Cataloghi: "+(e.getMessage()==null?e.getClass().getSimpleName():e.getMessage())+". Uso i dati locali.";android.util.Log.w("Rifornimento","Aggiornamento cataloghi",e);}
            synchronized(CatalogSync.class){running=false;}
            final String message=result;a.runOnUiThread(()->{if(a.isFinishing()||a.isDestroyed())return;try{dialog.dismiss();}catch(Exception ignored){}Toast.makeText(a,message,Toast.LENGTH_LONG).show();done.run();});
        },"vehicle-catalog-sync");
        dialog.setOnCancelListener(d->worker.interrupt());dialog.show();worker.start();
    }
}
