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
    private String vehicle;private boolean asking;
    @Override public void onCreate(Bundle b){
        super.onCreate(b);vehicle=b==null?getIntent().getStringExtra("vehicle"):b.getString("vehicle");
        if(!Garage.ids(this).contains(vehicle))vehicle=Garage.active(this);
    }
    @Override protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);b.putString("vehicle",vehicle);}
    @Override public void onResume(){super.onResume();build();}
    private String date(long at){return new SimpleDateFormat("d MMM yyyy · HH:mm",Locale.ITALY).format(new Date(at));}
    private void build(){
        List<String> ids=Garage.ids(this);if(!ids.contains(vehicle))vehicle=Garage.active(this);
        Ui.Page page=Ui.page(this,"Salute veicolo",true);LinearLayout body=page.content;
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
        LinearLayout ai=Ui.card(this);ai.addView(Ui.heading(this,"Analisi Gemini",17));
        boolean available=HealthGemini.available(this);
        ai.addView(Ui.text(this,available?"Analisi su richiesta: i dati tecnici vengono inviati solo dopo la tua conferma.":"Gemini non configurato. La bacheca e le notifiche locali sono già disponibili.",13,Ui.MUTED),Ui.wide(this,6));
        Button analyze=Ui.button(this,asking?"Analisi in corso…":available?"Analizza osservazioni":"Gemini da configurare",Ui.FILLED);
        analyze.setEnabled(!asking&&available&&!events.isEmpty());analyze.setOnClickListener(v->confirmAnalysis());ai.addView(analyze,Ui.wide(this,10));
        if(!available){Button info=Ui.button(this,"Configurazione Gemini",Ui.OUTLINED);info.setOnClickListener(v->new AlertDialog.Builder(this).setTitle("Gemini · Firebase").setMessage("Serve un progetto Firebase Spark associato a com.mdovideo.rifornimento, Gemini Developer API gratuito e App Check configurato per distribuzione fuori Play Store. L'integrazione verrà attivata con la configurazione nella build. Non inserire una chiave Gemini nell'app.").setPositiveButton("OK",null).show());ai.addView(info,Ui.wide(this,6));}
        Button export=Ui.button(this,"Condividi report tecnico",Ui.OUTLINED);export.setEnabled(!events.isEmpty());export.setOnClickListener(v->new AlertDialog.Builder(this).setTitle("Condividere report?").setMessage("Il report contiene solo osservazioni tecniche senza targa, VIN, GPS o identificativi. Scegli tu il destinatario.").setNegativeButton("Annulla",null).setPositiveButton("Condividi",(d,w)->{Intent i=new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,HealthStore.report(this,vehicle));startActivity(Intent.createChooser(i,"Condividi report"));}).show());ai.addView(export,Ui.wide(this,6));
        String answer=HealthStore.prefs(this,vehicle).getString("ai_answer","");
        if(!answer.isEmpty()){
            ai.addView(Ui.text(this,"Ultima analisi · "+date(HealthStore.prefs(this,vehicle).getLong("ai_at",0)),12,Ui.MUTED),Ui.wide(this,10));
            ai.addView(Ui.text(this,answer,14,Ui.TEXT),Ui.wide(this,6));
            ai.addView(Ui.text(this,"Supporto informativo generato da IA, non una diagnosi professionale.",12,Ui.MUTED),Ui.wide(this,8));
            Button clear=Ui.button(this,"Elimina analisi",Ui.TEXT_ONLY);clear.setOnClickListener(v->{HealthStore.prefs(this,vehicle).edit().remove("ai_answer").remove("ai_at").apply();build();});ai.addView(clear);
        }
        body.addView(ai,Ui.wide(this,10));Ui.section(body,"Bacheca");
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
    }
    private void allowNotifications(){if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},701);}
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
        HealthGemini.ask(this,report,(answer,error)->runOnUiThread(()->{
            asking=false;
            if(error==null&&answer!=null&&!answer.trim().isEmpty())HealthStore.prefs(this,id).edit().putString("ai_answer",answer.substring(0,Math.min(answer.length(),12000))).putLong("ai_at",System.currentTimeMillis()).apply();
            if(!isFinishing()&&!isDestroyed()){if(error!=null)Toast.makeText(this,error,Toast.LENGTH_LONG).show();build();}
        }));
    }
}
