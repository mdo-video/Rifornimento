package com.mdovideo.rifornimento;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

public class UpdateJob extends JobService {
    static final String OPEN_READY="install_ready_update";
    static final String PERMISSION="android.permission.POST_NOTIFICATIONS";
    static final String CHANNEL="app_updates";
    private static final int JOB=13502, NOTICE=12502;
    private Thread worker;

    static SharedPreferences prefs(Context c){return c.getSharedPreferences("auto_updates",Context.MODE_PRIVATE);}

    static void schedule(Context c){
        if(c.getPackageName().endsWith(".fluidpreview"))return;
        try {
            JobScheduler js=(JobScheduler)c.getSystemService(Context.JOB_SCHEDULER_SERVICE);
            if(js==null)return;
            js.cancel(12501);js.cancel(13501);
            for(JobInfo j:js.getAllPendingJobs())if(j.getId()==JOB)return;
            int result=js.schedule(new JobInfo.Builder(JOB,new ComponentName(c,UpdateJob.class))
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                    .setPeriodic(60L*60*1000).setPersisted(true).build());
            if(result!=JobScheduler.RESULT_SUCCESS)android.util.Log.w("Rifornimento","Pianificazione aggiornamenti non disponibile");
        } catch(RuntimeException e) {
            android.util.Log.w("Rifornimento","Pianificazione aggiornamenti non disponibile; controllo in primo piano ancora attivo",e);
        }
    }

    static boolean permissionGranted(Context c){
        return android.os.Build.VERSION.SDK_INT<33 || c.checkSelfPermission(PERMISSION)==android.content.pm.PackageManager.PERMISSION_GRANTED;
    }

    static boolean allowed(Context c){
        if(!permissionGranted(c))return false;
        try{
            NotificationManager nm=(NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE);
            if(nm==null)return false;
            if(!(Boolean)NotificationManager.class.getMethod("areNotificationsEnabled").invoke(nm))return false;
            Object channel=NotificationManager.class.getMethod("getNotificationChannel",String.class).invoke(nm,CHANNEL);
            return channel==null||((Integer)channel.getClass().getMethod("getImportance").invoke(channel))>0;
        }catch(Exception e){return false;}
    }

    static void ensureChannel(Context c){
        try{
            NotificationManager nm=(NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE);
            if(nm==null)return;
            Class<?> type=Class.forName("android.app.NotificationChannel");
            Object channel=type.getConstructor(String.class,CharSequence.class,int.class).newInstance(CHANNEL,"Aggiornamenti app",4);
            type.getMethod("setDescription",String.class).invoke(channel,"Avvisi sulle nuove versioni, anche prima del download");
            NotificationManager.class.getMethod("createNotificationChannel",type).invoke(nm,channel);
        }catch(Exception e){android.util.Log.w("Rifornimento","Canale notifiche",e);}
    }

    static Updater.Info available(Context c){
        SharedPreferences p=prefs(c);
        String version=p.getString("available_version","");
        if(version.isEmpty()||!Updater.newer(version,Updater.installed(c)))return null;
        Updater.Info info=new Updater.Info();info.version=version;info.notes=p.getString("available_notes","");
        info.url=p.getString("available_url","");info.size=p.getLong("available_size",0);info.digest=p.getString("available_digest","");return info;
    }
    static boolean readyRecorded(Context c,Updater.Info info){
        return info!=null&&info.version.equals(prefs(c).getString("ready_version",""));
    }
    private static void remember(Context c,Updater.Info info){
        prefs(c).edit().putString("available_version",info.version).putString("available_notes",info.notes)
            .putString("available_url",info.url).putLong("available_size",info.size).putString("available_digest",info.digest).apply();
    }
    static synchronized void notifyVersion(Context c,Updater.Info info,boolean ready){
        if(info==null||!Updater.newer(info.version,Updater.installed(c)))return;
        ensureChannel(c);if(!allowed(c))return;
        try{
            NotificationManager nm=(NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE);
            if(nm==null)return;
            String version=info.version.replaceFirst("^v","");
            SharedPreferences p=prefs(c);
            boolean same=version.equals(p.getString("notified_available_v150",""));
            // One alert per version. If still visible, update its text silently when ready.
            if(same){
                if(!ready||version.equals(p.getString("notified_ready_v150","")))return;
                boolean active=false;
                Object[] items=(Object[])NotificationManager.class.getMethod("getActiveNotifications").invoke(nm);
                for(Object item:items)if(((Integer)item.getClass().getMethod("getId").invoke(item))==NOTICE)active=true;
                if(!active)return;
            }
            Notification.Builder builder=new Notification.Builder(c);
            Notification.Builder.class.getMethod("setChannelId",String.class).invoke(builder,CHANNEL);
            Intent intent=new Intent(c,UpdatesActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
            PendingIntent tap=PendingIntent.getActivity(c,NOTICE,intent,0x08000000|0x04000000);
            nm.notify(NOTICE,builder.setSmallIcon(R.drawable.i_update)
                    .setContentTitle("Rifornimento "+version+" disponibile")
                    .setContentText(ready?"Aggiornamento scaricato. Tocca per installare.":"Nuova versione pubblicata. Tocca per visualizzare.")
                    .setCategory(Notification.CATEGORY_STATUS).setOnlyAlertOnce(same)
                    .setContentIntent(tap).setAutoCancel(true).build());
            SharedPreferences.Editor edit=p.edit().putString("notified_available_v150",version);
            if(ready)edit.putString("notified_ready_v150",version);
            edit.apply();
        }catch(Exception e){android.util.Log.w("Rifornimento","Notifica aggiornamento",e);}
    }

    static void notifyCached(Context c){
        Updater.Info info=available(c);
        if(info!=null){notifyVersion(c,info,Updater.ready(c,info));return;}
        String version=Updater.cachedVersion(c);
        if(version.isEmpty())return;
        info=new Updater.Info();info.version=version;notifyVersion(c,info,true);
    }

    static synchronized Updater.Info check(Context c) throws java.io.IOException {
        if(c.getPackageName().endsWith(".fluidpreview"))throw new java.io.IOException("Anteprima separata: aggiorna da GitHub Fluid Preview.");
        if(Thread.currentThread().isInterrupted())throw new java.io.IOException("Controllo sospeso");
        prefs(c).edit().putLong("last_attempt",System.currentTimeMillis()).apply();
        // Retry delivery if notification permissions were previously unavailable.
        notifyCached(c);
        Updater.Info info=Updater.latest();
        Prefs.setLastCheck(c,System.currentTimeMillis());
        prefs(c).edit().putLong("last_success",System.currentTimeMillis()).apply();
        if(info==null || !Updater.newer(info.version,Updater.installed(c)))return null;
        remember(c,info);
        boolean ready=Updater.ready(c,info);
        notifyVersion(c,info,ready);
        if(Thread.currentThread().isInterrupted())throw new java.io.IOException("Download sospeso");
        Updater.prepare(c,info);
        prefs(c).edit().putString("ready_version",info.version).putString("ready_notes",info.notes).apply();
        if(!Thread.currentThread().isInterrupted())notifyVersion(c,info,true);
        return info;
    }

    @Override public boolean onStartJob(final JobParameters params){
        worker=new Thread(new Runnable(){public void run(){
            boolean retry=false;
            try{check(getApplicationContext());}
            catch(Exception e){retry=true;android.util.Log.w("Rifornimento","Aggiornamento automatico",e);}
            if(!Thread.currentThread().isInterrupted())jobFinished(params,retry);
        }});
        worker.start();
        return true;
    }
    @Override public boolean onStopJob(JobParameters params){
        if(worker!=null)worker.interrupt();
        return true;
    }
}
