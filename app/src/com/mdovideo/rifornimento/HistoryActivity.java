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
    private static final int EXPORT_HISTORY=701;
    private String pendingCsv;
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
    private void exportHistory(List<History.Entry> entries){
        pendingCsv=History.csv(entries,Prefs.carModel(this)+" · "+Prefs.carDetails(this));
        android.content.Intent intent=new android.content.Intent(android.content.Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(android.content.Intent.CATEGORY_OPENABLE);intent.setType("text/csv");
        intent.putExtra(android.content.Intent.EXTRA_TITLE,"Rifornimenti-"+new SimpleDateFormat("yyyy-MM-dd",Locale.ITALY).format(new Date())+".csv");
        try{startActivityForResult(intent,EXPORT_HISTORY);}catch(Exception ex){pendingCsv=null;android.widget.Toast.makeText(this,"Selettore file non disponibile",android.widget.Toast.LENGTH_LONG).show();}
    }
    @Override protected void onActivityResult(int request,int result,android.content.Intent data){
        super.onActivityResult(request,result,data);
        if(request!=EXPORT_HISTORY)return;
        final String csv=pendingCsv;pendingCsv=null;
        if(result!=RESULT_OK||data==null||data.getData()==null)return;
        if(csv==null){android.widget.Toast.makeText(this,"Riapri lo Storico e ripeti l'esportazione",android.widget.Toast.LENGTH_LONG).show();return;}
        final android.net.Uri uri=data.getData();
        new Thread(()->{
            boolean ok=false;
            try(java.io.OutputStream out=getContentResolver().openOutputStream(uri,"wt")){if(out!=null){out.write(csv.getBytes(java.nio.charset.StandardCharsets.UTF_8));out.flush();ok=true;}}
            catch(Exception ignored){}
            final boolean saved=ok;runOnUiThread(()->{if(!isFinishing()&&!isDestroyed())android.widget.Toast.makeText(this,saved?"Registro CSV esportato":"Esportazione non riuscita",android.widget.Toast.LENGTH_LONG).show();});
        },"history-csv").start();
    }
    private void consumptionCard(LinearLayout parent,List<History.Entry> entries){
        LinearLayout card=Ui.hero(this);card.addView(Ui.text(this,"Consumo reale",14,Ui.MUTED));
        int[] fuels=Prefs.supportedFuels(this);final boolean dual=fuels.length>1;
        if(dual)card.addView(Ui.text(this,"Ogni alimentazione è calcolata separatamente. Indica i km effettivi con quel carburante tra due pieni, se li conosci.",13,Ui.MUTED),Ui.wide(this,4));
        for(int i=0;i<fuels.length;i++){
            final int fuel=fuels[i];
            if(i>0)Ui.rule(card,12);
            if(dual)card.addView(Ui.heading(this,Fuel.NAMES[fuel],16),Ui.wide(this,8));
            History.Consumption measured=dual?History.measuredDual(entries,fuel):History.measured(entries,fuel);
            if(measured.intervals==0){
                card.addView(Ui.heading(this,"Dati insufficienti",16));
                card.addView(Ui.text(this,dual?"Servono due pieni con contachilometri, quantità e km percorsi con questo carburante sul secondo pieno.":"Registra due pieni con contachilometri, almeno 100 km tra loro, e quantità dei rifornimenti intermedi.",12,Ui.MUTED),Ui.wide(this,5));
                continue;
            }
            card.addView(Ui.value(this,Fuel.n1(measured.average())+" "+(fuel==3?"kg":"L")+"/100 km",true));
            card.addView(Ui.text(this,measured.intervals+" intervalli completi · "+measured.km+" km",13,Ui.MUTED),Ui.wide(this,4));
            card.addView(Ui.text(this,"Costo carburante: "+String.format(Locale.ITALY,"%.3f",measured.costPerKm())+" €/km",14,Ui.TEXT),Ui.wide(this,4));
            final String id=Garage.active(this),model=Prefs.carModel(this),details=Prefs.carDetails(this);
            android.widget.Button apply=Ui.button(this,dual?"Usa per "+Fuel.NAMES[fuel]:"Usa consumo nei calcoli",Ui.TEXT_ONLY);
            apply.setOnClickListener(v->new android.app.AlertDialog.Builder(this).setTitle("Usare il consumo misurato?").setMessage(Fuel.NAMES[fuel]+" · valore attuale: "+Fuel.n1(Prefs.consumptionFor(this,fuel))+" · nuovo: "+Fuel.n1(measured.average())+" per 100 km. Conferma che non mancano rifornimenti e che i chilometri"+(dual?" riguardano solo questo carburante.":" riguardano questa auto.")+" L'autonomia manuale resta invariata.").setNegativeButton("Annulla",null).setPositiveButton("Applica",(d,n)->{
                if(!Prefs.applyMeasured(this,id,model,details,fuel,measured,dual)){android.widget.Toast.makeText(this,"Dati cambiati: ricontrolla la stima",android.widget.Toast.LENGTH_LONG).show();build();return;}
                FuelWidgets.redraw(this);build();
            }).show());card.addView(apply,Ui.wide(this,8));
        }
        parent.addView(card,Ui.wide(this,8));
    }
    private LinearLayout monthChart(List<History.Entry> entries,long now){
        LinearLayout card=Ui.card(this);card.addView(Ui.text(this,"Spesa negli ultimi sei mesi",14,Ui.MUTED));
        double[] values=new double[6];double max=1;for(int i=0;i<6;i++){values[i]=History.month(entries,now,i-5);max=Math.max(max,values[i]);}
        LinearLayout bars=Ui.row(this);bars.setGravity(android.view.Gravity.BOTTOM);
        for(int i=0;i<6;i++){LinearLayout cell=Ui.column(this);cell.setGravity(android.view.Gravity.BOTTOM|android.view.Gravity.CENTER_HORIZONTAL);
            View bar=new View(this);bar.setBackground(Ui.shape(this,i==5?Ui.ACCENT:Ui.CONTAINER_HIGHEST,6));int h=values[i]>0?Math.max(3,(int)Math.round(76*values[i]/max)):2;
            LinearLayout.LayoutParams bp=new LinearLayout.LayoutParams(-1,Ui.dp(this,h));bp.setMargins(Ui.dp(this,4),0,Ui.dp(this,4),0);cell.addView(bar,bp);
            Calendar d=Calendar.getInstance();d.setTimeInMillis(now);d.add(Calendar.MONTH,i-5);
            cell.addView(Ui.text(this,new SimpleDateFormat("MMM",Locale.ITALY).format(d.getTime()),10,Ui.MUTED),Ui.wide(this,3));
            cell.setContentDescription(new SimpleDateFormat("MMMM",Locale.ITALY).format(d.getTime())+" "+Fuel.e2(values[i])+" euro");bars.addView(cell,new LinearLayout.LayoutParams(0,Ui.dp(this,96),1));}
        card.addView(bars,Ui.wide(this,10));return card;
    }
    private void build(){
        if(getIntent().getBooleanExtra("open_statistics",false)){statisticsExpanded=true;getIntent().removeExtra("open_statistics");}
        Ui.Page page=Ui.page(this,"Rifornimenti",false);
        LinearLayout[] panes=Ui.split(page.content,.43f);
        LinearLayout c=panes[0],records=panes[1];
        c.addView(Ui.text(this,Ui.shortVehicle(Prefs.carModel(this)),13,Ui.MUTED),Ui.wide(this,6));
        List<History.Entry> entries=Prefs.history(this);
        long now=System.currentTimeMillis();
        double month=History.month(entries,now,0);
        int known=0;for(History.Entry e:entries)if(e.time>0)known++;
        LinearLayout metrics=Ui.hero(this);metrics.addView(Ui.text(this,"Spesa questo mese",14,Ui.MUTED));metrics.addView(Ui.value(this,Fuel.e2(month)+" €",true),Ui.wide(this,6));metrics.addView(Ui.text(this,known==0?"Nessuna data disponibile":"Importi con data",13,Ui.MUTED));Ui.rule(metrics,14);
        LinearLayout summary=Ui.row(this);LinearLayout total=Ui.column(this);total.addView(Ui.heading(this,Fuel.e2(History.sum(entries))+" €",22));total.addView(Ui.text(this,"Totale registrato",12,Ui.MUTED));summary.addView(total,new LinearLayout.LayoutParams(0,-2,1));LinearLayout count=Ui.column(this);count.addView(Ui.heading(this,String.valueOf(entries.size()),22));count.addView(Ui.text(this,"Rifornimenti",12,Ui.MUTED));summary.addView(count,new LinearLayout.LayoutParams(0,-2,1));metrics.addView(summary,Ui.wide(this,10));
        android.widget.Button add=Ui.button(this,"Registra rifornimento",Ui.FILLED);Ui.icon(add,R.drawable.i_add);add.setOnClickListener(v->{String car=Garage.active(this);RefuelEditor.show(this,null,e->{boolean ok=Prefs.recordRefuel(this,car,e);if(ok)build();return ok;});});
        consumptionCard(c,entries);
        c.addView(monthChart(entries,now),Ui.wide(this,12));
        if(!entries.isEmpty()){android.widget.Button export=Ui.button(this,"Esporta registro CSV",Ui.TEXT_ONLY);Ui.icon(export,R.drawable.i_download);export.setOnClickListener(v->exportHistory(entries));c.addView(export,Ui.wide(this,8));}
        final LinearLayout stats=Ui.column(this);stats.setVisibility(statisticsExpanded?View.VISIBLE:View.GONE);
        final android.widget.Button details=Ui.button(this,statisticsExpanded?"Nascondi statistiche":"Mostra statistiche",Ui.TEXT_ONLY);c.addView(details,Ui.wide(this,6));c.addView(stats);
        details.setOnClickListener(new View.OnClickListener(){public void onClick(View v){statisticsExpanded=!statisticsExpanded;stats.setVisibility(statisticsExpanded?View.VISIBLE:View.GONE);details.setText(statisticsExpanded?"Nascondi statistiche":"Mostra statistiche");}});
        stats.addView(metrics,Ui.wide(this,8));stats.addView(metric("Budget di riferimento",Fuel.e2(Prefs.budget(this))+" €",Prefs.budgetSource(this)),Ui.wide(this,8));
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
        records.addView(Ui.label(this,"Rifornimenti registrati"),Ui.wide(this,8));

        LinearLayout list=Ui.card(this);records.addView(list,Ui.wide(this,8));
        if(entries.isEmpty())list.addView(Ui.text(this,"Nessun rifornimento registrato.",14,Ui.MUTED),Ui.wide(this,8));
        SimpleDateFormat fmt=new SimpleDateFormat("dd MMM yyyy · HH:mm",Locale.ITALY);
        for(int i=entries.size()-1;i>=Math.max(0,entries.size()-shown);i--){
            final int index=i;History.Entry e=entries.get(i);LinearLayout row=Ui.row(this);row.setPadding(Ui.dp(this,12),Ui.dp(this,12),Ui.dp(this,12),Ui.dp(this,12));
            LinearLayout left=Ui.column(this);
            left.addView(Ui.heading(this,e.station.isEmpty()?"Distributore non registrato":e.station,15));
            left.addView(Ui.text(this,e.time>0?fmt.format(new Date(e.time)):"Data non disponibile",12,Ui.MUTED));
            left.addView(Ui.text(this,(e.fuel>=0?Fuel.NAMES[e.fuel]:"Carburante non registrato")+(History.validQuantity(e.quantity)?" · "+Fuel.n1(e.quantity)+(e.fuel==3?" kg":" L"):"")+(e.full?" · Pieno":""),13,Ui.MUTED),Ui.wide(this,3));
            if(e.fuelKm>=0)left.addView(Ui.text(this,e.fuelKm+" km con questo carburante dal pieno precedente",12,Ui.MUTED),Ui.wide(this,3));

            row.addView(left,new LinearLayout.LayoutParams(0,-2,1));
            TextView price=Ui.text(this,Fuel.e2(e.euros)+" €",18,Ui.TEXT);price.setTypeface(Ui.medium());row.addView(price);
            row.setFocusable(true);Ui.clickable(row);row.setOnClickListener(v->showEntry(index,e));
            if(i<entries.size()-1)Ui.rule(list,0);list.addView(row);
        }
        if(entries.size()>shown){android.widget.Button more=Ui.button(this,"Mostra altri",Ui.OUTLINED);more.setOnClickListener(new View.OnClickListener(){public void onClick(View v){shown+=30;build();}});records.addView(more,Ui.wide(this,8));}
        records.addView(add,Ui.wide(this,12));page.setNavigation(1);
    }
}
