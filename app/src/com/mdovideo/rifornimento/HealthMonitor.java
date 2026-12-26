package com.mdovideo.rifornimento;
import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.*;
import java.util.*;

final class HealthMonitor {
    private static final String CHANNEL="obd_health_advisory";
    private final HealthRules rules=new HealthRules();
    private String previous="";
    void reset(){rules.reset();previous="";}
    private static Double fresh(ObdSession.Result data,int pid,long now,long window){
        Long at=data.sampled.get(pid);return at!=null&&at<=now&&now-at<=window?data.values.get(pid):null;
    }
    void inspect(Context c,String id,ObdSession.Result data){
        if(!HealthStore.enabled(c,id)){reset();return;}
        if(!id.equals(previous)){reset();previous=id;}
        long now=SystemClock.elapsedRealtime();
        Double pedal=fresh(data,0x5A,now,15000);
        for(HealthRules.Observation e:rules.inspect(now,fresh(data,0x0C,now,15000),data.sampled.get(0x0C),
            fresh(data,0x0D,now,15000),fresh(data,0x05,now,30000),data.sampled.get(0x05),
            fresh(data,0x42,now,30000),data.sampled.get(0x42),fresh(data,0x06,now,30000),data.sampled.get(0x06),pedal)){
            if(HealthStore.record(c,id,e,System.currentTimeMillis())&&HealthStore.notifications(c,id))notify(c,id,e);
        }
    }
    private static void notify(Context c,String id,HealthRules.Observation e){
        if(Build.VERSION.SDK_INT>=33&&c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)return;
        NotificationManager nm=c.getSystemService(NotificationManager.class);if(nm==null||!nm.areNotificationsEnabled())return;
        NotificationChannel channel=new NotificationChannel(CHANNEL,"Salute veicolo · osservazioni OBD",NotificationManager.IMPORTANCE_DEFAULT);
        channel.setDescription("Osservazioni tecniche persistenti; non sostituisce le spie del veicolo.");nm.createNotificationChannel(channel);
        int notice=(id+":"+e.code).hashCode()&0x3fffffff;
        Intent intent=new Intent(c,HealthActivity.class).putExtra("vehicle",id);
        PendingIntent open=PendingIntent.getActivity(c,notice,intent,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        Notification n=new Notification.Builder(c,CHANNEL).setSmallIcon(R.drawable.i_car).setContentTitle(e.title)
            .setContentText(Garage.title(c,id)+" · apri la bacheca").setStyle(new Notification.BigTextStyle().bigText(e.evidence))
            .setContentIntent(open).setAutoCancel(true).setOnlyAlertOnce(true).build();
        try{nm.notify(notice,n);}catch(RuntimeException ignored){}
    }
}
