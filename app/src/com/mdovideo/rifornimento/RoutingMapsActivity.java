package com.mdovideo.rifornimento;
import android.app.*;
import android.content.*;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.widget.*;
import android.view.*;
import java.io.*;
import java.util.*;

public class RoutingMapsActivity extends ThemedActivity {
    private static final int PICK=114;
    private static final long MAX_FILE=600L*1024*1024;
    private TextView status,listing;
    private Button pick,download,update,remove,cancel;
    private ProgressBar progress;
    private boolean importing;
    private Thread worker;
    @Override public void onCreate(Bundle b){super.onCreate(b);Ui.Page page=Ui.page(this,"Mappe offline",true);
        LinearLayout c=page.content;c.setPadding(Ui.dp(this,20),Ui.dp(this,12),Ui.dp(this,20),Ui.dp(this,20));
        c.addView(Ui.heading(this,"Gestisci le mappe",22));c.addView(Ui.text(this,"Motore BRouter integrato "+EmbeddedRouting.VERSION,13,Ui.MUTED),Ui.wide(this,4));
        c.addView(Ui.text(this,"Scarica solo le zone necessarie. I dati restano sul telefono e il motore integrato non richiede BRouter esterno.",13,Ui.MUTED),Ui.wide(this,12));
        download=Ui.button(this,"Scarica mappe",Ui.FILLED);c.addView(download,Ui.wide(this,8));download.setOnClickListener(new View.OnClickListener(){public void onClick(View v){chooseRegion();}});
        update=Ui.button(this,"Aggiorna mappe installate",Ui.TEXT_ONLY);c.addView(update,Ui.wide(this,4));update.setOnClickListener(new View.OnClickListener(){public void onClick(View v){ArrayList<String> names=new ArrayList<String>();for(File x:EmbeddedRouting.maps(RoutingMapsActivity.this))if(Arrays.asList(RoutingMapStore.ITALY).contains(x.getName()))names.add(x.getName());if(names.isEmpty()){status.setText("Nessuna mappa italiana da aggiornare.");return;}confirmDownload(names.toArray(new String[0]),true);}});
        remove=Ui.button(this,"Elimina mappe",Ui.TEXT_ONLY);c.addView(remove,Ui.wide(this,4));remove.setOnClickListener(new View.OnClickListener(){public void onClick(View v){chooseRemove();}});
        pick=Ui.button(this,"Importa mappe .rd5",Ui.OUTLINED);c.addView(pick,Ui.wide(this,8));pick.setOnClickListener(new View.OnClickListener(){public void onClick(View v){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("*/*");i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true);try{startActivityForResult(i,PICK);}catch(Exception e){status.setText("Selettore file non disponibile.");}}});
        progress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);progress.setMax(100);progress.setVisibility(View.GONE);c.addView(progress,Ui.wide(this,8));
        cancel=Ui.button(this,"Annulla operazione",Ui.TEXT_ONLY);cancel.setVisibility(View.GONE);c.addView(cancel);cancel.setOnClickListener(new View.OnClickListener(){public void onClick(View v){if(worker!=null){worker.interrupt();status.setText("Annullamento…");}}});
        status=Ui.text(this,"",13,Ui.MUTED);c.addView(status,Ui.wide(this,8));listing=Ui.text(this,"",13,Ui.TEXT);c.addView(listing,Ui.wide(this,10));
        c.addView(Ui.text(this,"© OpenStreetMap contributors · dati stradali BRouter / ODbL. Fonte beta: brouter.de. Nessuna garanzia di servizio; infrastruttura dedicata necessaria prima della vendita.",11,Ui.MUTED),Ui.wide(this,8));refresh();
        final String missing=getIntent().getStringExtra("missing_tile");
        if(missing!=null&&Arrays.asList(RoutingMapStore.ITALY).contains(missing))confirmDownload(new String[]{missing},true);
        else if(missing!=null)status.setText("Quadrante "+missing+" fuori dal download Italia. Importa il file .rd5 corrispondente.");
    }
    private void refresh(){File[] maps=EmbeddedRouting.maps(this);Arrays.sort(maps);long bytes=0;StringBuilder names=new StringBuilder();for(File f:maps){bytes+=f.length();names.append("\n").append(f.getName());}listing.setText(maps.length+" mappe · "+String.format(Locale.ITALY,"%.1f MB",bytes/1048576.0)+"\nSpazio disponibile: "+String.format(Locale.ITALY,"%.1f GB",getFilesDir().getUsableSpace()/1073741824.0)+names);}
    private void busy(boolean value){
        importing=value;pick.setEnabled(!value);download.setEnabled(!value);update.setEnabled(!value);remove.setEnabled(!value);
        progress.setVisibility(value?View.VISIBLE:View.GONE);cancel.setVisibility(value?View.VISIBLE:View.GONE);
    }
    private void chooseRegion(){
        final String[] labels={"Nord Italia","Centro Italia","Sud Italia","Sardegna e Sicilia","Intera Italia","Scegli singoli quadranti"};
        new AlertDialog.Builder(this).setTitle("Scarica zone stradali").setItems(labels,new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int n){
            if(n==5){chooseTiles();return;}
            String[][] regions={RoutingMapStore.NORTH,RoutingMapStore.CENTER,RoutingMapStore.SOUTH,RoutingMapStore.ISLANDS,RoutingMapStore.ITALY};confirmDownload(regions[n],false);
        }}).show();
    }
    private void chooseTiles(){
        final String[] tiles=RoutingMapStore.ITALY;final boolean[] selected=new boolean[tiles.length];
        new AlertDialog.Builder(this).setTitle("Quadranti da 5° × 5°").setMultiChoiceItems(tiles,selected,new DialogInterface.OnMultiChoiceClickListener(){public void onClick(DialogInterface d,int n,boolean checked){selected[n]=checked;}}).setNegativeButton("Annulla",null).setPositiveButton("Continua",new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int n){ArrayList<String> names=new ArrayList<String>();for(int i=0;i<tiles.length;i++)if(selected[i])names.add(tiles[i]);confirmDownload(names.toArray(new String[0]),false);}}).show();
    }
    private void confirmDownload(String[] names,final boolean force){
        final ArrayList<String> pending=new ArrayList<String>();for(String name:names)if(force||!new File(EmbeddedRouting.segments(this),name).isFile())pending.add(name);
        if(pending.isEmpty()){status.setText("Le mappe selezionate sono già installate.");return;}
        new AlertDialog.Builder(this).setTitle(force?"Aggiorna mappe":"Conferma download").setMessage(pending.size()+" quadranti da brouter.de, anche centinaia di MB ciascuno. Consigliato Wi-Fi. Il download è manuale e limitato alla beta; resta in questa schermata. I file precedenti sono conservati fino alla verifica dei nuovi.").setNegativeButton("Annulla",null).setPositiveButton("Avvia",new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int n){startDownload(pending);}}).show();
    }
    private void startDownload(final List<String> names){
        if(importing)return;busy(true);progress.setIndeterminate(true);
        final Context app=getApplicationContext();
        worker=new Thread(new Runnable(){public void run(){
            int done=0;String error="";
            try{for(final String name:names){
                if(Thread.currentThread().isInterrupted())throw new InterruptedException();
                final int index=done+1;
                RoutingMapStore.download(app,name,new RoutingMapStore.Progress(){public void bytes(final long got,final long total){runOnUiThread(new Runnable(){public void run(){if(isDestroyed())return;progress.setIndeterminate(total<=0);if(total>0)progress.setProgress((int)Math.min(100,got*100/total));status.setText(index+"/"+names.size()+" · "+name+" · "+String.format(Locale.ITALY,"%.1f MB",got/1048576.0)+(total>0&&got>=total?" · verifica integrità":""));}});}});
                done++;if(done<names.size())Thread.sleep(1500);
            }}catch(Exception e){error=Thread.currentThread().isInterrupted()||e instanceof InterruptedException?"Annullato.":e.getMessage()==null?"Download non riuscito.":e.getMessage();}
            final String result=done+"/"+names.size()+" mappe salvate. "+error;
            runOnUiThread(new Runnable(){public void run(){if(isDestroyed())return;busy(false);worker=null;status.setText(result);refresh();}});
        }},"map-download");worker.start();
    }
    private void chooseRemove(){
        final File[] maps=EmbeddedRouting.maps(this);if(maps.length==0)return;
        final String[] names=new String[maps.length];for(int i=0;i<maps.length;i++)names[i]=maps[i].getName();
        new AlertDialog.Builder(this).setTitle("Scegli mappa da eliminare").setItems(names,new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,final int n){
            new AlertDialog.Builder(RoutingMapsActivity.this).setTitle("Eliminare "+names[n]+"?").setMessage("La zona non sarà più disponibile per il calcolo offline.").setNegativeButton("Annulla",null).setPositiveButton("Elimina",new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int w){status.setText(RoutingMapStore.remove(RoutingMapsActivity.this,names[n])?"Mappa eliminata.":"Eliminazione non riuscita.");refresh();}}).show();
        }}).show();
    }
    @Override protected void onDestroy(){if(worker!=null)worker.interrupt();super.onDestroy();}
    @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(request!=PICK||result!=RESULT_OK||data==null||importing)return;
        final List<Uri> uris=new ArrayList<Uri>();if(data.getClipData()!=null){for(int i=0;i<data.getClipData().getItemCount();i++)uris.add(data.getClipData().getItemAt(i).getUri());}else if(data.getData()!=null)uris.add(data.getData());if(uris.isEmpty())return;
        busy(true);progress.setIndeterminate(true);status.setText("Importazione mappe…");
        final Context app=getApplicationContext();
        worker=new Thread(new Runnable(){public void run(){int ok=0,bad=0;for(Uri u:uris){if(Thread.currentThread().isInterrupted())break;try{copy(app,u);ok++;}catch(Exception e){bad++;}}final String msg=ok+" mappe importate · "+bad+" non importate. Se necessario riprova selezionando file .rd5 validi e controlla lo spazio libero.";runOnUiThread(new Runnable(){public void run(){if(isFinishing()||isDestroyed())return;busy(false);worker=null;status.setText(msg);refresh();}});}},"map-import");worker.start();
    }
    private static void copy(Context c,Uri u)throws Exception{
        String name=null;long size=-1;
        try(Cursor cursor=c.getContentResolver().query(u,new String[]{OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE},null,null,null)){if(cursor!=null&&cursor.moveToFirst()){name=cursor.getString(0);if(!cursor.isNull(1))size=cursor.getLong(1);}}
        if(!EmbeddedRouting.segmentName(name)||size==0||size>MAX_FILE)throw new IOException("file non valido");
        File dir=EmbeddedRouting.segments(c);if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException("directory");
        if(size>0&&dir.getUsableSpace()<size+16L*1024*1024)throw new IOException("spazio");
        File tmp=File.createTempFile("segment-",".tmp",dir);long total=0;
        try{
            try(InputStream in=c.getContentResolver().openInputStream(u);FileOutputStream out=new FileOutputStream(tmp)){if(in==null)throw new IOException("input");byte[] buf=new byte[65536];int n;while((n=in.read(buf))!=-1){if(Thread.currentThread().isInterrupted())throw new InterruptedIOException("Annullato");total+=n;if(total>MAX_FILE||dir.getUsableSpace()<RoutingMapStore.MARGIN)throw new IOException("file troppo grande");out.write(buf,0,n);}out.getFD().sync();}
            if(total<1024||(size>=0&&size!=total))throw new IOException("dimensione");
            RoutingMapStore.save(c,tmp,name);
        }finally{tmp.delete();}
    }
}
