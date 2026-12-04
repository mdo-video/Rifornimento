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
    private static final int JOB=13501, NOTICE=12502;
    private Thread worker;

    static SharedPreferences prefs(Context c){return c.getSharedPreferences("auto_updates",Context.MODE_PRIVATE);}

    static void schedule(Context c){
        try {
            JobScheduler js=(JobScheduler)c.getSystemService(Context.JOB_SCHEDULER_SERVICE);
            if(js==null)return;
            js.cancel(12501);
            for(JobInfo j:js.getAllPendingJobs())if(j.getId()==JOB)return;
            int result=js.schedule(new JobInfo.Builder(JOB,new ComponentName(c,UpdateJob.class))
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                    .setPeriodic(15L*60*1000).setPersisted(true).build());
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
            type.getMethod("setDescription",String.class).invoke(channel,"Nuove versioni di Rifornimento pronte da installare");
            NotificationManager.class.getMethod("createNotificationChannel",type).invoke(nm,channel);
        }catch(Exception e){android.util.Log.w("Rifornimento","Canale notifiche",e);}
    }

    static synchronized void notifyReady(Context c,Updater.Info info){
        ensureChannel(c);
        if(!allowed(c)||!Updater.ready(c,info))return;
        try{
            NotificationManager nm=(NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE);
            if(nm==null)return;
            String version=info.version.replaceFirst("^v","");
            if(version.equals(prefs(c).getString("notified_verified","")))return;
            Notification.Builder builder=new Notification.Builder(c);
            Notification.Builder.class.getMethod("setChannelId",String.class).invoke(builder,CHANNEL);
            Intent intent=new Intent(c,MainActivity.class).putExtra(OPEN_READY,true)
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
            PendingIntent tap=PendingIntent.getActivity(c,NOTICE,intent,0x08000000|0x04000000);
            nm.notify(NOTICE,builder.setSmallIcon(R.drawable.i_update)
                    .setContentTitle("Aggiornamento Rifornimento "+version)
                    .setContentText("Già scaricato. Tocca per installare.")
                    .setCategory(Notification.CATEGORY_STATUS)
                    .setContentIntent(tap).setAutoCancel(true).build());
            // Segna come consegnata solo se il sistema conferma che è presente.
            Object[] active=(Object[])NotificationManager.class.getMethod("getActiveNotifications").invoke(nm);
            for(Object item:active)if(((Integer)item.getClass().getMethod("getId").invoke(item))==NOTICE){
                prefs(c).edit().putString("notified_verified",version).apply();break;
            }
        }catch(Exception e){android.util.Log.w("Rifornimento","Notifica aggiornamento",e);}
    }

    static void notifyCached(Context c){
        String version=Updater.cachedVersion(c);
        if(version.isEmpty())return;
        Updater.Info info=new Updater.Info();info.version=version;
        notifyReady(c,info);
    }

    static synchronized Updater.Info check(Context c) throws java.io.IOException {
        prefs(c).edit().putLong("last_attempt",System.currentTimeMillis()).apply();
        notifyCached(c);
        Updater.Info info=Updater.latest();
        Prefs.setLastCheck(c,System.currentTimeMillis());
        if(info==null || !Updater.newer(info.version,Updater.installed(c)))return null;
        Updater.prepare(c,info);
        prefs(c).edit().putString("ready_version",info.version).putString("ready_notes",info.notes).apply();
        if(!Thread.currentThread().isInterrupted())notifyReady(c,info);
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
