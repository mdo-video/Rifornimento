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
    private static final int JOB=12501, NOTICE=12502;
    private Thread worker;

    static SharedPreferences prefs(Context c){return c.getSharedPreferences("auto_updates",Context.MODE_PRIVATE);}

    static void schedule(Context c){
        try {
            JobScheduler js=(JobScheduler)c.getSystemService(Context.JOB_SCHEDULER_SERVICE);
            if(js==null)return;
            for(JobInfo j:js.getAllPendingJobs())if(j.getId()==JOB)return;
            int result=js.schedule(new JobInfo.Builder(JOB,new ComponentName(c,UpdateJob.class))
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                    .setPeriodic(6L*60*60*1000).setPersisted(true).build());
            if(result!=JobScheduler.RESULT_SUCCESS)android.util.Log.w("Rifornimento","Pianificazione aggiornamenti non disponibile");
        } catch(RuntimeException e) {
            android.util.Log.w("Rifornimento","Pianificazione aggiornamenti non disponibile; controllo in primo piano ancora attivo",e);
        }
    }

    static boolean allowed(Context c){
        return android.os.Build.VERSION.SDK_INT<33 || c.checkSelfPermission(PERMISSION)==android.content.pm.PackageManager.PERMISSION_GRANTED;
    }

    static void notifyReady(Context c,Updater.Info info){
        if(!allowed(c)||!Updater.ready(c,info))return;
        if(info.version.equals(prefs(c).getString("notified","")))return;
        try {
            NotificationManager nm=(NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE);
            if(nm==null)return;
            Notification.Builder builder=new Notification.Builder(c);
            if(android.os.Build.VERSION.SDK_INT>=26){
                Class<?> channel=Class.forName("android.app.NotificationChannel");
                Object instance=channel.getConstructor(String.class,CharSequence.class,int.class)
                        .newInstance(CHANNEL,"Aggiornamenti app",3);
                nm.getClass().getMethod("createNotificationChannel",channel).invoke(nm,instance);
                Notification.Builder.class.getMethod("setChannelId",String.class).invoke(builder,CHANNEL);
            }
            Intent intent=new Intent(c,MainActivity.class).putExtra(OPEN_READY,true)
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
            PendingIntent tap=PendingIntent.getActivity(c,NOTICE,intent,0x08000000|0x04000000);
            nm.notify(NOTICE,builder.setSmallIcon(R.drawable.i_update)
                    .setContentTitle("Rifornimento "+info.version+" pronto")
                    .setContentText("Tocca per installare l'aggiornamento")
                    .setContentIntent(tap).setAutoCancel(true).build());
            prefs(c).edit().putString("notified",info.version).apply();
        }catch(Exception e){android.util.Log.w("Rifornimento","Notifica aggiornamento",e);}
    }

    static Updater.Info check(Context c) throws java.io.IOException {
        Updater.Info info=Updater.latest();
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
