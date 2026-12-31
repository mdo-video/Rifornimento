package com.mdovideo.rifornimento;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

public class UpdatesActivity extends ThemedActivity {
    private static final String STORE_PACKAGE="it.mdovideo.store";
    private static final String STORE_RELEASE="https://github.com/mdo-video/MDO-App-Store/releases/latest";
    @Override protected void onCreate(Bundle b){
        super.onCreate(b);
        Ui.Page page=Ui.page(this,"Aggiornamenti",true);
        LinearLayout card=Ui.hero(this);
        ImageView icon=new ImageView(this);
        icon.setImageResource(R.drawable.i_update);
        icon.setColorFilter(Ui.ACCENT);
        LinearLayout.LayoutParams ip=new LinearLayout.LayoutParams(Ui.dp(this,48),Ui.dp(this,48));
        ip.gravity=Gravity.CENTER;card.addView(icon,ip);
        TextView title=Ui.text(this,"Rifornimento",23,Ui.TEXT);
        title.setTypeface(Ui.medium());title.setGravity(Gravity.CENTER);
        card.addView(title,Ui.wide(this,12));
        TextView version=Ui.text(this,"Versione installata "+Updater.installed(this),14,Ui.MUTED);
        version.setGravity(Gravity.CENTER);card.addView(version,Ui.wide(this,6));
        TextView body=Ui.text(this,"Verifica e installa le nuove versioni nel MDO App Store. Gli aggiornamenti mantengono dati, veicoli e cronologia.",15,Ui.TEXT);
        card.addView(body,Ui.wide(this,16));
        Button open=Ui.button(this,"Apri MDO App Store",Ui.FILLED);
        Ui.icon(open,R.drawable.i_update);
        open.setOnClickListener(v->openStore());card.addView(open,Ui.wide(this,16));
        page.content.addView(card,Ui.wide(this,12));
    }
    private void openStore(){
        Intent app=getPackageManager().getLaunchIntentForPackage(STORE_PACKAGE);
        try{
            if(app!=null){startActivity(app);return;}
            startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(STORE_RELEASE)));
        }catch(Exception e){
            Toast.makeText(this,"Apri MDO App Store per aggiornare Rifornimento.",Toast.LENGTH_LONG).show();
        }
    }
}
