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

public class RoutingMapsActivity extends Activity {
    private static final int PICK=114;
    private static final long MAX_FILE=600L*1024*1024;
    private TextView status,listing;
    private Button pick;
    private boolean importing;
    @Override public void onCreate(Bundle b){super.onCreate(b);Ui.Page page=Ui.page(this,"Mappe offline",true);
        LinearLayout c=page.content;c.setPadding(Ui.dp(this,20),Ui.dp(this,12),Ui.dp(this,20),Ui.dp(this,20));
        c.addView(Ui.text(this,"Motore BRouter integrato "+EmbeddedRouting.VERSION,17,Ui.TEXT));
        c.addView(Ui.text(this,"Importa i file stradali .rd5 già scaricati. Se hai usato BRouter, cerca Android/media/btools.routingapp/brouter/segments4 nel selettore file. I file vengono copiati nello spazio privato di Rifornimento; puoi poi usare il motore senza l'altra app.",13,Ui.MUTED),Ui.wide(this,12));
        pick=Ui.button(this,"Importa mappe .rd5",Ui.FILLED);c.addView(pick,Ui.wide(this,8));pick.setOnClickListener(new View.OnClickListener(){public void onClick(View v){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("*/*");i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true);try{startActivityForResult(i,PICK);}catch(Exception e){status.setText("Selettore file non disponibile.");}}});
        status=Ui.text(this,"",13,Ui.MUTED);c.addView(status,Ui.wide(this,8));listing=Ui.text(this,"",13,Ui.TEXT);c.addView(listing,Ui.wide(this,10));
        c.addView(Ui.text(this,"© OpenStreetMap contributors · dati stradali BRouter. Importazione locale, nessun download automatico in questa versione.",11,Ui.MUTED),Ui.wide(this,8));refresh();
    }
    private void refresh(){File[] maps=EmbeddedRouting.maps(this);Arrays.sort(maps);long bytes=0;StringBuilder names=new StringBuilder();for(File f:maps){bytes+=f.length();names.append("\n").append(f.getName());}listing.setText(maps.length+" mappe · "+String.format(Locale.ITALY,"%.1f MB",bytes/1048576.0)+names);}
    @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(request!=PICK||result!=RESULT_OK||data==null||importing)return;
        final List<Uri> uris=new ArrayList<Uri>();if(data.getClipData()!=null){for(int i=0;i<data.getClipData().getItemCount();i++)uris.add(data.getClipData().getItemAt(i).getUri());}else if(data.getData()!=null)uris.add(data.getData());if(uris.isEmpty())return;
        importing=true;pick.setEnabled(false);status.setText("Importazione mappe…");
        final Context app=getApplicationContext();
        new Thread(new Runnable(){public void run(){int ok=0,bad=0;for(Uri u:uris){try{copy(app,u);ok++;}catch(Exception e){bad++;}}final String msg=ok+" mappe importate · "+bad+" non importate. Se necessario riprova selezionando file .rd5 validi e controlla lo spazio libero.";runOnUiThread(new Runnable(){public void run(){if(isFinishing()||isDestroyed())return;importing=false;pick.setEnabled(true);status.setText(msg);refresh();}});}},"map-import").start();
    }
    private static void copy(Context c,Uri u)throws Exception{
        String name=null;long size=-1;
        try(Cursor cursor=c.getContentResolver().query(u,new String[]{OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE},null,null,null)){if(cursor!=null&&cursor.moveToFirst()){name=cursor.getString(0);if(!cursor.isNull(1))size=cursor.getLong(1);}}
        if(!EmbeddedRouting.segmentName(name)||size==0||size>MAX_FILE)throw new IOException("file non valido");
        File dir=EmbeddedRouting.segments(c);if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException("directory");
        if(size>0&&dir.getUsableSpace()<size+16L*1024*1024)throw new IOException("spazio");
        File tmp=File.createTempFile("segment-",".tmp",dir);long total=0;
        try{
            try(InputStream in=c.getContentResolver().openInputStream(u);FileOutputStream out=new FileOutputStream(tmp)){if(in==null)throw new IOException("input");byte[] buf=new byte[65536];int n;while((n=in.read(buf))!=-1){total+=n;if(total>MAX_FILE)throw new IOException("file troppo grande");out.write(buf,0,n);}out.getFD().sync();}
            if(total<1024||(size>=0&&size!=total))throw new IOException("dimensione");
            if(!tmp.renameTo(new File(dir,name)))throw new IOException("salvataggio");
        }finally{tmp.delete();}
    }
}
