package com.mdovideo.rifornimento;
import android.app.*;
import android.content.*;
import android.os.Bundle;
import android.net.Uri;
import android.view.View;
import android.widget.*;
import java.io.*;
import java.util.*;
public class BackupActivity extends ThemedActivity {
    private static final int EXPORT=901,IMPORT=902;
    private LinearLayout col;
    private TextView status;
    private Button export,restore,undo;
    private boolean busy;
    @Override public void onCreate(Bundle state){super.onCreate(state);build();}
    private void build(){
        Ui.Page page=Ui.page(this,"Backup e ripristino",true);LinearLayout[] panes=Ui.split(page.content,.5f);col=panes[0];LinearLayout right=panes[1];
        LinearLayout summary=Ui.hero(this);summary.addView(Ui.heading(this,"Salva i tuoi dati",24));
        summary.addView(Ui.text(this,"Garage, storico, manutenzione, consumi, autonomia, tariffe ACI, preferenze e ultimo viaggio di ogni auto.",14,Ui.MUTED),Ui.wide(this,6));col.addView(summary);
        
        export=Ui.button(this,"Esporta backup",Ui.FILLED);restore=Ui.button(this,"Ripristina da file",Ui.OUTLINED);undo=Ui.button(this,"Ripristina copia precedente",Ui.TEXT_ONLY);
        Ui.icon(export,R.drawable.i_download);Ui.icon(restore,R.drawable.i_import);Ui.icon(undo,R.drawable.i_history);col.addView(export,Ui.wide(this,12));col.addView(restore,Ui.wide(this,8));col.addView(undo,Ui.wide(this,8));undo.setVisibility(BackupStore.hasPrevious(this)?View.VISIBLE:View.GONE);
        status=Ui.text(this,"",14,Ui.TEXT);status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);col.addView(status,Ui.wide(this,8));Ui.section(right,"Prima di esportare");LinearLayout info=Ui.card(this);info.addView(Ui.text(this,"File non cifrato",16,Ui.WARNING));info.addView(Ui.text(this,"Il file contiene anche gli indirizzi salvati dei viaggi. Non è cifrato: conservalo in uno spazio privato. Posizione GPS, foto, cache prezzi e APK non sono inclusi.",13,Ui.MUTED),Ui.wide(this,8));right.addView(info);
        export.setOnClickListener(new View.OnClickListener(){public void onClick(View v){pick(true);}});
        restore.setOnClickListener(new View.OnClickListener(){public void onClick(View v){pick(false);}});
        undo.setOnClickListener(new View.OnClickListener(){public void onClick(View v){if(busy)return;try{preview(BackupStore.previousSnapshot(BackupActivity.this));}catch(Exception e){error(e);}}});
    }
    private void pick(boolean save){
        if(busy)return;
        Intent intent=new Intent(save?Intent.ACTION_CREATE_DOCUMENT:Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);intent.setType(save?"application/octet-stream":"*/*");
        if(save)intent.putExtra(Intent.EXTRA_TITLE,"Rifornimento-"+new java.text.SimpleDateFormat("yyyy-MM-dd_HHmm",Locale.ITALY).format(new Date())+".rifornimento");
        try{startActivityForResult(intent,save?EXPORT:IMPORT);}catch(Exception e){error(e);}
    }
    private void busy(boolean value){busy=value;export.setEnabled(!value);restore.setEnabled(!value);undo.setEnabled(!value);}
    private void error(Exception e){status.setText("Operazione non riuscita: "+(e.getMessage()==null?"file non disponibile":e.getMessage()));}
    @Override protected void onActivityResult(int request,int result,Intent intent){
        super.onActivityResult(request,result,intent);
        if(result!=RESULT_OK||intent==null||intent.getData()==null||(request!=EXPORT&&request!=IMPORT))return;
        final Uri uri=intent.getData();
        if(!"content".equals(uri.getScheme())){error(new IOException("Origine file non supportata"));return;}
        if(request==EXPORT){
            final byte[] data;
            try{data=BackupFormat.encode(BackupStore.capture(this));}catch(Exception e){error(e);return;}
            busy(true);status.setText("Salvataggio backup…");
            new Thread(new Runnable(){public void run(){
                Exception failure=null;try(OutputStream out=getContentResolver().openOutputStream(uri,"wt")){
                    if(out==null)throw new IOException("Destinazione non disponibile");out.write(data);out.flush();
                }catch(Exception e){failure=e;}
                final Exception issue=failure;runOnUiThread(new Runnable(){public void run(){if(isDestroyed())return;busy(false);if(issue!=null)error(issue);else status.setText("Backup esportato. Conserva il file prima di cambiare telefono o firma.");}});
            }}).start();
        }else{
            busy(true);status.setText("Verifico il file…");
            new Thread(new Runnable(){public void run(){
                BackupFormat.Snapshot parsed=null;Exception failure=null;
                try{parsed=BackupFormat.decode(BackupFormat.read(getContentResolver().openInputStream(uri)));}catch(Exception e){failure=e;}
                final BackupFormat.Snapshot incoming=parsed;final Exception issue=failure;
                runOnUiThread(new Runnable(){public void run(){if(isDestroyed())return;busy(false);if(issue!=null)error(issue);else preview(incoming);}});
            }}).start();
        }
    }
    private void preview(final BackupFormat.Snapshot incoming){
        String date=new java.text.SimpleDateFormat("dd/MM/yyyy HH:mm",Locale.ITALY).format(new Date(incoming.created));
        String message="Backup del "+date+" · "+incoming.cars.size()+" auto · "+incoming.entries()+" rifornimenti. Sostituisce garage e preferenze attuali; viene conservata una copia locale precedente. Verifica livello e autonomia prima di viaggiare.";
        Ui.choiceSheet(this,"Ripristinare il backup?",message,new String[]{"Ripristina dati","Annulla"},new String[]{"Sostituisci i dati presenti","Mantieni i dati attuali"},null,-1,new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int n){if(n==0){
            busy(true);try{BackupStore.restore(BackupActivity.this,incoming);busy(false);build();status.setText("Ripristino completato. Verifica il livello reale prima di partire.");
                Intent home=new Intent(BackupActivity.this,MainActivity.class);home.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TASK);startActivity(home);finish();
            }catch(Exception e){busy(false);error(e);}
        }}});
    }
}
