package com.mdovideo.rifornimento;

import android.Manifest;
import android.app.*;
import android.bluetooth.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.*;
import java.io.IOException;
import java.util.concurrent.*;
import java.util.*;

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
        final ObdStatus.Stage stage;
        final ObdSession.Result data;
        final long at,wallAt;
        State(String vehicle,String mac,String message,boolean busy,boolean monitor,ObdSession.Result data,long at){
            this(vehicle,mac,message,busy,monitor,data,at,ObdStatus.Stage.IDLE);
        }
        State(String vehicle,String mac,String message,boolean busy,boolean monitor,ObdSession.Result data,long at,ObdStatus.Stage stage){
            this(vehicle,mac,message,busy,monitor,data,at,stage,at>0?System.currentTimeMillis()-Math.max(0,SystemClock.elapsedRealtime()-at):0);
        }
        State(String vehicle,String mac,String message,boolean busy,boolean monitor,ObdSession.Result data,long at,ObdStatus.Stage stage,long wallAt){
            this.vehicle=vehicle;this.mac=mac;this.message=message;this.busy=busy;this.monitor=monitor;this.data=data;this.at=at;this.stage=stage;this.wallAt=wallAt;
        }
    }
    private static volatile State last;
    private static final Map<String,State> savedStates=new HashMap<>();
    private ObdSnapshot sessionSnapshot;
    private long persistedAt;
    private static State savedState(Context c,String id){
        if(!Garage.ids(c).contains(id))return null;
        State cached=savedStates.get(id);String mac=address(c,id);
        if(cached!=null&&cached.mac.equals(mac))return cached;
        ObdSnapshot saved=ObdSnapshotStore.read(c,id);if(saved==null)return null;
        State s=new State(id,mac,"Ultima sessione salvata · OBD non collegato",false,false,ObdSnapshotStore.display(saved),0,ObdStatus.Stage.IDLE,saved.at);
        savedStates.put(id,s);return s;
    }
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final Handler h=new Handler(Looper.getMainLooper());
    private final Object lock=new Object();
    private ObdSession socket;
    private volatile int generation;
    private String vehicle="",mac="";
    private boolean busy,oneShot,stopped,scheduled,explicitRead,hadLive;
    private int failures;
    private boolean fiatAttempted;
    private long fiatLastAttempt=-1;
    private volatile boolean fiatRequested;
    private long burstStart,quietUntil,nextTickUptime;
    private boolean discovered,discoveryRunning,receiverRegistered;
    private int missedScans;
    private final Runnable discoveryTimeout=()->endDiscovery(false);
    private final BroadcastReceiver discoveryReceiver=new BroadcastReceiver(){
        @Override public void onReceive(Context c,Intent intent){
            String action=intent.getAction();
            if(BluetoothDevice.ACTION_FOUND.equals(action)&&discoveryRunning){
                BluetoothDevice d=intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE);
                if(d!=null&&mac.equalsIgnoreCase(d.getAddress()))endDiscovery(true);
            }else if(BluetoothAdapter.ACTION_DISCOVERY_FINISHED.equals(action)&&discoveryRunning)endDiscovery(false);
            else if(BluetoothAdapter.ACTION_STATE_CHANGED.equals(action)&&intent.getIntExtra(BluetoothAdapter.EXTRA_STATE,-1)==BluetoothAdapter.STATE_ON&&!stopped&&!busy){h.removeCallbacks(tick);scheduled=false;seek();}
        }
    };
    private final HealthMonitor healthMonitor=new HealthMonitor();
    private final ObdFuelGuard fuelGuard=new ObdFuelGuard();
    private final ObdRange obdRange=new ObdRange();
    private String rangeProfile="";
    private ObdStatus.Stage phase=ObdStatus.Stage.IDLE;
    private long idleSince;
    private final Runnable tick=()->{scheduled=false;nextTickUptime=0;seek();};
    static SharedPreferences links(Context c){return c.getSharedPreferences("obd_device_links",Context.MODE_PRIVATE);}
    static String address(Context c,String id){return links(c).getString(id,"");}
    static String mode(Context c,String id){String m=links(c).getString("mode:"+id,AUTO);return VISIBLE.equals(m)||MANUAL.equals(m)?m:AUTO;}
    static void setMode(Context c,String id,String mode){links(c).edit().putString("mode:"+id,mode).apply();}
    static boolean permitted(Context c){return Build.VERSION.SDK_INT<31||c.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)==PackageManager.PERMISSION_GRANTED;}
    static State state(Context c,String id){State s=last;return s!=null&&s.vehicle.equals(id)&&s.mac.equals(address(c,id))?s:savedState(c,id);}
    static ObdStatus.Dashboard dashboardStatus(Context c,String id){
        boolean configured=!address(c,id).isEmpty();
        State s=configured?state(c,id):null;
        ObdAutoService active=current;
        boolean scanning=active!=null&&!active.stopped&&active.vehicle.equals(id)&&active.mac.equals(address(c,id))&&active.discoveryRunning;
        return ObdStatus.dashboard(configured,permitted(c),s==null?ObdStatus.Stage.IDLE:s.stage,s!=null&&s.monitor,scanning);
    }
    static String summary(Context c,String id){
        if(!permitted(c))return "Permesso Bluetooth da concedere";
        if(address(c,id).isEmpty())return "Modulo da selezionare";
        State s=state(c,id);if(waitingPresence(c,id)&&(s==null||!s.monitor))return "In attesa del Bluetooth auto";return s==null?"Associato · non collegato":s.stage==ObdStatus.Stage.READ_OK&&s.monitor?"Centralina collegata · LIVE":ObdStatus.label(s.stage);
    }
    static boolean fiatEligible(Context c){return FiatOdometer.eligible(Prefs.carModel(c),Prefs.carDetails(c));}
    private static String fiatKey(Context c,String id){return "fiat_odo:"+id+":"+Garage.profile(c,id).getString("car","")+":"+Garage.profile(c,id).getString("carDetails","");}
    static String fiatReport(Context c,String id){return links(c).getString(fiatKey(c,id),"");}
    static long fiatReportTime(Context c,String id){return links(c).getLong(fiatKey(c,id)+":time",0L);}
    static String fiatComparison(Context c,String id){return links(c).getString(fiatKey(c,id)+":comparison","");}
    static boolean fiatCalibrationEnabled(Context c,String id){return links(c).getBoolean(fiatKey(c,id)+":calibration_enabled",true);}
    static void setFiatCalibrationEnabled(Context c,String id,boolean enabled){links(c).edit().putBoolean(fiatKey(c,id)+":calibration_enabled",enabled).apply();}
    static Double fiatCalibratedKm(Context c,String id){
        if(!fiatCalibrationEnabled(c,id))return null;
        return FiatOdometer.calibrated(fiatComparison(c,id),fiatReport(c,id),fiatReportTime(c,id));
    }
    static final class GarageKm {
        final int km;final long at;final String source;final boolean estimated;
        GarageKm(int km,long at,String source,boolean estimated){this.km=km;this.at=at;this.source=source;this.estimated=estimated;}
        String label(){return km<0?"Non registrato":String.format(Locale.ITALY,"%,d km · %s",km,source);}
    }
    static GarageKm garageKm(Context c,String id){
        List<VehicleCare.Reading> readings=VehicleCare.readings(c,id);
        VehicleCare.Reading last=readings.isEmpty()?null:readings.get(readings.size()-1);
        int confirmed=last==null?-1:last.km;long confirmedAt=last==null?0:last.time;
        String source="Registro";
        String comparison=fiatComparison(c,id);
        int dashboard=FiatOdometer.comparisonDashboard(comparison);long dashboardAt=FiatOdometer.comparisonTime(comparison);
        if(dashboard>=confirmed&&dashboard>=0&&dashboardAt>=confirmedAt){confirmed=dashboard;confirmedAt=dashboardAt;source="Cruscotto confermato";}
        Double estimate=fiatCalibratedKm(c,id);long readAt=fiatReportTime(c,id);
        if(FiatOdometer.preferEstimate(estimate,readAt,confirmed,confirmedAt)){
            return new GarageKm((int)Math.floor(estimate+1e-6),readAt,"Stima OBD calibrata",true);
        }
        return new GarageKm(confirmed,confirmedAt,source,false);
    }
    static String fiatLastAttempt(Context c,String id){return links(c).getString(fiatKey(c,id)+":last_attempt","");}
    static String fiatPreviousComparison(Context c,String id){return links(c).getString(fiatKey(c,id)+":comparison_previous","");}
    static boolean saveFiatComparison(Context c,String id,int dashboard,String report,long at){
        if(!id.equals(Garage.active(c))||dashboard<0||dashboard>3000000||FiatOdometer.reportKm(report)==null||at<=0||!report.equals(fiatReport(c,id))||at!=fiatReportTime(c,id))return false;
        long age=System.currentTimeMillis()-at;
        if(age<0||age>300000L)return false;
        String key=fiatKey(c,id)+":comparison";
        String value=dashboard+";"+at+";"+report;
        android.content.SharedPreferences store=links(c);
        String previous=store.getString(key,"");
        String[] p=previous.split(";",3);
        android.content.SharedPreferences.Editor edit=store.edit();
        if(p.length==3&&!p[1].equals(Long.toString(at)))edit.putString(key+"_previous",previous);
        return edit.putString(key,value).commit();
    }
    static void requestFiatTest(Context c){
        if(!fiatEligible(c)||!permitted(c)||address(c,Garage.active(c)).isEmpty())return;
        if(current!=null&&!current.stopped&&current.vehicle.equals(Garage.active(c))){current.fiatRequested=true;current.fiatAttempted=false;if(!current.busy)readNow(c);}
        else{links(c).edit().putBoolean("fiat_test_requested:"+Garage.active(c),true).apply();readNow(c);}
    }
    static boolean scanPermitted(Context c){return Build.VERSION.SDK_INT>=31?c.checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN)==PackageManager.PERMISSION_GRANTED:c.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED;}
    static String connectionMessage(Context c,String id,String fallback){
        ObdAutoService service=current;
        if(service==null||service.stopped||service.busy||!service.scheduled||
            service.phase!=ObdStatus.Stage.ERROR||service.burstStart<=0||
            !service.vehicle.equals(id)||!service.mac.equals(address(c,id)))return fallback;
        long remaining=ObdRetry.remainingSeconds(service.nextTickUptime,SystemClock.uptimeMillis());
        return remaining>0?"Modulo rilevato · nuovo tentativo tra "+remaining+" s":"Avvio nuovo tentativo…";
    }
    static boolean visible(){return visibleCount>0;}
    static void presenceChanged(Context c,boolean here){
        String id=Garage.active(c);
        if(here&&AUTO.equals(mode(c,id))&&permitted(c)&&!address(c,id).isEmpty()){
            if(current!=null&&!current.stopped&&current.vehicle.equals(id)&&current.mac.equals(address(c,id))){if(!current.busy&&current.phase!=ObdStatus.Stage.READ_OK){current.failures=0;current.idleSince=0;current.quietUntil=0;current.burstStart=SystemClock.elapsedRealtime();current.stopDiscovery();current.h.removeCallbacks(current.tick);current.scheduled=false;current.probe();}}
            else start(c,false);
        }else if(!here&&current!=null&&current.vehicle.equals(id)&&!current.explicitRead)current.stopMonitor("In attesa del Bluetooth auto");
    }
    static boolean waitingPresence(Context c,String id){return AUTO.equals(mode(c,id))&&ObdPresence.configured(c,id)&&!ObdPresence.present(c,id);}
    static void reconfigure(Context c){String id=Garage.active(c);if(waitingPresence(c,id)){if(current!=null)current.stopMonitor("In attesa del Bluetooth auto");}else sync(c);}
    static void shown(){visibleCount++;}
    static void hidden(){visibleCount=Math.max(0,visibleCount-1);MAIN.postDelayed(()->{if(!visible()&&current!=null&&VISIBLE.equals(mode(current,current.vehicle)))current.stopMonitor("App in background");},1200);}
    static void sync(Context c){
        String id=Garage.active(c),m=mode(c,id),a=address(c,id);
        if(!permitted(c)||a.isEmpty()||MANUAL.equals(m)){
            if(current!=null&&(!current.vehicle.equals(id)||!current.mac.equals(a)||!current.oneShot))current.stopMonitor("Monitoraggio non attivo");
            return;
        }
        if(waitingPresence(c,id)){if(current!=null&&!current.explicitRead)current.stopMonitor("In attesa del Bluetooth auto");return;}
        if(!visible())return;
        if(current!=null&&!current.stopped&&current.vehicle.equals(id)&&current.mac.equals(a)&&!current.oneShot)return;
        start(c,false);
    }
    static void readNow(Context c){if(permitted(c)&&!address(c,Garage.active(c)).isEmpty())start(c,true);}
    private static void start(Context c,boolean read){
        try{Intent i=new Intent(c,ObdAutoService.class);if(read)i.setAction(READ);c.startForegroundService(i);}
        catch(RuntimeException e){String id=Garage.active(c);State saved=savedState(c,id);last=new State(id,address(c,id),"Android non ha consentito l'avvio. Riapri Rifornimento.",false,false,saved==null?null:saved.data,0,ObdStatus.Stage.ERROR,saved==null?0:saved.wallAt);}
    }
    @Override public void onCreate(){super.onCreate();current=this;
        NotificationManager nm=getSystemService(NotificationManager.class);
        NotificationChannel ch=new NotificationChannel(CHANNEL,"Connessione OBD",NotificationManager.IMPORTANCE_LOW);
        ch.setDescription("Monitoraggio Bluetooth del veicolo associato");nm.createNotificationChannel(ch);
        NotificationChannel alert=new NotificationChannel("obd_connection_alert","Problemi collegamento OBD",NotificationManager.IMPORTANCE_DEFAULT);nm.createNotificationChannel(alert);
        IntentFilter filter=new IntentFilter();filter.addAction(BluetoothDevice.ACTION_FOUND);filter.addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED);filter.addAction(BluetoothAdapter.ACTION_STATE_CHANGED);
        if(Build.VERSION.SDK_INT>=33)registerReceiver(discoveryReceiver,filter,Context.RECEIVER_EXPORTED);else registerReceiver(discoveryReceiver,filter);receiverRegistered=true;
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
        if(!permitted(this)||a.isEmpty()||(!manualRequest&&(MANUAL.equals(m)||waitingPresence(this,id)))){stopMonitor("Modulo non configurato");return START_NOT_STICKY;}
        boolean changed=!id.equals(vehicle)||!a.equals(mac)||stopped;
        if(changed){
            flushSnapshot();cancelProbe();vehicle=id;mac=a;failures=0;idleSince=0;stopped=false;sessionSnapshot=null;persistedAt=0;hadLive=false;explicitRead=false;burstStart=quietUntil=0;missedScans=0;discovered=false;fiatAttempted=false;fiatLastAttempt=-1;fiatRequested=links(this).getBoolean("fiat_test_requested:"+id,false);links(this).edit().remove("fiat_test_requested:"+id).apply();
        }
        if(manualRequest){explicitRead=true;quietUntil=0;burstStart=SystemClock.elapsedRealtime();}
        oneShot=MANUAL.equals(m);
        if(!busy&&(changed||manualRequest||last==null||!last.monitor)){
            h.removeCallbacks(tick);scheduled=false;if(manualRequest||ObdPresence.configured(this,vehicle)){stopDiscovery();if(burstStart==0)burstStart=SystemClock.elapsedRealtime();probe();}else seek();
        }else if(!busy&&!scheduled){schedule(ObdRetry.SAMPLE_MS);}
        return START_NOT_STICKY;
    }
    private boolean valid(){
        return !stopped&&permitted(this)&&vehicle.equals(Garage.active(this))&&mac.equals(address(this,vehicle))&&
            (oneShot||!MANUAL.equals(mode(this,vehicle)))&&(!VISIBLE.equals(mode(this,vehicle))||visible())&&(explicitRead||!waitingPresence(this,vehicle));
    }
    private void publish(String message,boolean reading,boolean monitor,ObdSession.Result data,long at){
        State previous=last;
        if(data==null||at<=0){State saved=savedState(this,vehicle);if(saved!=null)last=new State(vehicle,mac,message,reading,monitor,saved.data,0,phase,saved.wallAt);else last=new State(vehicle,mac,message,reading,monitor,data,at,phase);}
        else last=new State(vehicle,mac,message,reading,monitor,data,at,phase);
        if(monitor&&(previous==null||!previous.message.equals(message)||!previous.vehicle.equals(vehicle)))getSystemService(NotificationManager.class).notify(NOTICE,notification(message));
    }
    private BluetoothAdapter bluetooth(){
        BluetoothManager bm=(BluetoothManager)getSystemService(BLUETOOTH_SERVICE);return bm==null?null:bm.getAdapter();
    }
    private void stopDiscovery(){
        h.removeCallbacks(discoveryTimeout);
        if(!discoveryRunning)return;
        discoveryRunning=false;
        try{BluetoothAdapter a=bluetooth();if(a!=null&&scanPermitted(this)&&a.isDiscovering())a.cancelDiscovery();}catch(RuntimeException ignored){}
    }
    private void seek(){
        if(busy||discoveryRunning)return;
        if(!valid()){stopMonitor("Monitoraggio sospeso");return;}
        synchronized(lock){if(socket!=null&&socket.isOpen()){probe();return;}}
        long now=SystemClock.elapsedRealtime();
        if(burstStart>0||oneShot||explicitRead||ObdPresence.configured(this,vehicle)){probe();return;}
        if(now<quietUntil){phase=ObdStatus.Stage.IDLE;publish("In attesa del prossimo rilevamento OBD",false,true,null,0);schedule(quietUntil-now);return;}
        try{
            BluetoothAdapter a=bluetooth();
            if(a==null||!a.isEnabled()){
                phase=ObdStatus.Stage.IDLE;publish("Bluetooth spento · in attesa di riattivazione",false,true,null,0);schedule(60000L);return;
            }
            if(!scanPermitted(this)){
                phase=ObdStatus.Stage.IDLE;publish("Ricerca Bluetooth non autorizzata · modalità compatibilità",false,true,null,0);probe();return;
            }
            // Discovery is an inquiry, not a connection. Filter to the saved MAC.
            if(a.isDiscovering()){schedule(15000L);return;}
            discoveryRunning=true;
            if(!a.startDiscovery()){discoveryRunning=false;probe();return;}
            phase=ObdStatus.Stage.IDLE;publish("Ricerca del modulo OBD nelle vicinanze",false,true,null,0);
            h.postDelayed(discoveryTimeout,ObdRetry.DISCOVERY_LIMIT_MS);
        }catch(RuntimeException e){stopDiscovery();probe();}
    }
    private void endDiscovery(boolean found){
        if(!discoveryRunning)return;
        stopDiscovery();if(!valid())return;
        if(found){missedScans=0;discovered=true;burstStart=SystemClock.elapsedRealtime();failures=0;probe();return;}
        // Some bonded Classic adapters accept RFCOMM but do not answer inquiry.
        // One compatibility probe after two empty inquiry windows, not a burst at home.
        if(++missedScans>=2){missedScans=0;probe();}
        else{phase=ObdStatus.Stage.IDLE;publish("Modulo non rilevato · attesa",false,true,null,0);schedule(ObdRetry.DISCOVERY_PAUSE_MS);}
    }
    private void alertManual(){
        Intent open=new Intent(this,ObdActivity.class);
        PendingIntent pi=PendingIntent.getActivity(this,2,open,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        Notification n=new Notification.Builder(this,"obd_connection_alert").setSmallIcon(R.drawable.i_car).setContentTitle("OBD non collegato").setContentText("Modulo rilevato ma connessione non riuscita. Apri Rifornimento e collega manualmente.").setContentIntent(pi).setAutoCancel(true).build();
        try{getSystemService(NotificationManager.class).notify(NOTICE+1,n);}catch(RuntimeException ignored){}
    }
    private void probe(){
        if(busy)return;
        if(!valid()){stopMonitor("Monitoraggio sospeso");return;}
        stopDiscovery();
        BluetoothDevice d;
        try{
            BluetoothManager bm=(BluetoothManager)getSystemService(BLUETOOTH_SERVICE);
            BluetoothAdapter adapter=bm==null?null:bm.getAdapter();
            if(adapter==null||!adapter.isEnabled()){phase=ObdStatus.Stage.IDLE;publish("Bluetooth spento · in attesa di riattivazione",false,true,null,0);schedule(60000L);return;}
            d=adapter.getRemoteDevice(mac);
            if(d.getBondState()!=BluetoothDevice.BOND_BONDED){stopMonitor("Associa nuovamente il modulo");return;}
        }catch(RuntimeException e){failed("Modulo non disponibile");return;}
        final int token=++generation;
        busy=true;
        State old=state(this,vehicle);
        final boolean reuse;
        synchronized(lock){reuse=socket!=null&&socket.isOpen();}
        if(!reuse){flushSnapshot();sessionSnapshot=null;persistedAt=0;fuelGuard.reset();obdRange.reset();phase=ObdStatus.Stage.CONNECTING;publish("Apertura collegamento Bluetooth…",true,true,null,0);}
        final boolean canTest=fiatEligible(this)&&FiatOdometer.dueAtStop(!fiatAttempted,fiatRequested,fiatCalibrationEnabled(this,vehicle)&&FiatOdometer.calibrationOffset(fiatComparison(this,vehicle))!=null,fiatLastAttempt,SystemClock.elapsedRealtime());
        final String reportKey=fiatKey(this,vehicle);
        worker.execute(()->{
            ObdSession local=null;ObdSession.Result result=null;
            String fiatReport=null;
            final ObdStatus.Stage[] reached={reuse?ObdStatus.Stage.ECU:ObdStatus.Stage.CONNECTING};
            try{
                synchronized(lock){if(token!=generation)return;local=socket;}
                if(local==null||!local.isOpen()){
                    local=new ObdSession(d);
                    synchronized(lock){if(token!=generation){local.close();return;}socket=local;}
                }
                result=local.read(stage->{reached[0]=stage;h.post(()->{if(token==generation&&!stopped&&busy){phase=stage;publish(ObdStatus.label(stage),true,true,null,0);}});});
                Double speed=result.values.get(0x0D);Long speedAt=result.sampled.get(0x0D);
                if(canTest&&speed!=null&&speed==0&&speedAt!=null&&SystemClock.elapsedRealtime()-speedAt<=15000L&&!result.values.containsKey(0xA6)){
                    try{fiatReport=local.testFiatOdometer();}catch(IOException|RuntimeException ex){fiatReport="NO|0|Interfaccia non risponde alla lettura avanzata";}
                }
            }catch(Exception ignored){}
            finally{if(result==null&&local!=null){local.close();synchronized(lock){if(socket==local)socket=null;}}}
            final ObdSession.Result data=result;
            final ObdStatus.Stage reachedStage=reached[0];
            final String tested=fiatReport;
            h.post(()->{if(token!=generation||stopped)return;if(tested!=null&&valid()&&reportKey.equals(fiatKey(this,vehicle))){fiatAttempted=true;fiatLastAttempt=SystemClock.elapsedRealtime();fiatRequested=false;
                // Keep the last successful sample on a transient timeout; do not make it look newer.
                android.content.SharedPreferences.Editor edit=links(this).edit();
                if(FiatOdometer.reportKm(tested)!=null||FiatOdometer.reportKm(fiatReport(this,vehicle))==null)
                    edit.putString(reportKey,tested).putLong(reportKey+":time",System.currentTimeMillis());
                edit.putString(reportKey+":last_attempt",tested).apply();}complete(token,data,reachedStage);});
        });
    }
    private void complete(int token,ObdSession.Result data,ObdStatus.Stage reached){
        if(token!=generation||stopped)return;
        busy=false;
        if(!valid()){stopMonitor("Monitoraggio sospeso");return;}
        if(data==null||(data.values.isEmpty()&&data.raw.isEmpty())){if(reached!=ObdStatus.Stage.CONNECTING&&burstStart==0)burstStart=SystemClock.elapsedRealtime();failed(ObdStatus.failure(reached));return;}
        long checkedAt=SystemClock.elapsedRealtime();
        Double reportedFuel=data.values.get(0x2F);
        Long fuelAt=data.sampled.get(0x2F);
        Integer level=ObdMetrics.fuelPercent(reportedFuel);
        int[] fuels=Prefs.supportedFuels(this);
        int previous=fuels.length==1?Prefs.fillLevelFor(this,fuels[0]):-1;
        boolean active=engineActive(data,checkedAt);
        boolean fuelRejected=level!=null&&(fuelAt==null||checkedAt-fuelAt>30000L||!fuelGuard.accept(previous,level,active,fuelAt));
        if(fuelRejected){
            // Do not write, publish or persist a suspect reading as actual fuel.
            data.values.remove(0x2F);data.sampled.remove(0x2F);
            if(!active&&level==0){
                failed("Lettura carburante zero non confermata · ultimo livello conservato");return;
            }
        }
        phase=ObdStatus.Stage.READ_OK;
        failures=0;hadLive=true;burstStart=0;quietUntil=0;discovered=false;getSystemService(NotificationManager.class).cancel(NOTICE+1);
        syncVehicle(data);
        recordTrip(data);
        if(!oneShot)healthMonitor.inspect(this,vehicle,data);
        ObdSnapshot fresh=ObdSnapshotStore.capture(data);
        if(fresh.usable()){
            sessionSnapshot=ObdSnapshot.merge(sessionSnapshot,fresh);
            // First valid read, then at most every five seconds, plus disconnect/stop flush.
            if(persistedAt==0||SystemClock.elapsedRealtime()-persistedAt>=5000)flushSnapshot();
        }
        Double rpm=data.values.get(0x0C),speed=data.values.get(0x0D);
        boolean moving=(rpm!=null&&rpm>0)||(speed!=null&&speed>0);
        boolean engineUnknown=rpm==null&&speed==null;
        long now=SystemClock.elapsedRealtime();
        if(moving||engineUnknown)idleSince=0;else if(idleSince==0)idleSince=now;
        if(oneShot){publish("Lettura conclusa · modulo disconnesso",false,false,data,now);finish();return;}
        publish(fuelRejected?"Centralina collegata · livello carburante da confermare; ultimo livello conservato":"Centralina collegata · aggiornamento continuo",false,true,data,now);
        if(idleSince!=0&&now-idleSince>=ObdRetry.PARKED_MS){flushSnapshot();cancelProbe();idleSince=0;hadLive=false;phase=ObdStatus.Stage.IDLE;publish("Motore inattivo · attesa del modulo",false,true,null,0);schedule(ObdRetry.DISCOVERY_PAUSE_MS);return;}
        schedule(moving||engineUnknown?1500L:15000L);
    }
    private static Double freshTripValue(ObdSession.Result data,int pid,long now,long window){
        Long at=data.sampled.get(pid);
        return at!=null&&now>=at&&now-at<=window?data.values.get(pid):null;
    }
    private TripRecorder tripRecorder(){return new TripRecorder(new java.io.File(getFilesDir(),"obd_trips/"+vehicle));}
    private void recordTrip(ObdSession.Result data){
        if(oneShot||vehicle.isEmpty())return;
        long now=SystemClock.elapsedRealtime();
        Long sample=data.sampled.get(0x0D);if(sample==null)sample=data.sampled.get(0x0C);
        if(sample==null||now-sample>15000L)return;
        long wall=System.currentTimeMillis()-(now-sample);
        try{
            int[] fuels=Prefs.supportedFuels(this);
            int fuel=fuels.length==1&&fuels[0]<=1?fuels[0]:-1;
            double reference=-1,price=-1;long lastPriceAt=-1;
            TripRecorder recorder=tripRecorder();
            TripRecorder.Trip existing=recorder.current();
            if(existing!=null&&wall-existing.end<=TripRecorder.MERGE_MS){reference=existing.reference;price=existing.price;}
            else if(fuel>=0){
                List<History.Entry> entries=Prefs.history(this);
                History.Consumption measured=History.measured(entries,fuel);
                double avg=measured.average();
                reference=measured.intervals>0&&Double.isFinite(avg)&&avg>=.5&&avg<=50?avg:Prefs.consumptionFor(this,fuel);
                for(History.Entry e:entries)if(e.fuel==fuel&&e.time>lastPriceAt&&e.time<=wall&&Double.isFinite(e.unitPrice())&&e.unitPrice()>0){
                    lastPriceAt=e.time;price=e.unitPrice();
                }
            }
            recorder.add(wall,freshTripValue(data,0x0D,now,15000L),freshTripValue(data,0x0C,now,15000L),
                fuel>=0?freshTripValue(data,0x5E,now,10000L):null,
                fuel==0?freshTripValue(data,0x10,now,10000L):null,
                freshTripValue(data,0x05,now,30000L),freshTripValue(data,0xA6,now,15000L),fuel,reference,price);
        }catch(IOException e){android.util.Log.w("TripRecorder","Salvataggio viaggio non riuscito",e);}
    }
    private void tripDisconnected(){
        if(vehicle.isEmpty())return;
        final TripRecorder recorder=tripRecorder();
        try{
            TripRecorder.Trip t=recorder.current();
            if(t==null||t.gap)return;
            recorder.disconnected();
            MAIN.postDelayed(()->{try{recorder.expire(System.currentTimeMillis());}
                catch(IOException e){android.util.Log.w("TripRecorder","Chiusura viaggio non riuscita",e);}},TripRecorder.MERGE_MS+1000L);
        }catch(IOException e){android.util.Log.w("TripRecorder","Salvataggio disconnessione non riuscito",e);}
    }
    private static boolean engineActive(ObdSession.Result data,long now){
        Double rpm=data.values.get(0x0C),speed=data.values.get(0x0D);
        Long r=data.sampled.get(0x0C),s=data.sampled.get(0x0D);
        if(rpm!=null&&r!=null&&now-r<=15000L)return rpm>0;
        return speed!=null&&s!=null&&now-s<=15000L&&speed>0;
    }
    private void syncVehicle(ObdSession.Result data){
        if(!vehicle.equals(Garage.active(this))||!mac.equals(address(this,vehicle)))return;
        int[] fuels=Prefs.supportedFuels(this);
        long now=SystemClock.elapsedRealtime();
        Long levelAt=data.sampled.get(0x2F),kmAt=data.sampled.get(0xA6);
        Integer level=levelAt!=null&&now-levelAt<30000?ObdMetrics.fuelPercent(data.values.get(0x2F)):null;
        if(fuels.length==1&&level!=null&&level!=Prefs.fillLevelFor(this,fuels[0]))Prefs.setFillLevelFor(this,fuels[0],level);
        if(fuels.length==1&&fuels[0]<=1){
            int fuel=fuels[0];
            String profile=vehicle+"|"+mac+"|"+Prefs.fuelKey(this,fuel);
            if(!profile.equals(rangeProfile)){rangeProfile=profile;obdRange.reset();}
            long wall=System.currentTimeMillis();
            if(level!=null)Prefs.noteObdLevel(this,fuel,level,wall);
            obdRange.add(data.values.get(0x0D),data.sampled.get(0x0D),data.values.get(0x5E),data.sampled.get(0x5E),now);
            Double average=obdRange.average();
            if(average!=null&&data.values.containsKey(0x5E)&&data.values.containsKey(0x0D))Prefs.noteObdAverage(this,fuel,average,wall);
        }else{obdRange.reset();rangeProfile="";}
        int old=VehicleCare.odometer(this,vehicle);
        Integer km=kmAt!=null&&now-kmAt<30000?ObdMetrics.odometer(data.values.get(0xA6),old):null;
        if(km!=null&&km!=old)VehicleCare.record(this,vehicle,km,System.currentTimeMillis());
    }
    private void flushSnapshot(){
        if(sessionSnapshot==null||!sessionSnapshot.usable()||!Garage.ids(this).contains(vehicle))return;
        ObdSnapshotStore.write(this,vehicle,sessionSnapshot);savedStates.remove(vehicle);persistedAt=SystemClock.elapsedRealtime();
    }
    private void failed(String reason){
        healthMonitor.reset();
        tripDisconnected();
        flushSnapshot();
        busy=false;failures++;phase=ObdStatus.Stage.ERROR;fuelGuard.reset();obdRange.reset();
        synchronized(lock){if(socket!=null)socket.close();socket=null;}
        long now=SystemClock.elapsedRealtime();if(idleSince==0)idleSince=now;
        if(oneShot){publish(reason,false,false,null,0);finish();return;}
        boolean triggered=AUTO.equals(mode(this,vehicle))&&ObdPresence.configured(this,vehicle);
        if(triggered&&!ObdPresence.present(this,vehicle)&&!explicitRead){stopMonitor("In attesa del prossimo collegamento Bluetooth auto");return;}
        if(hadLive&&burstStart==0){burstStart=now;hadLive=false;failures=1;}
        if(burstStart>0){
            if(ObdRetry.burstExpired(burstStart,now,failures)){
                alertManual();burstStart=0;explicitRead=false;discovered=false;failures=0;quietUntil=now+ObdRetry.COOLDOWN_MS;
                if(triggered){stopMonitor("Connessione non riuscita · collega manualmente");return;}
                phase=ObdStatus.Stage.ERROR;publish("Connessione non riuscita · collega manualmente se necessario",false,true,null,0);schedule(ObdRetry.COOLDOWN_MS);return;
            }
            publish("Modulo rilevato · riconnessione programmata",false,true,null,0);schedule(ObdRetry.RETRY_MS);return;
        }
        // No evidence of presence: no alert, no repeated connection burst.
        phase=ObdStatus.Stage.IDLE;
        publish("In attesa del modulo OBD",false,true,null,0);
        schedule(scanPermitted(this)?ObdRetry.DISCOVERY_PAUSE_MS:ObdRetry.COMPATIBILITY_MS);
    }
    private void schedule(long delay){h.removeCallbacks(tick);scheduled=true;nextTickUptime=SystemClock.uptimeMillis()+Math.max(0,delay);h.postAtTime(tick,nextTickUptime);}
    private void cancelProbe(){
        healthMonitor.reset();
        tripDisconnected();
        h.removeCallbacks(tick);scheduled=false;nextTickUptime=0;stopDiscovery();
        synchronized(lock){generation++;if(socket!=null)socket.close();socket=null;}
        busy=false;
    }
    private void finish(){stopped=true;flushSnapshot();cancelProbe();stopForeground(STOP_FOREGROUND_REMOVE);stopSelf();}
    private void stopMonitor(String reason){
        State s=state(this,vehicle);
        phase=ObdStatus.Stage.IDLE;
        flushSnapshot();publish(reason,false,false,null,0);finish();
    }
    @Override public void onDestroy(){
        flushSnapshot();cancelProbe();if(receiverRegistered){unregisterReceiver(discoveryReceiver);receiverRegistered=false;}worker.shutdownNow();
        if(current==this){current=null;State s=last;if(s!=null&&s.monitor){State saved=savedState(this,s.vehicle);last=saved==null?new State(s.vehicle,s.mac,"Monitoraggio terminato",false,false,s.data,s.at):saved;}}
        super.onDestroy();
    }
    @Override public IBinder onBind(Intent intent){return null;}
}


