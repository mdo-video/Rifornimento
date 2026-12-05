package com.mdovideo.rifornimento;
import android.app.job.JobService;
import android.app.job.JobScheduler;
import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.content.Context;
import android.content.ComponentName;
public class PriceJob extends JobService {
    private static final int ID=13101;
    private Thread worker;
    static void schedule(Context c){
        try{
            JobScheduler scheduler=(JobScheduler)c.getSystemService(Context.JOB_SCHEDULER_SERVICE);
            if(scheduler==null)return;
            for(JobInfo j:scheduler.getAllPendingJobs())if(j.getId()==ID)return;
            int result=scheduler.schedule(new JobInfo.Builder(ID,new ComponentName(c,PriceJob.class))
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setPeriodic(6L*60*60*1000).setPersisted(true).build());
            if(result!=JobScheduler.RESULT_SUCCESS)android.util.Log.w("Rifornimento","Pianificazione prezzi non disponibile");
        }catch(RuntimeException e){android.util.Log.w("Rifornimento","Pianificazione prezzi",e);}
    }
    @Override public boolean onStartJob(final JobParameters params){
        worker=new Thread(new Runnable(){public void run(){
            boolean retry=false;
            try{if(!Thread.currentThread().isInterrupted())retry=!Fuel.refreshCache(getFilesDir(),false);}
            catch(Exception e){retry=true;android.util.Log.w("Rifornimento","Prezzi in background",e);}
            if(!Thread.currentThread().isInterrupted()){FuelWidgets.refreshSaved(PriceJob.this);jobFinished(params,retry);}
        }});
        worker.start();return true;
    }
    @Override public boolean onStopJob(JobParameters params){if(worker!=null)worker.interrupt();return true;}
}
