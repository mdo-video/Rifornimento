package com.mdovideo.rifornimento;
import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.Gravity;
import android.widget.*;
import android.content.Intent;
import android.net.Uri;

public class UpdatesActivity extends ThemedActivity {
    private final Handler ui=new Handler(Looper.getMainLooper());
    private boolean checking,installing,active;
    private String message="";
    private String shownVersion="",shownReady="";
    private TextView state;
    private ProgressBar progress;
    private final Runnable tick=new Runnable(){public void run(){
        if(!active)return;
        if(checking||Updater.downloading){
            long total=Updater.expectedBytes,done=Updater.downloadedBytes;
            if(Updater.downloading&&total>0){
                int percent=(int)Math.min(100,done*100/total);
                state.setText("Download in corso · "+percent+"%");
                progress.setIndeterminate(false);progress.setProgress(percent);
            }else{state.setText("Controllo aggiornamenti…");progress.setIndeterminate(true);}
            progress.setVisibility(View.VISIBLE);
        }else if(!installing){Updater.Info available=UpdateJob.available(UpdatesActivity.this);String current=available==null?"":available.version;String ready=UpdateJob.prefs(UpdatesActivity.this).getString("ready_version","");if((progress!=null&&progress.getVisibility()==View.VISIBLE)||!current.equals(shownVersion)||!ready.equals(shownReady))build();}
        ui.postDelayed(this,500);
    }};
    @Override protected void onCreate(Bundle b){super.onCreate(b);}
    @Override protected void onResume(){super.onResume();active=true;build();ui.removeCallbacks(tick);ui.post(tick);}
    @Override protected void onPause(){active=false;ui.removeCallbacks(tick);super.onPause();}
    private void build(){
        Ui.Page page=Ui.page(this,"Aggiornamenti",true);
        LinearLayout[] panes=Ui.split(page.content,.45f);LinearLayout col=panes[0],notesPane=panes[1];
        LinearLayout card=Ui.hero(this);
        
        ImageView icon=new ImageView(this);icon.setImageResource(R.drawable.i_update);icon.setColorFilter(Ui.ACCENT);
        LinearLayout.LayoutParams ip=new LinearLayout.LayoutParams(Ui.dp(this,48),Ui.dp(this,48));ip.gravity=Gravity.CENTER;card.addView(icon,ip);
        String version=Updater.cachedVersion(this);
        Updater.Info available=UpdateJob.available(this);shownVersion=available==null?"":available.version;shownReady=UpdateJob.prefs(this).getString("ready_version","");
        boolean ready=!version.isEmpty()&&(available==null||!Updater.newer(available.version,version));
        boolean pending=available!=null&&!ready;
        TextView title=Ui.text(this,ready?"Aggiornamento pronto":pending?"Nuova versione disponibile":"Rifornimento",23,Ui.TEXT);title.setTypeface(Ui.medium());title.setGravity(Gravity.CENTER);card.addView(title,Ui.wide(this,12));
        TextView installed=Ui.text(this,"Versione installata "+Updater.installed(this),13,Ui.MUTED);installed.setGravity(Gravity.CENTER);card.addView(installed,Ui.wide(this,6));
        state=Ui.text(this,ready?"Versione "+version+" già scaricata":pending?"Versione "+available.version.replaceFirst("^v","")+" · "+(message.isEmpty()?"da scaricare":message):message.isEmpty()?"Controllo automatico attivo":message,15,Ui.ACCENT);state.setGravity(Gravity.CENTER);card.addView(state,Ui.wide(this,12));
        if(message.startsWith("Controllo non riuscito:")||message.startsWith("Aggiornamento non completato:"))state.setTextColor(Ui.WARNING);
        progress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);progress.setMax(100);progress.setVisibility(checking||Updater.downloading?View.VISIBLE:View.GONE);card.addView(progress,Ui.wide(this,8));
        if(ready){
            TextView detail=Ui.text(this,"Il file è pronto. Conferma l’installazione nella schermata Android. Le impostazioni e lo storico vengono mantenuti aggiornando senza disinstallare.",14,Ui.MUTED);
            card.addView(detail,Ui.wide(this,12));
            Button install=Ui.button(this,installing?"Apertura installazione…":"Installa aggiornamento",Ui.FILLED);Ui.icon(install,R.drawable.i_update);install.setEnabled(!installing&&!checking);
            install.setOnClickListener(new View.OnClickListener(){public void onClick(View v){install();}});card.addView(install,Ui.wide(this,16));
        }
        Button check=Ui.button(this,checking?"Controllo in corso…":pending?"Scarica aggiornamento":"Cerca aggiornamenti",ready?Ui.TEXT_ONLY:Ui.FILLED);Ui.icon(check,pending?R.drawable.i_download:R.drawable.i_refresh);check.setEnabled(!checking&&!installing);
        check.setOnClickListener(new View.OnClickListener(){public void onClick(View v){check();}});card.addView(check,Ui.wide(this,8));
        if(!ready&&(message.startsWith("Controllo non riuscito:")||message.startsWith("Aggiornamento non completato:"))){
            Button direct=Ui.button(this,"Apri download sul sito",Ui.OUTLINED);Ui.icon(direct,R.drawable.i_download);
            direct.setOnClickListener(v->{try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://github.com/"+Updater.REPO+"/releases/latest")));}catch(Exception ignored){}});card.addView(direct,Ui.wide(this,6));
        }
        col.addView(card);
        if(ready){
            String notes=UpdateJob.prefs(this).getString("ready_notes","");
            String tag=UpdateJob.prefs(this).getString("ready_version","");
            if(!notes.trim().isEmpty()&&!Updater.newer(tag,version)&&!Updater.newer(version,tag)){
                notesPane.addView(Ui.label(this,"Note della versione"),Ui.wide(this,8));
                addNotes(notesPane,notes);
            }
        }
        if(pending&&!available.notes.trim().isEmpty()){notesPane.addView(Ui.label(this,"Note della nuova versione"),Ui.wide(this,8));addNotes(notesPane,available.notes);}
        if(!ready&&!pending){
            notesPane.addView(Ui.label(this,"Novità della versione installata"),Ui.wide(this,8));
            try{
                java.io.InputStream in=getAssets().open("changelog.md");
                java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream();
                try{byte[] buf=new byte[2048];int n;while((n=in.read(buf))!=-1)out.write(buf,0,n);}finally{in.close();}
                addNotes(notesPane,out.toString("UTF-8"));
            }catch(java.io.IOException e){notesPane.addView(Ui.text(this,"Consulta le note su GitHub.",13,Ui.MUTED));}
        }
        Ui.section(notesPane,"Aggiornamenti automatici");LinearLayout autoCard=Ui.card(this);
        autoCard.addView(Ui.text(this,"L’app cerca nuove versioni anche in background e avvisa appena ne rileva una, prima del download. Android può ritardare il controllo periodico. L’installazione resta una tua scelta.",14,Ui.MUTED),Ui.wide(this,4));
        UpdateJob.ensureChannel(this);UpdateJob.schedule(this);
        long last=UpdateJob.prefs(this).getLong("last_success",0);
        autoCard.addView(Ui.text(this,"Notifiche: "+(UpdateJob.allowed(this)?"attive":"disattivate")+" · ultimo controllo riuscito: "+(last>0?new java.text.SimpleDateFormat("dd/MM HH:mm",java.util.Locale.ITALY).format(new java.util.Date(last)):"non ancora registrato"),12,Ui.MUTED),Ui.wide(this,6));
        Button notification=Ui.button(this,"Impostazioni notifiche",Ui.OUTLINED);
        notification.setOnClickListener(new View.OnClickListener(){public void onClick(View w){try{Intent intent=new Intent("android.settings.APP_NOTIFICATION_SETTINGS");intent.putExtra("android.provider.extra.APP_PACKAGE",getPackageName());startActivity(intent);}catch(Exception e){startActivity(new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+getPackageName())));}}});Ui.icon(notification,R.drawable.i_settings);autoCard.addView(notification,Ui.wide(this,8));notesPane.addView(autoCard);
        Button details=Ui.button(this,"Tutte le versioni su GitHub",Ui.TEXT_ONLY);
        details.setOnClickListener(new View.OnClickListener(){public void onClick(View v){try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://github.com/"+Updater.REPO+"/releases")));}catch(Exception ignored){}}});notesPane.addView(details,Ui.wide(this,6));
        if(!message.isEmpty()&&ready)notesPane.addView(Ui.text(this,message,13,Ui.MUTED),Ui.wide(this,4));
    }
    private void addNotes(LinearLayout col,String notes){
        LinearLayout box=Ui.card(this);
        for(String raw:notes.split("\\r?\\n")){
            String line=raw.trim();
            if(line.isEmpty())continue;
            boolean bullet=line.startsWith("- ")||line.startsWith("* ");
            boolean heading=line.startsWith("#");
            if(heading)line=line.replaceFirst("^#+\\s*","");
            else if(bullet)line=line.substring(2);
            line=line.replace("**","");
            TextView text=Ui.text(this,(bullet?"•  ":"")+line,heading?15:13,heading?Ui.TEXT:Ui.MUTED);
            if(heading)text.setTypeface(Ui.medium());
            box.addView(text,Ui.wide(this,5));
        }
        col.addView(box,Ui.wide(this,4));
    }
    private void check(){
        if(checking||installing)return;checking=true;message="";build();
        new Thread(new Runnable(){public void run(){
            String result;
            try{Updater.Info info=UpdateJob.check(getApplicationContext());Prefs.setLastCheck(UpdatesActivity.this,System.currentTimeMillis());result=info==null?"Hai già la versione più recente":"Aggiornamento scaricato e verificato";}
            catch(Exception e){android.util.Log.w("Rifornimento","Controllo aggiornamenti",e);String detail=e.getMessage();if(detail==null||detail.trim().isEmpty())detail=e.getClass().getSimpleName();if(detail.length()>180)detail=detail.substring(0,180);result=(UpdateJob.available(UpdatesActivity.this)!=null?"Aggiornamento non completato: ":"Controllo non riuscito: ")+detail;}
            final String text=result;ui.post(new Runnable(){public void run(){checking=false;message=text;if(!isDestroyed()&&active)build();}});
        }}).start();
    }
    private void install(){
        if(installing||checking)return;installing=true;build();
        new Thread(new Runnable(){public void run(){
            String result="";
            try{Updater.installReady(UpdatesActivity.this);}catch(Exception e){result="Installazione non avviata: "+e.getMessage();}
            final String text=result;ui.post(new Runnable(){public void run(){installing=false;message=text;if(!isDestroyed()&&active)build();}});
        }}).start();
    }
}
