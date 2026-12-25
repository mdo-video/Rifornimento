package com.mdovideo.rifornimento;
import android.app.AlertDialog;
import android.os.Bundle;
import android.widget.*;
import java.io.*;
import java.text.SimpleDateFormat;
import java.util.*;

public class ObdTripsActivity extends ThemedActivity {
    @Override public void onCreate(Bundle b){super.onCreate(b);build();}
    @Override public void onResume(){super.onResume();build();}
    private void build(){
        Ui.Page page=Ui.page(this,"Storico OBD",true);
        TripRecorder rec=new TripRecorder(new File(getFilesDir(),"obd_trips/"+Garage.active(this)));
        try{
            List<TripRecorder.Trip> list=rec.history();
            TripRecorder.Trip open=rec.current();
            if(open!=null&&open.km>=.1)list.add(open);
            if(list.isEmpty())page.content.addView(Ui.text(this,"Nessun viaggio registrato per questo veicolo.",15,Ui.MUTED));
            SimpleDateFormat date=new SimpleDateFormat("EEE d MMM yyyy · HH:mm",Locale.ITALY);
            for(int i=list.size()-1;i>=0;i--){
                TripRecorder.Trip t=list.get(i);
                boolean running=open!=null&&t.start==open.start&&System.currentTimeMillis()-t.end<=TripRecorder.MERGE_MS;
                LinearLayout card=Ui.card(this);
                card.addView(Ui.heading(this,date.format(new Date(t.start))+(running?" · in corso":""),16));
                card.addView(Ui.value(this,String.format(Locale.ITALY,"%.1f km",t.km),false));
                String fuel=t.fuelComplete()?String.format(Locale.ITALY,"%.2f L · %.1f L/100 km (da centralina)",t.litres,t.lPer100()):"Consumo non disponibile";
                card.addView(Ui.text(this,String.format(Locale.ITALY,"Guida %d min · al minimo %d min · max %.0f km/h",t.drivingMs/60000,t.idleMs/60000,t.maxKmh),14,Ui.MUTED));
                card.addView(Ui.text(this,fuel,14,Ui.MUTED));
                if(!running)card.setOnLongClickListener(v->{
                    new AlertDialog.Builder(this).setTitle("Eliminare il viaggio?").setNegativeButton("Annulla",null)
                        .setPositiveButton("Elimina",(d,w)->{try{rec.delete(t.start);}catch(IOException e){Toast.makeText(this,"Eliminazione non riuscita",Toast.LENGTH_LONG).show();}build();}).show();
                    return true;});
                page.content.addView(card,Ui.wide(this,10));
            }
        }catch(IOException e){page.content.addView(Ui.text(this,"Impossibile leggere lo storico.",15,Ui.MUTED));}
    }
}
