package com.mdovideo.rifornimento;
import android.Manifest;
import android.app.AlertDialog;
import android.bluetooth.*;
import android.companion.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.*;
import android.provider.Settings;
import android.widget.*;
import java.util.*;
/** First vehicle-specific capability check; all stored fuel changes require explicit confirmation. */
public class ObdActivity extends ThemedActivity {
    private static final int REQUEST_BT=91,REQUEST_COMPANION=92,REQUEST_SCAN=93;
    private String pendingTrigger="";
    private String vehicleId;
    private final Handler refresh=new Handler(Looper.getMainLooper());
    private ObdAutoService.State displayed;
    private boolean initialSuggestionShown;
    private final Runnable observe=new Runnable(){public void run(){ObdAutoService.State s=ObdAutoService.state(ObdActivity.this,vehicleId);if(s!=displayed){ObdAutoService.State before=displayed;displayed=s;readState();if(before==null||s==null||before.stage!=s.stage||before.monitor!=s.monitor||!sameTopology(before.data,s.data))build();else updateLive();}else updateCountdown();updateFiat();updateRange();refresh.postDelayed(this,500);}};
    private final Map<Integer,TextView> metricViews=new LinkedHashMap<>();
    private final Map<Integer,TextView> rawViews=new LinkedHashMap<>();
    private TextView liveMessage,liveTime,liveStatus,fiatResult,fiatComparison,fiatEstimate,rangeValue,rangeInfo;
    private static boolean sameTopology(ObdSession.Result a,ObdSession.Result b){return a==null?b==null:b!=null&&a.supported.equals(b.supported);}
    private boolean running;
    private ObdSession.Result result;
    private long resultAt,resultWallAt;
    private String message="Associa prima l'adattatore ELM327 nelle impostazioni Bluetooth del telefono.";
    private android.content.SharedPreferences links(){return getSharedPreferences("obd_device_links",MODE_PRIVATE);}
    private String address(){return links().getString(vehicleId,"");}
    @Override protected void onCreate(Bundle b){super.onCreate(b);vehicleId=Garage.active(this);if(b!=null)pendingTrigger=b.getString("obd_pending_trigger","");readState();build();}
    @Override protected void onResume(){super.onResume();if(vehicleId!=null){displayed=ObdAutoService.state(this,vehicleId);readState();build();refresh.removeCallbacks(observe);refresh.post(observe);suggest();}}
    @Override protected void onStop(){refresh.removeCallbacks(observe);super.onStop();}
    private void readState(){ObdAutoService.State s=ObdAutoService.state(this,vehicleId);if(s!=null){running=s.busy;result=s.data;resultAt=s.at;resultWallAt=s.wallAt;message=s.message;}else{running=false;result=null;resultAt=0;resultWallAt=0;message=address().isEmpty()?"Seleziona il modulo già abbinato al telefono.":"Modulo associato, collegamento non attivo.";}}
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
    @Override public void onRequestPermissionsResult(int r,String[] p,int[] grants){super.onRequestPermissionsResult(r,p,grants);if(r==REQUEST_BT){if(permitted())choose();else{message="Consenti Dispositivi nelle vicinanze per collegare il modulo.";build();}}else if(r==REQUEST_SCAN){ObdAutoService.sync(this);readState();build();}}
    private void allowDiscovery(){
        if(Build.VERSION.SDK_INT>=31)requestPermissions(new String[]{Manifest.permission.BLUETOOTH_SCAN},REQUEST_SCAN);
        else requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION},REQUEST_SCAN);
    }
    private void scan(){
        if(running)return;if(!permitted()||address().isEmpty()){choose();return;}
        if(!vehicleId.equals(Garage.active(this)))return;
        ObdAutoService.readNow(this);
    }
    @Override protected void onSaveInstanceState(Bundle out){out.putString("obd_pending_trigger",pendingTrigger);super.onSaveInstanceState(out);}
    private String triggerLabel(){
        String mac=ObdPresence.trigger(this,vehicleId);if(mac.isEmpty())return "Rilevamento OBD automatico";
        try{BluetoothAdapter a=adapter();if(a!=null){String name=a.getRemoteDevice(mac).getName();if(name!=null)return name;}}catch(RuntimeException ignored){}
        return mac;
    }
    private void chooseTrigger(){
        if(!ObdPresence.supported(this)){new AlertDialog.Builder(this).setMessage("Il risveglio su collegamento richiede Android 12 o successivo e il supporto Dispositivi complementari. Rimane il rilevamento OBD automaticouti.").setPositiveButton("OK",null).show();return;}
        if(!permitted()){requestPermissions(new String[]{Manifest.permission.BLUETOOTH_CONNECT},REQUEST_BT);return;}
        BluetoothAdapter a=adapter();if(a==null||!a.isEnabled()){pair();return;}
        List<BluetoothDevice> devices=new ArrayList<>();
        for(BluetoothDevice d:a.getBondedDevices())if(!d.getAddress().equalsIgnoreCase(address())&&!ObdStatus.likelyAdapter(d.getName()))devices.add(d);
        devices.sort(Comparator.comparing(d->String.valueOf(d.getName())));
        String[] names=new String[devices.size()+1];names[0]="Nessuno · rilevamento OBD automatico";
        for(int i=0;i<devices.size();i++){BluetoothDevice d=devices.get(i);names[i+1]=(d.getName()==null?"Bluetooth":d.getName())+" · "+d.getAddress();}
        new AlertDialog.Builder(this).setTitle("Bluetooth dell'auto").setItems(names,(dialog,i)->{
            if(i==0){activateTrigger("");return;}
            BluetoothDevice d=devices.get(i);
            new AlertDialog.Builder(this).setTitle("Risveglio automatico").setMessage("Scegli solo l'autoradio o un dispositivo che il telefono collega automaticamente quando entri in macchina. Android chiederà il consenso. Il modulo OBD resta quello già selezionato.").setPositiveButton("Autorizza",(x,y)->authorizeTrigger(d.getAddress())).setNegativeButton("Annulla",null).show();
        }).setNegativeButton("Annulla",null).show();
    }
    private void authorizeTrigger(String mac){
        try{
            if(ObdPresence.associated(this,mac)){activateTrigger(mac);return;}
            pendingTrigger=mac;
            CompanionDeviceManager manager=ObdPresence.manager(this);
            AssociationRequest request=new AssociationRequest.Builder().setSingleDevice(true).addDeviceFilter(new BluetoothDeviceFilter.Builder().setAddress(mac).build()).build();
            manager.associate(request,new CompanionDeviceManager.Callback(){
                @Override public void onDeviceFound(IntentSender sender){try{startIntentSenderForResult(sender,REQUEST_COMPANION,null,0,0,0);}catch(IntentSender.SendIntentException e){triggerError();}}
                @Override public void onFailure(CharSequence error){triggerError();}
            },new Handler(Looper.getMainLooper()));
        }catch(Exception e){triggerError();}
    }
    @Override protected void onActivityResult(int request,int code,Intent data){
        super.onActivityResult(request,code,data);
        if(request==REQUEST_COMPANION){String mac=pendingTrigger;pendingTrigger="";if(code==RESULT_OK&&!mac.isEmpty())activateTrigger(mac);else triggerError();}
    }
    private void triggerError(){pendingTrigger="";message="Autorizzazione Bluetooth auto non completata. Resta la modalità precedente.";build();}
    private void activateTrigger(String mac){
        try{ObdPresence.configure(this,vehicleId,mac);ObdAutoService.reconfigure(this);message=mac.isEmpty()?"Rilevamento OBD automatico attivo.":"Risveglio autorizzato: in attesa del Bluetooth auto.";build();}
        catch(Exception e){triggerError();}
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
    private void button(LinearLayout p,String text,int style,Runnable action,boolean enabled){Button b=Ui.button(this,text,style);b.setEnabled(enabled);b.setOnClickListener(v->action.run());p.addView(b,Ui.wide(this,8));}
    private void build(){
        if(vehicleId==null)return;
        int scroll=0;if(layoutPage!=null&&layoutPage.content.getParent() instanceof ScrollView)scroll=((ScrollView)layoutPage.content.getParent()).getScrollY();
        metricViews.clear();rawViews.clear();liveMessage=null;liveTime=null;liveStatus=null;fiatResult=null;fiatComparison=null;fiatEstimate=null;rangeValue=null;rangeInfo=null;
        Ui.Page p=Ui.page(this,"Diagnostica OBD",true);layoutPage=p;LinearLayout c=p.content;
        final int restore=scroll;if(c.getParent() instanceof ScrollView){ScrollView sv=(ScrollView)c.getParent();sv.post(()->sv.scrollTo(0,restore));}
        LinearLayout h=Ui.hero(this);h.addView(Ui.heading(this,Garage.title(this,vehicleId),20));h.addView(Ui.text(this,"ELM327 · Bluetooth Classic · sola lettura",13,Ui.MUTED),Ui.wide(this,6));
        h.addView(Ui.text(this,address().isEmpty()?"Modulo da associare":"Modulo associato · "+address(),13,Ui.MUTED),Ui.wide(this,4));
        ObdAutoService.State status=ObdAutoService.state(this,vehicleId);
        ObdStatus.Stage stage=status==null?ObdStatus.Stage.IDLE:status.stage;
        LinearLayout indicator=Ui.row(this);
        int tint=stage==ObdStatus.Stage.ERROR?Ui.DANGER:stage==ObdStatus.Stage.ECU||stage==ObdStatus.Stage.READ_OK?Ui.ACCENT:Ui.MUTED;
        android.view.View dot=new android.view.View(this);dot.setBackground(Ui.shape(this,tint,6));
        indicator.addView(dot,new LinearLayout.LayoutParams(Ui.dp(this,10),Ui.dp(this,10)));
        TextView stateLabel=Ui.heading(this,ObdAutoService.summary(this,vehicleId),18);stateLabel.setPadding(Ui.dp(this,10),0,0,0);indicator.addView(stateLabel,new LinearLayout.LayoutParams(0,-2,1));
        h.addView(indicator,Ui.wide(this,12));liveStatus=stateLabel;
        liveMessage=Ui.text(this,message,14,Ui.TEXT);h.addView(liveMessage,Ui.wide(this,8));
        liveTime=Ui.text(this,"",12,Ui.MUTED);h.addView(liveTime,Ui.wide(this,4));
        if(running){ProgressBar progress=new ProgressBar(this);h.addView(progress,new LinearLayout.LayoutParams(Ui.dp(this,32),Ui.dp(this,32)));}
        button(h,"Modalità: "+modeLabel(),Ui.OUTLINED,()->chooseMode(),true);
        if(ObdAutoService.AUTO.equals(ObdAutoService.mode(this,vehicleId))){
            button(h,"Risveglio: "+triggerLabel(),Ui.OUTLINED,()->chooseTrigger(),true);
            h.addView(Ui.text(this,ObdPresence.configured(this,vehicleId)?"Android risveglia Rifornimento quando collega il Bluetooth auto autorizzato.":"Ricerca Bluetooth Classic a intervalli brevi; collegamento immediato quando viene rilevato il modulo. Per adattatori non visibili usa un tentativo di compatibilità.",12,Ui.MUTED),Ui.wide(this,4));
            if(!ObdPresence.configured(this,vehicleId)&&!ObdAutoService.scanPermitted(this))button(h,"Consenti rilevamento Bluetooth",Ui.FILLED,()->allowDiscovery(),true);
        }
        if(address().isEmpty()||ObdAutoService.MANUAL.equals(ObdAutoService.mode(this,vehicleId)))button(h,address().isEmpty()?"Collega modulo già abbinato":"Leggi ora",Ui.FILLED,()->scan(),!running);
        else if(status==null||!status.monitor||stage==ObdStatus.Stage.ERROR||stage==ObdStatus.Stage.IDLE)button(h,"Collega ora",Ui.OUTLINED,()->scan(),!running);
        button(h,"Seleziona modulo associato",Ui.OUTLINED,()->choose(),!running);
        button(h,"Impostazioni Bluetooth",Ui.TEXT_ONLY,()->pair(),!running);c.addView(h);
        button(c,"Salute veicolo",Ui.FILLED,()->startActivity(new Intent(this,HealthActivity.class).putExtra("vehicle",vehicleId)),true);
        Ui.section(c,"Autonomia stimata");
        LinearLayout rangeCard=Ui.card(this);
        rangeValue=Ui.heading(this,"— km",28);rangeCard.addView(rangeValue,Ui.wide(this,6));
        rangeInfo=Ui.text(this,"",13,Ui.MUTED);rangeCard.addView(rangeInfo,Ui.wide(this,4));
        rangeCard.addView(Ui.text(this,"Stima indicativa, non garantisce la distanza percorribile. Mantieni una riserva e fai rifornimento prima che il livello diventi critico.",12,Ui.MUTED),Ui.wide(this,6));
        c.addView(rangeCard,Ui.wide(this,8));updateRange();
        if(result!=null){
            Ui.section(c,"Dati centralina · "+result.supported.size()+" PID dichiarati");
            TextView history=Ui.text(this,"Una sola sessione salvata per automobile. La successiva lettura valida sostituisce la precedente; nessuno storico accumulato.",12,Ui.MUTED);c.addView(history,Ui.wide(this,4));
            String group="";LinearLayout values=null;
            for(ObdMetrics.Metric m:ObdMetrics.ALL){
                if(!result.supported.contains(m.pid)&&m.pid!=0x2F&&m.pid!=0xA6)continue;
                if(!group.equals(m.group)){group=m.group;Ui.section(c,group);values=Ui.card(this);c.addView(values,Ui.wide(this,4));}
                metric(values,m.pid,m.label,m.unit,m.decimals);
                if(m.pid>=0x45&&m.pid<=0x4C||m.pid==0x5A)values.addView(Ui.text(this,"Valore del sensore, non percentuale fisica del pedale.",12,Ui.MUTED),Ui.wide(this,3));
                if(m.pid==0x2F)values.addView(Ui.text(this,Prefs.supportedFuels(this).length==1?"Sincronizzazione automatica con Garage, Home e autonomia.":"Doppia alimentazione: serbatoio non identificabile dal PID standard; nessuna sovrascrittura.",12,Ui.MUTED),Ui.wide(this,4));
            }
            List<Integer> unknown=new ArrayList<>();for(int pid:result.supported)if(ObdMetrics.get(pid)==null)unknown.add(pid);
            if(!unknown.isEmpty()){
                Ui.section(c,"Altri parametri OBD");
                LinearLayout other=Ui.card(this);other.addView(Ui.text(this,"Dati grezzi dei PID dichiarati, letti a rotazione. Nessuna interpretazione inventata.",13,Ui.MUTED));
                for(int pid:unknown){Ui.rule(other,8);other.addView(Ui.text(this,pid==0x41?"Controlli diagnostici del ciclo di guida · PID 01 41":String.format(Locale.ROOT,"PID 01 %02X",pid),12,Ui.MUTED),Ui.wide(this,8));TextView v=Ui.heading(this,"In attesa",15);rawViews.put(pid,v);other.addView(v,Ui.wide(this,4));}
                c.addView(other,Ui.wide(this,8));
            }
        }
        if(ObdAutoService.fiatEligible(this)){
            Ui.section(c,"Contachilometri Fiat · verifica sperimentale");
            LinearLayout test=Ui.card(this);
            test.addView(Ui.text(this,"Lettura in sola lettura, ad auto ferma. DID 2001: candidato sperimentale Fiat, non validato sulla Panda. Non è il chilometraggio del quadro strumenti. La stima calibrata appare anche in Garage → Utilizzo → Chilometraggio, senza sovrascrivere il registro.",13,Ui.MUTED),Ui.wide(this,4));
            fiatEstimate=Ui.heading(this,"Stima non disponibile",24);test.addView(fiatEstimate,Ui.wide(this,8));
            Switch calibration=new Switch(this);calibration.setText("Applica correzione al valore OBD");calibration.setChecked(ObdAutoService.fiatCalibrationEnabled(this,vehicleId));
            calibration.setOnCheckedChangeListener((b,on)->{ObdAutoService.setFiatCalibrationEnabled(this,vehicleId,on);updateFiat();});test.addView(calibration,Ui.wide(this,6));
            fiatResult=Ui.heading(this,"In attesa della verifica",17);test.addView(fiatResult,Ui.wide(this,8));
            button(test,"Verifica contachilometri Fiat",Ui.OUTLINED,()->{ObdAutoService.requestFiatTest(this);Toast.makeText(this,"Verifica richiesta: mantieni l’auto ferma con quadro acceso.",Toast.LENGTH_LONG).show();},!address().isEmpty());
            button(test,"Confronta con il cruscotto",Ui.OUTLINED,()->compareFiat(),true);
            fiatComparison=Ui.text(this,"Nessun confronto salvato",14,Ui.MUTED);test.addView(fiatComparison,Ui.wide(this,8));
            c.addView(test,Ui.wide(this,8));updateFiat();
        }
        updateLive();
        LinearLayout info=Ui.card(this);info.addView(Ui.heading(this,"Prima prova",17));info.addView(Ui.text(this,"Con auto ferma e quadro acceso, collega il modulo e abbinalo al telefono. Non usare durante la guida. La modalità automatica mantiene il collegamento durante la lettura e aggiorna i dati continuamente. Il livello e il contachilometri totale, se supportato, vengono sincronizzati senza conferma. Con risveglio Bluetooth auto autorizzato attende il prossimo collegamento del dispositivo. Senza risveglio, cerca il modulo Bluetooth Classic e usa tentativi di compatibilità se non è visibile. Dopo il rilevamento riprova ogni 30 secondi, per circa due minuti; una notifica propone il collegamento manuale solo in caso di fallimento. Il risveglio dipende dal sistema Android. Scollega il modulo quando non serve: alcuni adattatori economici rimangono alimentati anche a motore spento.",14,Ui.MUTED),Ui.wide(this,6));c.addView(info);
    }
    private void metric(LinearLayout p,int pid,String label,String unit,int decimals){
        Ui.rule(p,8);p.addView(Ui.text(this,label,13,Ui.MUTED),Ui.wide(this,8));
        TextView v=Ui.heading(this,"—",22);metricViews.put(pid,v);p.addView(v,Ui.wide(this,4));
    }
    private void updateFiat(){
        if(fiatResult==null)return;
        String saved=ObdAutoService.fiatReport(this,vehicleId);
        String label="In attesa della prima verifica ad auto ferma";
        if(!saved.isEmpty()){
            String[] parts=saved.split("\\|",3);
            if(parts.length==3){
                if("STANDARD".equals(parts[0])||"FIAT".equals(parts[0])){
                    try{label=String.format(Locale.ITALY,"%,.1f km",Double.parseDouble(parts[1]))+("FIAT".equals(parts[0])?" · contatore sperimentale":" · PID standard A6")+"\n"+parts[2];}
                    catch(NumberFormatException ignored){}
                }else label="Non disponibile con questa prova\n"+parts[2];
            }
        }
        long at=ObdAutoService.fiatReportTime(this,vehicleId);
        if(at>0)label+="\nLetto: "+new java.text.SimpleDateFormat("dd/MM HH:mm:ss",Locale.ITALY).format(new Date(at));
        if(!label.contentEquals(fiatResult.getText()))fiatResult.setText(label);
        if(fiatEstimate!=null){
            Double estimate=ObdAutoService.fiatCalibratedKm(this,vehicleId);
            Double offset=FiatOdometer.calibrationOffset(ObdAutoService.fiatComparison(this,vehicleId));
            String calibrated;
            if(!ObdAutoService.fiatCalibrationEnabled(this,vehicleId))calibrated="Correzione disattivata";
            else if(estimate==null||offset==null)calibrated="Stima non disponibile · verifica e confronta con il cruscotto";
            else calibrated=String.format(Locale.ITALY,"%,.1f km · stima calibrata\nCorrezione %,+.1f km · ultimo dato OBD",estimate,offset);
            if(!calibrated.contentEquals(fiatEstimate.getText()))fiatEstimate.setText(calibrated);
        }
        if(fiatComparison!=null){
            String comparison=ObdAutoService.fiatComparison(this,vehicleId),previous=ObdAutoService.fiatPreviousComparison(this,vehicleId);
            String display="Nessun confronto salvato. Esegui una lettura ad auto ferma, poi inserisci il valore esatto del cruscotto.";
            try{
                String[] p=comparison.split(";",3);
                if(p.length==3){
                    int dash=Integer.parseInt(p[0]);Double km=FiatOdometer.reportKm(p[2]);
                    if(km!=null){
                        display=String.format(Locale.ITALY,"Ultimo confronto salvato (%s)\nCruscotto: %,d km\nOBD: %,.1f km\nDifferenza (quadro − OBD): %,+.1f km",new java.text.SimpleDateFormat("dd/MM HH:mm",Locale.ITALY).format(new Date(Long.parseLong(p[1]))),dash,km,FiatOdometer.gap(dash,km));
                        String[] before=previous.split(";",3);
                        if(before.length==3&&FiatOdometer.sameSource(before[2],p[2])){
                            double db=FiatOdometer.reportKm(before[2]);int dd=dash-Integer.parseInt(before[0]);double delta=km-db;
                            if(dd>0&&delta>=0)display+=String.format(Locale.ITALY,"\nDall'ultima prova: quadro +%,d km · OBD +%,.1f km\nLa concordanza delle variazioni non certifica il totale.",dd,delta);
                        }
                        display+="\nLa correzione è solo software: il dato grezzo e le letture del registro restano invariati.";
                    }
                }
            }catch(RuntimeException ignored){}
            if(!display.contentEquals(fiatComparison.getText()))fiatComparison.setText(display);
        }
    }
    private void compareFiat(){
        String report=ObdAutoService.fiatReport(this,vehicleId);long at=ObdAutoService.fiatReportTime(this,vehicleId);
        long age=System.currentTimeMillis()-at;
        if(FiatOdometer.reportKm(report)==null||at<=0||age<0||age>300000L){
            new AlertDialog.Builder(this).setTitle("Serve una lettura recente").setMessage("Ad auto ferma e quadro acceso, premi Verifica contachilometri Fiat. Poi inserisci entro cinque minuti il numero sul cruscotto.").setPositiveButton("OK",null).show();return;
        }
        EditText field=new EditText(this);field.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);field.setHint("Chilometri interi, senza punti");
        String stored=ObdAutoService.fiatComparison(this,vehicleId);String[] p=stored.split(";",3);
        if(p.length==3){field.setText(p[0]);field.selectAll();}
        new AlertDialog.Builder(this).setTitle("Chilometri indicati dal cruscotto").setMessage("Confronto sperimentale, non modifica il Garage. Inserisci il valore letto ora ad auto ferma.").setView(field)
            .setPositiveButton("Salva confronto",(d,w)->{
                try{
                    int dash=Integer.parseInt(field.getText().toString().trim());
                    if(!ObdAutoService.saveFiatComparison(this,vehicleId,dash,report,at))throw new IllegalArgumentException();
                    updateFiat();
                }catch(RuntimeException e){Toast.makeText(this,"Valore non valido o lettura scaduta: ripeti la prova.",Toast.LENGTH_LONG).show();}
            }).setNegativeButton("Annulla",null).show();
    }
    private void updateRange(){
        if(rangeValue==null||rangeInfo==null||!vehicleId.equals(Garage.active(this)))return;
        int[] fuels=Prefs.supportedFuels(this);
        String value,detail;
        if(fuels.length!=1||fuels[0]>1){
            value="Autonomia OBD non attribuibile";
            detail="Doppia alimentazione: il PID standard non identifica il serbatoio. Restano le stime separate del Garage.";
        }else{
            int fuel=fuels[0],level=Prefs.fillLevelFor(this,fuel),range=Prefs.rangeFor(this,fuel);
            double tank=Prefs.tankCapacityFor(this,fuel),cons=Prefs.rangeConsumptionFor(this,fuel);
            value=range<0?"— km":String.format(Locale.ITALY,"%,d km",range);
            detail=Prefs.rangeSource(this,fuel);
            if(level>=0&&tank>0)detail+=String.format(Locale.ITALY,"\nSerbatoio: %.1f L · livello %d%% · residui stimati %.1f L",tank,level,tank*level/100.0);
            else detail+="\nCompleta capacità del serbatoio e livello.";
            if(Prefs.manualRangeFor(this,fuel)<0&&cons>0)detail+=String.format(Locale.ITALY,"\nConsumo usato: %.1f L/100 km",cons);
            if(Prefs.obdAverageFor(this,fuel)<=0){
                detail+="\n"+(result!=null&&!result.supported.contains(0x5E)?"Portata PID 5E non dichiarata: uso il consumo configurato.":"Media OBD disponibile dopo almeno 5 km e 3 minuti di campioni validi.");
            }else detail+="\nMedia OBD recente (fino a 24 ore); non modifica il consumo del Garage.";
        }
        if(!value.contentEquals(rangeValue.getText()))rangeValue.setText(value);
        if(!detail.contentEquals(rangeInfo.getText()))rangeInfo.setText(detail);
    }
    private void updateCountdown(){
        if(liveMessage==null)return;
        String next=ObdAutoService.connectionMessage(this,vehicleId,message);
        if(!next.contentEquals(liveMessage.getText()))liveMessage.setText(next);
    }
    private void updateLive(){
        if(liveStatus!=null)liveStatus.setText(ObdAutoService.summary(this,vehicleId));
        updateCountdown();
        ObdAutoService.State state=ObdAutoService.state(this,vehicleId);
        boolean live=state!=null&&state.monitor&&state.stage==ObdStatus.Stage.READ_OK;
        if(liveTime!=null){
            java.util.Date date=new java.util.Date(resultWallAt);
            String stamp=resultWallAt>0?android.text.format.DateFormat.getDateFormat(this).format(date)+" · "+android.text.format.DateFormat.getTimeFormat(this).format(date):"";
            liveTime.setText(resultWallAt>0?(live?"LIVE · ":"Ultima sessione · ")+stamp:"In attesa della prima lettura");
        }
        if(result==null)return;
        for(Map.Entry<Integer,TextView> e:metricViews.entrySet()){
            int pid=e.getKey();ObdMetrics.Metric m=ObdMetrics.get(pid);Double v=result.values.get(pid);
            String text=v==null?(result.supported.contains(pid)?"Risposta non disponibile":"Non supportato dalla centralina"):String.format(Locale.ITALY,"%,."+m.decimals+"f",v).trim()+(m.unit.isEmpty()?"":" "+m.unit);
            if(pid==0x2F&&v==null&&Prefs.supportedFuels(this).length==1&&vehicleId.equals(Garage.active(this))){int saved=Prefs.fillLevelFor(this,Prefs.supportedFuels(this)[0]);if(saved>=0)text=saved+"% · ultimo livello salvato, non verificato";}
            Long at=result.sampled.get(pid);if(v!=null&&(!live||at==null||SystemClock.elapsedRealtime()-at>60000))text+=" · ultimo dato";
            e.getValue().setText(text);
        }
        for(Map.Entry<Integer,TextView> e:rawViews.entrySet()){
            String raw=result.raw.get(e.getKey());Long at=result.sampled.get(e.getKey());
            String decoded=e.getKey()==0x41?ObdData.readiness(raw):null;
            e.getValue().setText(raw==null?"In attesa / risposta non decodificabile":(decoded==null?"":decoded+"\n")+"HEX "+raw+(!live||at==null||SystemClock.elapsedRealtime()-at>60000?" · ultimo dato":""));
        }
    }
}

