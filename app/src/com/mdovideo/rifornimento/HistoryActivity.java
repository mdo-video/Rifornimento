package com.mdovideo.rifornimento;

import android.app.Activity;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.graphics.Typeface;
import java.util.List;
import java.util.Calendar;
import java.util.Locale;
import java.text.SimpleDateFormat;
import java.util.Date;

public class HistoryActivity extends ThemedActivity {
    private int shown=15;
    private boolean statisticsExpanded;
    @Override protected void onCreate(Bundle state){super.onCreate(state);}
    @Override protected void onResume(){super.onResume();build();}

    private LinearLayout metric(String title,String value,String subtitle){
        LinearLayout c=Ui.card(this);
        c.setPadding(Ui.dp(this,12),Ui.dp(this,12),Ui.dp(this,12),Ui.dp(this,12));
        c.addView(Ui.text(this,title,12,Ui.MUTED));
        TextView n=Ui.text(this,value,25,Ui.TEXT);n.setTypeface(Ui.medium());c.addView(n,Ui.wide(this,5));
        c.addView(Ui.text(this,subtitle,11,Ui.MUTED),Ui.wide(this,3));
        return c;
    }
    private void showEntry(int index,History.Entry e){
        final String car=Garage.active(this);
        String unit=e.fuel==3?"kg":"L";
        String message=(e.fuel>=0?Fuel.NAMES[e.fuel]:"Carburante non registrato")+"\nImporto: "+Fuel.e2(e.euros)+" €\nQuantità: "+(History.validQuantity(e.quantity)?Fuel.n1(e.quantity)+" "+unit:"Non registrata")+"\nPrezzo unitario: "+(History.validQuantity(e.quantity)?Fuel.p3(e.unitPrice())+" €/"+unit:"Non registrato")+"\nChilometraggio: "+(e.odometer>=0?e.odometer+" km":"Non registrato")+"\nDistributore: "+(e.station.isEmpty()?"Non registrato":e.station)+(e.full?"\nPieno confermato":"");
        new android.app.AlertDialog.Builder(this).setTitle("Dettagli rifornimento").setMessage(message).setPositiveButton("Modifica",(d,n)->RefuelEditor.show(this,e,x->{boolean ok=Prefs.changeHistory(this,car,index,e,x);if(ok)build();return ok;})).setNeutralButton("Elimina",(d,n)->new android.app.AlertDialog.Builder(this).setTitle("Eliminare il rifornimento?").setMessage("La spesa e le statistiche saranno aggiornate. Il livello attuale del serbatoio non cambia.").setNegativeButton("Annulla",null).setPositiveButton("Elimina",(dd,nn)->{if(Prefs.changeHistory(this,car,index,e,null))build();}).show()).setNegativeButton("Chiudi",null).show();
    }
    private void build(){
        Ui.Page page=Ui.page(this,"Storico",false);
        LinearLayout c=page.content;
        c.addView(Ui.text(this,Ui.shortVehicle(Prefs.carModel(this)),13,Ui.MUTED),Ui.wide(this,6));
        List<History.Entry> entries=Prefs.history(this);
        long now=System.currentTimeMillis();
        double month=History.month(entries,now,0);
        int known=0;for(History.Entry e:entries)if(e.time>0)known++;
        LinearLayout metrics=Ui.hero(this);metrics.addView(Ui.text(this,"Spesa questo mese",14,Ui.MUTED));metrics.addView(Ui.value(this,Fuel.e2(month)+" €",true),Ui.wide(this,6));metrics.addView(Ui.text(this,known==0?"Nessuna data disponibile":"Importi con data",13,Ui.MUTED));Ui.rule(metrics,14);
        metrics.addView(Ui.heading(this,Fuel.e2(History.sum(entries))+" €",20),Ui.wide(this,10));metrics.addView(Ui.text(this,"Totale registrato · "+entries.size()+" rifornimenti",13,Ui.MUTED));c.addView(metrics,Ui.wide(this,12));
        final LinearLayout stats=Ui.column(this);stats.setVisibility(statisticsExpanded?View.VISIBLE:View.GONE);
        final android.widget.Button details=Ui.button(this,statisticsExpanded?"Nascondi statistiche":"Mostra statistiche",Ui.TEXT_ONLY);c.addView(details,Ui.wide(this,6));c.addView(stats);
        details.setOnClickListener(new View.OnClickListener(){public void onClick(View v){statisticsExpanded=!statisticsExpanded;stats.setVisibility(statisticsExpanded?View.VISIBLE:View.GONE);details.setText(statisticsExpanded?"Nascondi statistiche":"Mostra statistiche");}});
        stats.addView(metric("Budget di riferimento",Fuel.e2(Prefs.budget(this))+" €",Prefs.budgetSource(this)),Ui.wide(this,8));
        if(known>0){
            stats.addView(Ui.label(this,"Spesa negli ultimi sei mesi"),Ui.wide(this,8));
            LinearLayout chart=Ui.card(this);
            double[] values=new double[6];double max=1;
            for(int i=0;i<6;i++){values[i]=History.month(entries,now,i-5);max=Math.max(max,values[i]);}
            for(int i=0;i<6;i++){
                Calendar d=Calendar.getInstance();d.setTimeInMillis(now);d.add(Calendar.MONTH,i-5);
                LinearLayout row=Ui.row(this);
                TextView name=Ui.text(this,new SimpleDateFormat("MMM",Locale.ITALY).format(d.getTime()),12,Ui.MUTED);
                row.addView(name,new LinearLayout.LayoutParams(Ui.dp(this,35),-2));
                LinearLayout track=Ui.row(this);track.setBackground(Ui.shape(this,Ui.CONTAINER_HIGHEST,6));
                if(values[i]>0){View bar=new View(this);bar.setBackground(Ui.shape(this,Ui.ACCENT,6));track.addView(bar,new LinearLayout.LayoutParams(0,Ui.dp(this,10),(float)(values[i]/max)));View rest=new View(this);float remaining=(float)(1-values[i]/max);if(remaining>0)track.addView(rest,new LinearLayout.LayoutParams(0,Ui.dp(this,10),remaining));}
                row.addView(track,new LinearLayout.LayoutParams(0,Ui.dp(this,10),1));
                TextView val=Ui.text(this,Fuel.e2(values[i])+" €",12,Ui.TEXT);val.setGravity(android.view.Gravity.END);
                row.addView(val,new LinearLayout.LayoutParams(Ui.dp(this,87),-2));
                chart.addView(row,Ui.wide(this,8));
            }
            stats.addView(chart);
        }
        if(known<entries.size())c.addView(Ui.text(this,"I rifornimenti delle versioni precedenti non hanno una data: sono inclusi nel totale, non nelle statistiche mensili.",13,Ui.MUTED),Ui.wide(this,12));
        c.addView(Ui.label(this,"Rifornimenti registrati"),Ui.wide(this,8));
        android.widget.Button add=Ui.button(this,"Registra rifornimento",Ui.OUTLINED);Ui.icon(add,R.drawable.i_add);add.setOnClickListener(v->{String car=Garage.active(this);RefuelEditor.show(this,null,e->{boolean ok=Prefs.recordRefuel(this,car,e);if(ok)build();return ok;});});c.addView(add,Ui.wide(this,6));
        if(entries.isEmpty())c.addView(Ui.text(this,"Non hai ancora registrato rifornimenti. Usa il pulsante in Home.",14,Ui.MUTED),Ui.wide(this,8));
        SimpleDateFormat fmt=new SimpleDateFormat("dd MMM yyyy · HH:mm",Locale.ITALY);
        for(int i=entries.size()-1;i>=Math.max(0,entries.size()-shown);i--){
            final int index=i;History.Entry e=entries.get(i);LinearLayout row=Ui.row(this);row.setPadding(Ui.dp(this,12),Ui.dp(this,12),Ui.dp(this,12),Ui.dp(this,12));row.setBackgroundColor(Ui.SURFACE);
            LinearLayout left=Ui.column(this);
            left.addView(Ui.text(this,e.time>0?fmt.format(new Date(e.time)):"Data non disponibile",15,Ui.TEXT));
            left.addView(Ui.text(this,(e.fuel>=0?Fuel.NAMES[e.fuel]:"Carburante non registrato")+(History.validQuantity(e.quantity)?" · "+Fuel.n1(e.quantity)+(e.fuel==3?" kg":" L"):"")+(e.full?" · Pieno":""),13,Ui.MUTED),Ui.wide(this,3));
            if(!e.station.isEmpty())left.addView(Ui.text(this,e.station,13,Ui.MUTED),Ui.wide(this,3));
            row.addView(left,new LinearLayout.LayoutParams(0,-2,1));
            TextView price=Ui.text(this,Fuel.e2(e.euros)+" €",18,Ui.TEXT);price.setTypeface(Ui.medium());row.addView(price);
            row.setFocusable(true);Ui.clickable(row);row.setOnClickListener(v->showEntry(index,e));
            Ui.rule(c,0);c.addView(row,Ui.wide(this,0));
        }
        if(entries.size()>shown){android.widget.Button more=Ui.button(this,"Mostra altri",Ui.OUTLINED);more.setOnClickListener(new View.OnClickListener(){public void onClick(View v){shown+=30;build();}});c.addView(more,Ui.wide(this,8));}
        LinearLayout bottom=Ui.column(this);Ui.navigation(this,bottom,1);page.bottom.setVisibility(View.VISIBLE);page.bottom.addView(bottom,new LinearLayout.LayoutParams(-1,-2));
    }
}
