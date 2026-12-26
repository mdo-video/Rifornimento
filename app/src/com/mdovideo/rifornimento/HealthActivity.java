package com.mdovideo.rifornimento;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.*;
import android.widget.*;
import org.json.JSONObject;
import java.text.SimpleDateFormat;
import java.util.*;

public class HealthActivity extends ThemedActivity {
    private String vehicle;private boolean asking, importing;
    private static final int REQUEST_FIREBASE=702;
    private HealthLocalAi.State localState=HealthLocalAi.State.CHECKING;
    @Override public void onCreate(Bundle b){
        super.onCreate(b);vehicle=b==null?getIntent().getStringExtra("vehicle"):b.getString("vehicle");
        if(!Garage.ids(this).contains(vehicle))vehicle=Garage.active(this);
    }
    @Override protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);b.putString("vehicle",vehicle);}
    @Override public void onResume(){super.onResume();build();refreshLocal();}
    private void refreshLocal(){
        if(asking)return;
        localState=HealthLocalAi.State.CHECKING;build();
        HealthLocalAi.status(this,state->runOnUiThread(()->{if(!isFinishing()&&!isDestroyed()){localState=state;build();}}));
    }
    private void openLocalSetup(){
        if(localState==HealthLocalAi.State.UNTRUSTED)return;
        String pkg=localState==HealthLocalAi.State.MISSING?"it.mdovideo.store":HealthLocalAi.PACKAGE;
        Intent launch=getPackageManager().getLaunchIntentForPackage(pkg);
        if(launch!=null){try{startActivity(launch);return;}catch(ActivityNotFoundException ignored){}}
        Toast.makeText(this,"Apri MDO App Store e installa MDO AI, poi autorizza Rifornimento.",Toast.LENGTH_LONG).show();
    }
    private String date(long at){return new SimpleDateFormat("d MMM yyyy · HH:mm",Locale.ITALY).format(new Date(at));}
    private void build(){
        List<String> ids=Garage.ids(this);if(!ids.contains(vehicle))vehicle=Garage.active(this);
        Ui.Page page=Ui.page(this,"Salute veicolo",false);LinearLayout body=page.content;
        Button selector=Ui.button(this,Garage.title(this,vehicle),Ui.TONAL);
        selector.setOnClickListener(v->{String[] names=new String[ids.size()];for(int i=0;i<names.length;i++)names[i]=Garage.title(this,ids.get(i));new AlertDialog.Builder(this).setTitle("Veicolo").setSingleChoiceItems(names,ids.indexOf(vehicle),(d,w)->{d.dismiss();vehicle=ids.get(w);build();}).setNegativeButton("Annulla",null).show();});
        body.addView(selector);
        List<JSONObject> events=HealthStore.events(this,vehicle);
        int unread=0;for(JSONObject e:events)if(!e.optBoolean("read"))unread++;
        LinearLayout summary=Ui.hero(this);
        summary.addView(Ui.heading(this,"Osservazioni OBD",18));
        summary.addView(Ui.value(this,unread==0?"Nessun nuovo avviso":unread+" da leggere",false),Ui.wide(this,6));
        summary.addView(Ui.text(this,HealthStore.enabled(this,vehicle)?"Monitoraggio attivo durante le letture OBD automatiche.":"Monitoraggio disattivato.",13,Ui.MUTED),Ui.wide(this,7));
        summary.addView(Ui.text(this,"Un'assenza di avvisi non certifica lo stato dell'auto. Rispetta sempre le spie e il manuale del veicolo.",13,Ui.MUTED),Ui.wide(this,5));
        Switch enabled=new Switch(this);enabled.setText("Monitoraggio locale");enabled.setTextColor(Ui.TEXT);enabled.setChecked(HealthStore.enabled(this,vehicle));
        enabled.setOnCheckedChangeListener((b,x)->{HealthStore.prefs(this,vehicle).edit().putBoolean("enabled",x).apply();build();});summary.addView(enabled,Ui.wide(this,8));
        Switch notifications=new Switch(this);notifications.setText("Notifiche anomalie");notifications.setTextColor(Ui.TEXT);notifications.setChecked(HealthStore.notifications(this,vehicle));
        notifications.setOnCheckedChangeListener((b,x)->{HealthStore.prefs(this,vehicle).edit().putBoolean("notifications",x).apply();if(x)allowNotifications();});summary.addView(notifications,Ui.wide(this,4));
        if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED){
            Button allow=Ui.button(this,"Consenti notifiche Android",Ui.OUTLINED);allow.setOnClickListener(v->allowNotifications());summary.addView(allow,Ui.wide(this,6));
        }
        body.addView(summary,Ui.wide(this,10));
        LinearLayout ai=Ui.card(this);ai.addView(Ui.heading(this,"Analisi MDO AI",17));
        ai.addView(Ui.text(this,HealthLocalAi.description(localState),13,Ui.MUTED),Ui.wide(this,6));
        Button analyze=Ui.button(this,asking?"Analisi in corso…":"Analizza osservazioni",Ui.FILLED);
        analyze.setEnabled(!asking&&localState==HealthLocalAi.State.READY&&!events.isEmpty());
        analyze.setOnClickListener(v->askLocal());ai.addView(analyze,Ui.wide(this,10));
        if(localState!=HealthLocalAi.State.READY&&localState!=HealthLocalAi.State.CHECKING&&localState!=HealthLocalAi.State.UNTRUSTED){
            Button setup=Ui.button(this,localState==HealthLocalAi.State.MISSING?"Apri MDO Store":"Apri MDO AI",Ui.OUTLINED);
            setup.setOnClickListener(v->openLocalSetup());ai.addView(setup,Ui.wide(this,6));
        }
        if(localState!=HealthLocalAi.State.READY&&!asking){Button retry=Ui.button(this,"Verifica collegamento",Ui.TEXT_ONLY);retry.setOnClickListener(v->refreshLocal());ai.addView(retry,Ui.wide(this,4));}
        LinearLayout gemini=Ui.card(this);gemini.addView(Ui.heading(this,"Gemini online",17));
        boolean configured=HealthGemini.available(this);
        gemini.addView(Ui.text(this,configured?"Configurazione presente · richiede Internet e quota Firebase":"Da configurare · piano gratuito Firebase Spark",13,Ui.MUTED),Ui.wide(this,6));
        Button cloud=Ui.button(this,"Analizza con Gemini",Ui.FILLED);
        cloud.setEnabled(configured&&!asking&&!importing&&!events.isEmpty());cloud.setOnClickListener(v->confirmAnalysis());gemini.addView(cloud,Ui.wide(this,8));
        Button setupCloud=Ui.button(this,importing?"Importazione…":configured?"Modifica configurazione":"Configura Gemini",Ui.OUTLINED);
        setupCloud.setEnabled(!asking&&!importing);setupCloud.setOnClickListener(v->setupGemini());gemini.addView(setupCloud,Ui.wide(this,6));
        if(configured){Button remove=Ui.button(this,"Rimuovi configurazione importata",Ui.TEXT_ONLY);remove.setEnabled(!asking&&!importing);remove.setOnClickListener(v->new AlertDialog.Builder(this).setTitle("Rimuovere la configurazione Gemini importata?").setNegativeButton("Annulla",null).setPositiveButton("Rimuovi",(d,w)->{HealthGemini.clearConfig(this);build();}).show());gemini.addView(remove,Ui.wide(this,4));}
        gemini.addView(Ui.text(this,"I dati tecnici vengono inviati a Google solo dopo conferma. MDO AI e il monitoraggio locale restano indipendenti.",12,Ui.MUTED),Ui.wide(this,6));
        Button export=Ui.button(this,"Condividi report tecnico",Ui.OUTLINED);export.setEnabled(!events.isEmpty());export.setOnClickListener(v->new AlertDialog.Builder(this).setTitle("Condividere report?").setMessage("Il report contiene solo osservazioni tecniche senza targa, VIN, GPS o identificativi. Scegli tu il destinatario.").setNegativeButton("Annulla",null).setPositiveButton("Condividi",(d,w)->{Intent i=new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,HealthStore.report(this,vehicle));startActivity(Intent.createChooser(i,"Condividi report"));}).show());ai.addView(export,Ui.wide(this,6));
        String answer=HealthStore.prefs(this,vehicle).getString("ai_answer","");
        if(!answer.isEmpty()){
            ai.addView(Ui.text(this,"Ultima analisi · "+HealthStore.prefs(this,vehicle).getString("ai_engine","Gemini online")+" · "+date(HealthStore.prefs(this,vehicle).getLong("ai_at",0)),12,Ui.MUTED),Ui.wide(this,10));
            ai.addView(Ui.text(this,answer,14,Ui.TEXT),Ui.wide(this,6));
            ai.addView(Ui.text(this,"Supporto informativo generato da IA, non una diagnosi professionale.",12,Ui.MUTED),Ui.wide(this,8));
            Button clear=Ui.button(this,"Elimina analisi",Ui.TEXT_ONLY);clear.setOnClickListener(v->{HealthStore.prefs(this,vehicle).edit().remove("ai_answer").remove("ai_at").remove("ai_engine").apply();build();});ai.addView(clear);
        }
        body.addView(ai,Ui.wide(this,10));body.addView(gemini,Ui.wide(this,10));Ui.section(body,"Bacheca");
        if(events.isEmpty())body.addView(Ui.text(this,"Nessuna osservazione registrata. Le letture mancanti o non supportate non vengono interpretate come valori normali.",14,Ui.MUTED));
        for(JSONObject e:events){
            LinearLayout card=Ui.card(this);
            card.addView(Ui.text(this,e.optBoolean("read")?"Letto":"Da leggere · attenzione",12,e.optBoolean("read")?Ui.MUTED:Ui.WARNING));
            card.addView(Ui.heading(this,e.optString("title"),16),Ui.wide(this,4));
            card.addView(Ui.text(this,e.optString("evidence"),14,Ui.TEXT),Ui.wide(this,7));
            card.addView(Ui.text(this,date(e.optLong("first"))+" · ultimo riscontro "+date(e.optLong("last")),12,Ui.MUTED),Ui.wide(this,6));
            if(!e.optBoolean("read")){Button mark=Ui.button(this,"Segna come letto",Ui.TEXT_ONLY);mark.setOnClickListener(v->{HealthStore.read(this,vehicle,e.optLong("first"),e.optString("code"));build();});card.addView(mark,Ui.wide(this,4));}
            body.addView(card,Ui.wide(this,8));
        }
        if(!events.isEmpty()){Button clear=Ui.button(this,"Svuota bacheca",Ui.TEXT_ONLY);clear.setOnClickListener(v->new AlertDialog.Builder(this).setTitle("Eliminare le osservazioni salvate?").setNegativeButton("Annulla",null).setPositiveButton("Elimina",(d,w)->{HealthStore.clear(this,vehicle);build();}).show());body.addView(clear,Ui.wide(this,12));}
        body.addView(Ui.text(this,"Controlli disponibili: refrigerante, tensione ECU, correzione breve B1, oscillazione del minimo a freddo con pedale rilevato. Le soglie sono indicative; non esegue scritture OBD né legge DTC.",12,Ui.MUTED),Ui.wide(this,12));
        page.setNavigation(4);
    }
    private void setupGemini(){
        new AlertDialog.Builder(this).setTitle("Configura Gemini")
            .setMessage("1. Apri Firebase e crea un progetto Spark senza fatturazione.\n2. Registra l'app Android com.mdovideo.rifornimento.\n3. Abilita AI Logic con Gemini Developer API e App Check Play Integrity per app distribuite fuori Play Store.\n4. Scarica google-services.json e importalo qui. Non inserire chiavi Gemini o service account.")
            .setNegativeButton("Annulla",null)
            .setNeutralButton("Apri Firebase",(d,w)->{try{startActivity(new Intent(Intent.ACTION_VIEW,android.net.Uri.parse("https://console.firebase.google.com/")));}catch(ActivityNotFoundException e){Toast.makeText(this,"Apri console.firebase.google.com",Toast.LENGTH_LONG).show();}})
            .setPositiveButton("Importa file",(d,w)->{try{startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE),REQUEST_FIREBASE);}catch(ActivityNotFoundException e){Toast.makeText(this,"Nessun gestore file disponibile",Toast.LENGTH_LONG).show();}}).show();
    }
    @Override protected void onActivityResult(int requestCode,int resultCode,Intent data){
        super.onActivityResult(requestCode,resultCode,data);
        if(requestCode!=REQUEST_FIREBASE||resultCode!=RESULT_OK||data==null||data.getData()==null||asking||importing)return;
        importing=true;build();final android.net.Uri uri=data.getData();
        new Thread(()->{
            String error=HealthGemini.importConfig(getApplicationContext(),uri);
            runOnUiThread(()->{importing=false;if(!isFinishing()&&!isDestroyed()){Toast.makeText(this,error==null?"Configurazione importata. Puoi provare Gemini.":error,Toast.LENGTH_LONG).show();build();}});
        },"firebase-config-import").start();
    }
    private void allowNotifications(){if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},701);}
    private void askLocal(){
        if(asking||localState!=HealthLocalAi.State.READY||HealthStore.events(this,vehicle).isEmpty())return;
        final String id=vehicle,report=HealthStore.report(this,id);
        asking=true;build();
        HealthLocalAi.ask(this,report,(answer,error)->runOnUiThread(()->finishAnalysis(id,"MDO AI · Gemma offline",answer,error)));
    }
    private void finishAnalysis(String id,String engine,String answer,String error){
        asking=false;
        if(error==null&&answer!=null&&!answer.trim().isEmpty()&&Garage.ids(this).contains(id))
            HealthStore.prefs(this,id).edit().putString("ai_answer",answer.substring(0,Math.min(answer.length(),12000))).putString("ai_engine",engine).putLong("ai_at",System.currentTimeMillis()).apply();
        if(!isFinishing()&&!isDestroyed()){if(error!=null)Toast.makeText(this,error,Toast.LENGTH_LONG).show();build();if(error!=null&&engine.startsWith("MDO AI"))refreshLocal();}
    }
    private void confirmAnalysis(){
        if(asking||!HealthGemini.available(this))return;
        final String report=HealthStore.report(this,vehicle);final String id=vehicle;
        new AlertDialog.Builder(this).setTitle("Inviare dati a Gemini?").setMessage("Saranno inviati a Google solo i dati tecnici mostrati qui. Nessuna posizione, targa, VIN o account. Il risultato non è una diagnosi e non modifica il monitoraggio locale.\n\n"+report)
            .setNegativeButton("Annulla",null).setPositiveButton("Invia analisi",(d,w)->ask(id,report)).show();
    }
    private void ask(String id,String report){
        if(asking)return;
        // Limit attempts globally, not separately per vehicle; never retry automatically.
        SharedPreferences p=getSharedPreferences("health_ai_quota",MODE_PRIVATE);String day=new SimpleDateFormat("yyyy-MM-dd",Locale.ROOT).format(new Date());
        int count=day.equals(p.getString("day",""))?p.getInt("count",0):0;
        if(count>=3){Toast.makeText(this,"Limite locale di 3 analisi giornaliere raggiunto",Toast.LENGTH_LONG).show();return;}
        p.edit().putString("day",day).putInt("count",count+1).apply();asking=true;build();
        HealthGemini.ask(this,report,(answer,error)->runOnUiThread(()->finishAnalysis(id,"Gemini online",answer,error)));
    }
}
