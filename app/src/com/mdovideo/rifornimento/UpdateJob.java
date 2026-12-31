package com.mdovideo.rifornimento;

import android.app.NotificationManager;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.Context;
import android.content.SharedPreferences;

/** The MDO App Store owns update downloads and notifications. Retire legacy direct jobs. */
public class UpdateJob extends JobService {
    static final String OPEN_READY="install_ready_update";
    static final String PERMISSION="android.permission.POST_NOTIFICATIONS";
    static final String CHANNEL="app_updates";
    private static final int JOB=13502, NOTICE=12502;

    static SharedPreferences prefs(Context c){return c.getSharedPreferences("auto_updates",Context.MODE_PRIVATE);}
    static void schedule(Context c){
        try {
            JobScheduler js=(JobScheduler)c.getSystemService(Context.JOB_SCHEDULER_SERVICE);
            if(js!=null){js.cancel(12501);js.cancel(13501);js.cancel(JOB);}
            NotificationManager nm=(NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE);
            if(nm!=null)nm.cancel(NOTICE);
        }catch(RuntimeException e){android.util.Log.w("Rifornimento","Rimozione controllo aggiornamenti precedente",e);}
    }
    static boolean permissionGranted(Context c){
        return android.os.Build.VERSION.SDK_INT<33 || c.checkSelfPermission(PERMISSION)==android.content.pm.PackageManager.PERMISSION_GRANTED;
    }
    static boolean allowed(Context c){return false;}
    static void ensureChannel(Context c){}
    static Updater.Info available(Context c){return null;}
    static boolean readyRecorded(Context c,Updater.Info info){return false;}
    static void notifyVersion(Context c,Updater.Info info,boolean ready){}
    static void notifyCached(Context c){}
    static Updater.Info check(Context c) throws java.io.IOException {return null;}
    @Override public boolean onStartJob(JobParameters params){return false;}
    @Override public boolean onStopJob(JobParameters params){return false;}
}
