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

public class UpdatesActivity extends Activity {
    private final Handler ui=new Handler(Looper.getMainLooper());
    private boolean checking,installing,active;
    private String message="";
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
        }else if(!installing&&progress!=null&&progress.getVisibility()==View.VISIBLE)build();
        ui.postDelayed(this,500);
    }};
    @Override protected void onCreate(Bundle b){super.onCreate(b);}
    @Override protected void onResume(){super.onResume();active=true;build();ui.removeCallbacks(tick);ui.post(tick);}
    @Override protected void onPause(){active=false;ui.removeCallbacks(tick);super.onPause();}
    private void build(){
        Ui.Page page=Ui.page(this,"Aggiornamenti",true);
        LinearLayout col=page.content;
        LinearLayout card=Ui.card(this);
        card.setPadding(Ui.dp(this,18),Ui.dp(this,18),Ui.dp(this,18),Ui.dp(this,18));
        ImageView icon=new ImageView(this);icon.setImageResource(R.drawable.i_update);icon.setColorFilter(Ui.ACCENT);
        LinearLayout.LayoutParams ip=new LinearLayout.LayoutParams(Ui.dp(this,48),Ui.dp(this,48));ip.gravity=Gravity.CENTER;card.addView(icon,ip);
        String version=Updater.cachedVersion(this);
        boolean ready=!version.isEmpty();
        TextView title=Ui.text(this,ready?"Aggiornamento pronto":"Rifornimento",23,Ui.TEXT);title.setTypeface(Ui.medium());title.setGravity(Gravity.CENTER);card.addView(title,Ui.wide(this,12));
        TextView installed=Ui.text(this,"Versione installata "+Updater.installed(this),13,Ui.MUTED);installed.setGravity(Gravity.CENTER);card.addView(installed,Ui.wide(this,6));
        state=Ui.text(this,ready?"Versione "+version+" già scaricata":message.isEmpty()?"Download automatico attivo":message,15,Ui.ACCENT);state.setGravity(Gravity.CENTER);card.addView(state,Ui.wide(this,12));
        progress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);progress.setMax(100);progress.setVisibility(checking||Updater.downloading?View.VISIBLE:View.GONE);card.addView(progress,Ui.wide(this,8));
        if(ready){
            TextView detail=Ui.text(this,"Il file è pronto. Conferma l’installazione nella schermata Android. Le impostazioni e lo storico vengono mantenuti aggiornando senza disinstallare.",14,Ui.MUTED);
            card.addView(detail,Ui.wide(this,12));
            Button install=Ui.button(this,installing?"Apertura installazione…":"Installa aggiornamento",Ui.FILLED);install.setEnabled(!installing&&!checking);
            install.setOnClickListener(new View.OnClickListener(){public void onClick(View v){install();}});card.addView(install,Ui.wide(this,16));
        }
        Button check=Ui.button(this,checking?"Controllo in corso…":"Cerca aggiornamenti",ready?Ui.OUTLINED:Ui.FILLED);check.setEnabled(!checking&&!installing);
        check.setOnClickListener(new View.OnClickListener(){public void onClick(View v){check();}});card.addView(check,Ui.wide(this,8));
        col.addView(card);
        if(ready){
            String notes=UpdateJob.prefs(this).getString("ready_notes","");
            String tag=UpdateJob.prefs(this).getString("ready_version","");
            if(!notes.trim().isEmpty()&&!Updater.newer(tag,version)&&!Updater.newer(version,tag)){
                col.addView(Ui.label(this,"Note della versione"),Ui.wide(this,8));
                addNotes(col,notes);
            }
        }
        if(!ready){
            col.addView(Ui.label(this,"Novità della versione installata"),Ui.wide(this,8));
            try{
                java.io.InputStream in=getAssets().open("changelog.md");
                java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream();
                try{byte[] buf=new byte[2048];int n;while((n=in.read(buf))!=-1)out.write(buf,0,n);}finally{in.close();}
                addNotes(col,out.toString("UTF-8"));
            }catch(java.io.IOException e){col.addView(Ui.text(this,"Consulta le note su GitHub.",13,Ui.MUTED));}
        }
        col.addView(Ui.label(this,"Aggiornamenti automatici"),Ui.wide(this,8));
        col.addView(Ui.text(this,"L’app controlla periodicamente le nuove versioni, scarica l’APK e invia una notifica quando è pronto. L’installazione resta una tua scelta.",14,Ui.MUTED),Ui.wide(this,4));
        Button details=Ui.button(this,"Tutte le versioni su GitHub",Ui.TEXT_ONLY);
        details.setOnClickListener(new View.OnClickListener(){public void onClick(View v){try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://github.com/"+Updater.REPO+"/releases")));}catch(Exception ignored){}}});col.addView(details,Ui.wide(this,6));
        if(!message.isEmpty()&&ready)col.addView(Ui.text(this,message,13,Ui.MUTED),Ui.wide(this,4));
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
            catch(Exception e){result="Controllo non riuscito. Riprova con una connessione attiva.";}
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
