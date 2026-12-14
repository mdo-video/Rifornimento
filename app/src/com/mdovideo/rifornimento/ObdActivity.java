package com.mdovideo.rifornimento;
import android.Manifest;
import android.app.AlertDialog;
import android.bluetooth.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.*;
import android.provider.Settings;
import android.widget.*;
import java.util.*;
/** First vehicle-specific capability check; all stored fuel changes require explicit confirmation. */
public class ObdActivity extends ThemedActivity {
    private static final int REQUEST_BT=91;
    private String vehicleId;
    private final Handler refresh=new Handler(Looper.getMainLooper());
    private ObdAutoService.State displayed;
    private boolean initialSuggestionShown;
    private final Runnable observe=new Runnable(){public void run(){ObdAutoService.State s=ObdAutoService.state(ObdActivity.this,vehicleId);if(s!=displayed){displayed=s;readState();build();}refresh.postDelayed(this,800);}};
    private boolean running;
    private ObdSession.Result result;
    private long resultAt;
    private String message="Associa prima l'adattatore ELM327 nelle impostazioni Bluetooth del telefono.";
    private android.content.SharedPreferences links(){return getSharedPreferences("obd_device_links",MODE_PRIVATE);}
    private String address(){return links().getString(vehicleId,"");}
    @Override protected void onCreate(Bundle b){super.onCreate(b);vehicleId=Garage.active(this);build();}
    @Override protected void onResume(){super.onResume();if(vehicleId!=null){readState();build();refresh.removeCallbacks(observe);refresh.post(observe);suggest();}}
    @Override protected void onStop(){refresh.removeCallbacks(observe);super.onStop();}
    private void readState(){ObdAutoService.State s=ObdAutoService.state(this,vehicleId);if(s!=null){running=s.busy;result=s.data;resultAt=s.at;message=s.message;}else{running=false;result=null;resultAt=0;message=address().isEmpty()?"Seleziona il modulo già abbinato al telefono.":"Modulo associato, collegamento non attivo.";}}
    private boolean permitted(){return Build.VERSION.SDK_INT<31||checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)==PackageManager.PERMISSION_GRANTED;}
    private BluetoothAdapter adapter(){BluetoothManager m=(BluetoothManager)getSystemService(BLUETOOTH_SERVICE);return m==null?null:m.getAdapter();}
    private void pair(){startActivity(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS));}
    private void bindDevice(BluetoothDevice d){
        String mac=d.getAddress();
        links().edit().putString(vehicleId,mac).apply();result=null;message="Modulo associato al profilo. Avvio collegamento…";
        if(ObdAutoService.MANUAL.equals(ObdAutoService.mode(this,vehicleId)))ObdAutoService.readNow(this);else ObdAutoService.sync(this);
        build();
    }
    private void suggest(){
        if(initialSuggestionShown||!permitted()||!address().isEmpty())return;
        initialSuggestionShown=true;
        BluetoothAdapter a=adapter();if(a==null||!a.isEnabled())return;
        List<BluetoothDevice> matches=new ArrayList<>();
        try{for(BluetoothDevice d:a.getBondedDevices())if(ObdStatus.likelyAdapter(d.getName()))matches.add(d);}catch(SecurityException e){return;}
        if(matches.size()==1){BluetoothDevice d=matches.get(0);new AlertDialog.Builder(this).setTitle("Modulo OBD già abbinato").setMessage(d.getName()+" · "+d.getAddress()+"\nUsarlo per "+Garage.title(this,vehicleId)+"?").setPositiveButton("Collega",(dialog,i)->bindDevice(d)).setNegativeButton("Non ora",null).show();}
    }
    private void choose(){
        if(!permitted()){requestPermissions(new String[]{Manifest.permission.BLUETOOTH_CONNECT},REQUEST_BT);return;}
        BluetoothAdapter a=adapter();
        if(a==null||!a.isEnabled()){pair();return;}
        List<BluetoothDevice> devices=new ArrayList<>(a.getBondedDevices());
        if(devices.isEmpty()){message="Nessun dispositivo associato. Abbina il modulo nelle impostazioni Bluetooth.";build();return;}
        devices.sort(Comparator.comparing(d->String.valueOf(d.getName())));
        String[] names=new String[devices.size()];for(int i=0;i<names.length;i++){BluetoothDevice d=devices.get(i);names[i]=(d.getName()==null?"Dispositivo Bluetooth":d.getName())+" · "+d.getAddress();}
        new AlertDialog.Builder(this).setTitle("Seleziona il tuo ELM327").setItems(names,(dialog,i)->{
            bindDevice(devices.get(i));
        }).setNegativeButton("Annulla",null).show();
    }
    @Override public void onRequestPermissionsResult(int r,String[] p,int[] grants){super.onRequestPermissionsResult(r,p,grants);if(r==REQUEST_BT){if(permitted())choose();else{message="Consenti Dispositivi nelle vicinanze per collegare il modulo.";build();}}}
    private void scan(){
        if(running)return;if(!permitted()||address().isEmpty()){choose();return;}
        if(!vehicleId.equals(Garage.active(this)))return;
        ObdAutoService.readNow(this);
    }
    private void chooseMode(){
        String[] modes={ObdAutoService.AUTO,ObdAutoService.VISIBLE,ObdAutoService.MANUAL};
        String[] labels={"Automatica · anche in background","Solo con app aperta","Manuale"};
        int selected=Arrays.asList(modes).indexOf(ObdAutoService.mode(this,vehicleId));
        new AlertDialog.Builder(this).setTitle("Modalità di collegamento").setSingleChoiceItems(labels,selected,(d,i)->{
            ObdAutoService.setMode(this,vehicleId,modes[i]);ObdAutoService.sync(this);d.dismiss();readState();build();
        }).setNegativeButton("Annulla",null).show();
    }
    private String modeLabel(){String m=ObdAutoService.mode(this,vehicleId);return ObdAutoService.MANUAL.equals(m)?"Manuale":ObdAutoService.VISIBLE.equals(m)?"Solo con app aperta":"Automatica";}
    private void applyLevel(){
        if(!canApply())return;final int level=(int)Math.round(result.values.get(0x2F));final int fuel=Prefs.supportedFuels(this)[0];
        new AlertDialog.Builder(this).setTitle("Aggiornare il serbatoio?").setMessage("Valore OBD: "+level+"%. Verifica che corrisponda all'indicatore reale dell'auto. Non verrà registrato un rifornimento.")
            .setPositiveButton("Applica",(d,w)->{if(canApply()&&(int)Math.round(result.values.get(0x2F))==level){Prefs.setFillLevelFor(this,fuel,level);message="Livello aggiornato manualmente dal dato OBD.";result=null;build();}})
            .setNegativeButton("Annulla",null).show();
    }
    private boolean canApply(){return !running&&result!=null&&result.values.containsKey(0x2F)&&SystemClock.elapsedRealtime()-resultAt<120000&&vehicleId.equals(Garage.active(this))&&Prefs.supportedFuels(this).length==1;}
    private void button(LinearLayout p,String text,int style,Runnable action,boolean enabled){Button b=Ui.button(this,text,style);b.setEnabled(enabled);b.setOnClickListener(v->action.run());p.addView(b,Ui.wide(this,8));}
    private void build(){
        if(vehicleId==null)return;
        Ui.Page p=Ui.page(this,"Diagnostica OBD",true);layoutPage=p;LinearLayout c=p.content;
        LinearLayout h=Ui.hero(this);h.addView(Ui.heading(this,Garage.title(this,vehicleId),20));h.addView(Ui.text(this,"ELM327 · Bluetooth Classic · sola lettura",13,Ui.MUTED),Ui.wide(this,6));
        h.addView(Ui.text(this,address().isEmpty()?"Modulo da associare":"Modulo associato · "+address(),13,Ui.MUTED),Ui.wide(this,4));
        ObdAutoService.State status=ObdAutoService.state(this,vehicleId);
        ObdStatus.Stage stage=status==null?ObdStatus.Stage.IDLE:status.stage;
        LinearLayout indicator=Ui.row(this);
        int tint=stage==ObdStatus.Stage.ERROR?Ui.DANGER:stage==ObdStatus.Stage.ECU||stage==ObdStatus.Stage.READ_OK?Ui.ACCENT:Ui.MUTED;
        android.view.View dot=new android.view.View(this);dot.setBackground(Ui.shape(this,tint,6));
        indicator.addView(dot,new LinearLayout.LayoutParams(Ui.dp(this,10),Ui.dp(this,10)));
        TextView stateLabel=Ui.heading(this,ObdAutoService.summary(this,vehicleId),18);stateLabel.setPadding(Ui.dp(this,10),0,0,0);indicator.addView(stateLabel,new LinearLayout.LayoutParams(0,-2,1));
        h.addView(indicator,Ui.wide(this,12));
        h.addView(Ui.text(this,message,14,Ui.TEXT),Ui.wide(this,8));
        if(result!=null&&resultAt>0)h.addView(Ui.text(this,"Ultima lettura: "+android.text.format.DateFormat.getTimeFormat(this).format(new java.util.Date(System.currentTimeMillis()-(SystemClock.elapsedRealtime()-resultAt))),12,Ui.MUTED),Ui.wide(this,4));
        if(running){ProgressBar progress=new ProgressBar(this);h.addView(progress,new LinearLayout.LayoutParams(Ui.dp(this,32),Ui.dp(this,32)));}
        button(h,"Modalità: "+modeLabel(),Ui.OUTLINED,()->chooseMode(),true);
        button(h,address().isEmpty()?"Collega modulo già abbinato":"Collega e leggi ora",Ui.FILLED,()->scan(),!running);
        button(h,"Seleziona modulo associato",Ui.OUTLINED,()->choose(),!running);
        button(h,"Impostazioni Bluetooth",Ui.TEXT_ONLY,()->pair(),!running);c.addView(h);
        if(result!=null){
            Ui.section(c,"Parametri rilevati");
            LinearLayout values=Ui.card(this);
            metric(values,0x2F,"Livello carburante","%",1);
            if(canApply())button(values,"Usa livello nel garage",Ui.OUTLINED,()->applyLevel(),true);
            if(Prefs.supportedFuels(this).length>1)values.addView(Ui.text(this,"Doppia alimentazione: il PID standard non identifica il serbatoio GPL/metano. Nessun aggiornamento automatico.",12,Ui.MUTED),Ui.wide(this,8));
            metric(values,0x5E,"Portata carburante"," L/h",2);metric(values,0x0D,"Velocità"," km/h",0);metric(values,0x0C,"Giri motore"," rpm",0);metric(values,0x05,"Temperatura liquido"," °C",0);metric(values,0x42,"Tensione centralina"," V",2);metric(values,0x10,"Flusso aria MAF"," g/s",2);
            c.addView(values);
        }
        LinearLayout info=Ui.card(this);info.addView(Ui.heading(this,"Prima prova",17));info.addView(Ui.text(this,"Con auto ferma e quadro acceso, collega il modulo e abbinalo al telefono. Non usare durante la guida. La modalità automatica usa una notifica Android e ripete letture brevi, con intervalli più lunghi a motore fermo. Dopo 30 minuti di inattività si sospende: riapri l’app per riattivarla. Scollega il modulo quando non serve: alcuni adattatori economici rimangono alimentati anche a motore spento.",14,Ui.MUTED),Ui.wide(this,6));c.addView(info);
    }
    private void metric(LinearLayout p,int pid,String label,String unit,int decimals){
        Ui.rule(p,8);p.addView(Ui.text(this,label,13,Ui.MUTED),Ui.wide(this,8));
        Double v=result.values.get(pid);String text=v==null?(result.supported.contains(pid)?"Risposta non valida":"Non dichiarato dalla centralina"):String.format(Locale.ITALY,"%."+decimals+"f",v)+unit;
        p.addView(Ui.heading(this,text,v==null?15:22),Ui.wide(this,4));
    }
}
