package com.mdovideo.rifornimento;

import android.Manifest;
import android.app.*;
import android.bluetooth.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.*;
import java.util.concurrent.*;

/** User-visible, read-only OBD monitor. One socket owner for both manual and automatic reads.
 * Starts only from visible UI. No reboot receiver, no wake lock, no ECU writes.
 */
public final class ObdAutoService extends Service {
    static final String AUTO="auto",VISIBLE="visible",MANUAL="manual";
    private static final String CHANNEL="obd_connection",STOP="obd.stop",READ="obd.read";
    private static final int NOTICE=18901;
    private static final Handler MAIN=new Handler(Looper.getMainLooper());
    private static int visibleCount;
    private static ObdAutoService current;
    static final class State {
        final String vehicle,mac,message;
        final boolean busy,monitor;
        final ObdSession.Result data;
        final long at;
        State(String vehicle,String mac,String message,boolean busy,boolean monitor,ObdSession.Result data,long at){
            this.vehicle=vehicle;this.mac=mac;this.message=message;this.busy=busy;this.monitor=monitor;this.data=data;this.at=at;
        }
    }
    private static volatile State last;
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final Handler h=new Handler(Looper.getMainLooper());
    private final Object lock=new Object();
    private ObdSession socket;
    private volatile int generation;
    private String vehicle="",mac="";
    private boolean busy,oneShot,stopped,scheduled;
    private int failures;
    private long idleSince;
    private final Runnable tick=()->{scheduled=false;probe();};
    static SharedPreferences links(Context c){return c.getSharedPreferences("obd_device_links",Context.MODE_PRIVATE);}
    static String address(Context c,String id){return links(c).getString(id,"");}
    static String mode(Context c,String id){String m=links(c).getString("mode:"+id,AUTO);return VISIBLE.equals(m)||MANUAL.equals(m)?m:AUTO;}
    static void setMode(Context c,String id,String mode){links(c).edit().putString("mode:"+id,mode).apply();}
    static boolean permitted(Context c){return Build.VERSION.SDK_INT<31||c.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)==PackageManager.PERMISSION_GRANTED;}
    static State state(Context c,String id){State s=last;return s!=null&&s.vehicle.equals(id)&&s.mac.equals(address(c,id))?s:null;}
    static boolean visible(){return visibleCount>0;}
    static void shown(){visibleCount++;}
    static void hidden(){visibleCount=Math.max(0,visibleCount-1);MAIN.postDelayed(()->{if(!visible()&&current!=null&&VISIBLE.equals(mode(current,current.vehicle)))current.stopMonitor("App in background");},1200);}
    static void sync(Context c){
        String id=Garage.active(c),m=mode(c,id),a=address(c,id);
        if(!permitted(c)||a.isEmpty()||MANUAL.equals(m)){
            if(current!=null&&(!current.vehicle.equals(id)||!current.mac.equals(a)||!current.oneShot))current.stopMonitor("Monitoraggio non attivo");
            return;
        }
        if(!visible())return;
        if(current!=null&&!current.stopped&&current.vehicle.equals(id)&&current.mac.equals(a)&&!current.oneShot)return;
        start(c,false);
    }
    static void readNow(Context c){if(permitted(c)&&!address(c,Garage.active(c)).isEmpty())start(c,true);}
    private static void start(Context c,boolean read){
        try{Intent i=new Intent(c,ObdAutoService.class);if(read)i.setAction(READ);c.startForegroundService(i);}
        catch(RuntimeException e){String id=Garage.active(c);last=new State(id,address(c,id),"Android non ha consentito l'avvio. Riapri Rifornimento.",false,false,null,0);}
    }
    @Override public void onCreate(){super.onCreate();current=this;
        NotificationManager nm=getSystemService(NotificationManager.class);
        NotificationChannel ch=new NotificationChannel(CHANNEL,"Connessione OBD",NotificationManager.IMPORTANCE_LOW);
        ch.setDescription("Monitoraggio Bluetooth del veicolo associato");nm.createNotificationChannel(ch);
    }
    private Notification notification(String status){
        Intent open=new Intent(this,ObdActivity.class);
        PendingIntent pi=PendingIntent.getActivity(this,0,open,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        PendingIntent stop=PendingIntent.getService(this,1,new Intent(this,ObdAutoService.class).setAction(STOP),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(this,CHANNEL).setSmallIcon(R.drawable.i_car).setContentTitle("Rifornimento · OBD").setContentText(status).setContentIntent(pi).setOngoing(true).setOnlyAlertOnce(true).addAction(new Notification.Action.Builder(android.graphics.drawable.Icon.createWithResource(this,R.drawable.i_car),"Disattiva",stop).build()).build();
    }
    @Override public int onStartCommand(Intent intent,int flags,int startId){
        if(intent!=null&&STOP.equals(intent.getAction())){
            if(!vehicle.isEmpty())setMode(this,vehicle,MANUAL);
            stopMonitor("Auto-connessione disattivata");return START_NOT_STICKY;
        }
        try{startForeground(NOTICE,notification("Preparazione connessione"));}
        catch(RuntimeException e){stopMonitor("Permessi Bluetooth mancanti");return START_NOT_STICKY;}
        String id=Garage.active(this),a=address(this,id),m=mode(this,id);
        boolean manualRequest=intent!=null&&READ.equals(intent.getAction());
        if(!permitted(this)||a.isEmpty()||(!manualRequest&&MANUAL.equals(m))){stopMonitor("Modulo non configurato");return START_NOT_STICKY;}
        boolean changed=!id.equals(vehicle)||!a.equals(mac)||stopped;
        if(changed){
            cancelProbe();vehicle=id;mac=a;failures=0;idleSince=0;stopped=false;
        }
        oneShot=MANUAL.equals(m);
        if(!busy&&(changed||manualRequest||last==null||!last.monitor)){
            h.removeCallbacks(tick);scheduled=false;probe();
        }else if(!busy&&!scheduled){schedule(ObdRetry.SAMPLE_MS);}
        return START_NOT_STICKY;
    }
    private boolean valid(){
        return !stopped&&permitted(this)&&vehicle.equals(Garage.active(this))&&mac.equals(address(this,vehicle))&&
            (oneShot||!MANUAL.equals(mode(this,vehicle)))&&(!VISIBLE.equals(mode(this,vehicle))||visible());
    }
    private void publish(String message,boolean reading,boolean monitor,ObdSession.Result data,long at){
        last=new State(vehicle,mac,message,reading,monitor,data,at);
        if(monitor)getSystemService(NotificationManager.class).notify(NOTICE,notification(message));
    }
    private void probe(){
        if(busy)return;
        if(!valid()){stopMonitor("Monitoraggio sospeso");return;}
        BluetoothDevice d;
        try{
            BluetoothManager bm=(BluetoothManager)getSystemService(BLUETOOTH_SERVICE);
            BluetoothAdapter adapter=bm==null?null:bm.getAdapter();
            if(adapter==null||!adapter.isEnabled()){failed("Bluetooth spento");return;}
            d=adapter.getRemoteDevice(mac);
            if(d.getBondState()!=BluetoothDevice.BOND_BONDED){stopMonitor("Associa nuovamente il modulo");return;}
        }catch(RuntimeException e){failed("Modulo non disponibile");return;}
        final int token=++generation;
        busy=true;
        State old=state(this,vehicle);
        publish("Connessione e lettura OBD…",true,true,old==null?null:old.data,old==null?0:old.at);
        worker.execute(()->{
            ObdSession local=null;ObdSession.Result result=null;
            try{
                local=new ObdSession(d);
                synchronized(lock){if(token!=generation){local.close();return;}socket=local;}
                result=local.read();
            }catch(Exception ignored){}
            finally{if(local!=null)local.close();synchronized(lock){if(socket==local)socket=null;}}
            final ObdSession.Result data=result;
            h.post(()->complete(token,data));
        });
    }
    private void complete(int token,ObdSession.Result data){
        if(token!=generation||stopped)return;
        busy=false;
        if(!valid()){stopMonitor("Monitoraggio sospeso");return;}
        if(data==null||data.values.isEmpty()){failed("Centralina non raggiungibile");return;}
        failures=0;
        Double rpm=data.values.get(0x0C),speed=data.values.get(0x0D);
        boolean moving=(rpm!=null&&rpm>0)||(speed!=null&&speed>0);
        long now=SystemClock.elapsedRealtime();
        if(moving)idleSince=0;else if(idleSince==0)idleSince=now;
        if(oneShot){publish("Lettura conclusa · modulo disconnesso",false,false,data,now);finish();return;}
        publish("Dati letti · "+(moving?"motore attivo":"in attesa"),false,true,data,now);
        if(idleSince!=0&&now-idleSince>=ObdRetry.MAX_IDLE_MS){stopMonitor("Monitoraggio sospeso dopo inattività");return;}
        schedule(moving?ObdRetry.SAMPLE_MS:120000L);
    }
    private void failed(String reason){
        busy=false;failures++;
        long now=SystemClock.elapsedRealtime();if(idleSince==0)idleSince=now;
        if(oneShot){publish(reason,false,false,null,0);finish();return;}
        if(now-idleSince>=ObdRetry.MAX_IDLE_MS){stopMonitor("Monitoraggio sospeso dopo inattività");return;}
        long delay=ObdRetry.delay(failures);
        publish(reason+" · riprovo tra "+delay/1000+" s",false,true,null,0);
        schedule(delay);
    }
    private void schedule(long delay){h.removeCallbacks(tick);scheduled=true;h.postDelayed(tick,delay);}
    private void cancelProbe(){
        h.removeCallbacks(tick);scheduled=false;
        synchronized(lock){generation++;if(socket!=null)socket.close();socket=null;}
        busy=false;
    }
    private void finish(){stopped=true;cancelProbe();stopForeground(STOP_FOREGROUND_REMOVE);stopSelf();}
    private void stopMonitor(String reason){
        State s=state(this,vehicle);
        publish(reason,false,false,s==null?null:s.data,s==null?0:s.at);finish();
    }
    @Override public void onDestroy(){
        cancelProbe();worker.shutdownNow();
        if(current==this){current=null;State s=last;if(s!=null&&s.monitor)last=new State(s.vehicle,s.mac,"Monitoraggio terminato",false,false,s.data,s.at);}
        super.onDestroy();
    }
    @Override public IBinder onBind(Intent intent){return null;}
}
