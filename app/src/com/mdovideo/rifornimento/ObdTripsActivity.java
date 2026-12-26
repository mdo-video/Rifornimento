package com.mdovideo.rifornimento;

import android.app.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.text.SimpleDateFormat;
import java.util.*;

public class ObdTripsActivity extends ThemedActivity {
    private static final Locale IT=Locale.ITALY;
    private static final String[] PERIODS={"Oggi","7 giorni","30 giorni","Anno","Tutti","Personalizzato"};
    private final Handler handler=new Handler(Looper.getMainLooper());
    private String vehicle;private int period=2,limit=60;private long customFrom,customTo;
    private TextView live;
    private boolean hadLive;
    private final Runnable tick=new Runnable(){public void run(){refreshLive();handler.postDelayed(this,5000L);}};
    @Override public void onCreate(Bundle b){
        super.onCreate(b);vehicle=Garage.active(this);
        if(b!=null){vehicle=b.getString("vehicle",vehicle);period=b.getInt("period",2);customFrom=b.getLong("from");customTo=b.getLong("to");}
    }
    @Override protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);b.putString("vehicle",vehicle);b.putInt("period",period);b.putLong("from",customFrom);b.putLong("to",customTo);}
    @Override public void onResume(){super.onResume();build();handler.removeCallbacks(tick);handler.postDelayed(tick,5000L);}
    @Override protected void onPause(){handler.removeCallbacks(tick);super.onPause();}
    private TripRecorder recorder(){return new TripRecorder(new File(getFilesDir(),"obd_trips/"+vehicle));}
    private static String number(double n,int decimals,String unit){return Double.isFinite(n)?String.format(IT,"%."+decimals+"f",n)+unit:"—";}
    private static String time(long ms){long m=Math.max(0,ms/60000);return m/60>0?m/60+" h "+m%60+" min":m+" min";}
    private static String date(long at,String pattern){return new SimpleDateFormat(pattern,IT).format(new Date(at));}
    private static Calendar midnight(){Calendar c=Calendar.getInstance();c.set(Calendar.HOUR_OF_DAY,0);c.set(Calendar.MINUTE,0);c.set(Calendar.SECOND,0);c.set(Calendar.MILLISECOND,0);return c;}
    private long since(){
        Calendar c=midnight();switch(period){case 0:return c.getTimeInMillis();case 1:c.add(Calendar.DAY_OF_YEAR,-6);return c.getTimeInMillis();case 2:c.add(Calendar.DAY_OF_YEAR,-29);return c.getTimeInMillis();case 3:c.set(Calendar.DAY_OF_YEAR,1);return c.getTimeInMillis();case 5:return customFrom;default:return 0;}
    }
    private long until(){return period==5?customTo:Long.MAX_VALUE;}
    private TripRecorder.Trip active(TripRecorder rec)throws IOException{
        rec.expire(System.currentTimeMillis());return rec.current();
    }
    private void refreshLive(){
        if(vehicle==null||live==null)return;
        try{
            TripRecorder.Trip t=active(recorder());
            if((t!=null)!=hadLive){build();return;}
            if(t!=null)live.setText(liveText(t));
        }catch(IOException ignored){}
    }
    private String liveText(TripRecorder.Trip t){
        return (t.gap?"Riconnessione in attesa":"Viaggio in corso")+"\n"+number(t.km,1," km")+"  ·  "+time(t.end-t.start)+"\n"+number(t.reportLitres(),2," L")+"  ·  "+number(t.reportAverage(),1," L/100 km")+"  ·  "+number(t.cost(),2," €")+"\n"+t.fuelLabel();
    }
    private void chooseCustom(){
        Calendar now=Calendar.getInstance();
        DatePickerDialog from=new DatePickerDialog(this,(view,y,m,d)->{
            Calendar start=midnight();start.set(y,m,d);long a=start.getTimeInMillis();
            DatePickerDialog to=new DatePickerDialog(this,(v,yy,mm,dd)->{
                Calendar end=midnight();end.set(yy,mm,dd);end.add(Calendar.DAY_OF_YEAR,1);
                if(end.getTimeInMillis()<=a){Toast.makeText(this,"Intervallo non valido",Toast.LENGTH_SHORT).show();return;}
                customFrom=a;customTo=end.getTimeInMillis();period=5;limit=60;build();
            },now.get(Calendar.YEAR),now.get(Calendar.MONTH),now.get(Calendar.DAY_OF_MONTH));
            to.setTitle("Data finale");to.getDatePicker().setMinDate(a);to.show();
        },now.get(Calendar.YEAR),now.get(Calendar.MONTH),now.get(Calendar.DAY_OF_MONTH));
        from.setTitle("Data iniziale");from.show();
    }
    private void choose(String title,String[] names,int selected,java.util.function.IntConsumer listener){
        new AlertDialog.Builder(this).setTitle(title).setSingleChoiceItems(names,selected,(d,w)->{d.dismiss();listener.accept(w);}).setNegativeButton("Annulla",null).show();
    }
    private void build(){
        List<String> ids=Garage.ids(this);if(!ids.contains(vehicle))vehicle=Garage.active(this);
        Ui.Page page=Ui.page(this,"Cronologia viaggi",true);
        LinearLayout filters=Ui.row(this);
        Button car=Ui.button(this,Garage.title(this,vehicle),Ui.TONAL);
        Button dates=Ui.button(this,PERIODS[period],Ui.OUTLINED);
        filters.addView(car,new LinearLayout.LayoutParams(0,-2,1.15f));
        LinearLayout.LayoutParams right=new LinearLayout.LayoutParams(0,-2,1);right.leftMargin=Ui.dp(this,8);filters.addView(dates,right);
        car.setOnClickListener(v->{String[] names=new String[ids.size()];for(int i=0;i<names.length;i++)names[i]=Garage.title(this,ids.get(i));choose("Veicolo",names,ids.indexOf(vehicle),i->{vehicle=ids.get(i);limit=60;build();});});
        dates.setOnClickListener(v->choose("Periodo",PERIODS,period,i->{if(i==5)chooseCustom();else{period=i;limit=60;build();}}));
        page.content.addView(filters);
        Button health=Ui.button(this,"Salute veicolo",Ui.TONAL);health.setOnClickListener(v->startActivity(new android.content.Intent(this,HealthActivity.class).putExtra("vehicle",vehicle)));page.content.addView(health,Ui.wide(this,8));
        if(period==5)page.content.addView(Ui.text(this,date(customFrom,"d MMM yyyy")+" – "+date(customTo-1,"d MMM yyyy"),13,Ui.MUTED),Ui.wide(this,6));
        live=null;hadLive=false;
        try{
            TripRecorder rec=recorder();TripRecorder.Trip open=active(rec);hadLive=open!=null;
            if(open!=null){
                LinearLayout card=Ui.hero(this);live=Ui.text(this,liveText(open),17,Ui.TEXT);
                card.addView(live);Button detail=Ui.button(this,"Apri viaggio",Ui.TONAL);
                detail.setOnClickListener(v->{TripRecorder.Trip t=rec.current();if(t!=null)detail(rec,t,true);else build();});
                card.addView(detail,Ui.wide(this,8));page.content.addView(card,Ui.wide(this,12));
            }
            List<TripRecorder.Trip> list=rec.history();long from=since(),to=until();list.removeIf(t->t.start<from||t.start>=to);
            list.sort((a,b)->Long.compare(b.start,a.start));
            if(list.isEmpty()){page.content.addView(Ui.text(this,"Nessun viaggio concluso nel periodo selezionato.",15,Ui.MUTED),Ui.wide(this,16));return;}
            summary(page.content,list);
            page.content.addView(Ui.label(this,"Viaggi"));
            for(int i=0;i<Math.min(limit,list.size());i++){
                TripRecorder.Trip t=list.get(i);LinearLayout card=Ui.card(this);
                card.addView(Ui.heading(this,date(t.start,"EEE d MMM yyyy · HH:mm")+" – "+date(t.end,"HH:mm"),16));
                card.addView(Ui.value(this,number(t.km,1," km"),false),Ui.wide(this,5));
                card.addView(Ui.text(this,time(t.end-t.start)+"  ·  "+number(t.reportAverage(),1," L/100 km")+"  ·  "+number(t.cost(),2," €"),14,Ui.TEXT),Ui.wide(this,6));
                card.addView(Ui.text(this,t.fuelLabel()+(t.distancePartial?" · distanza parziale":""),12,Ui.MUTED),Ui.wide(this,4));
                Ui.clickable(card);card.setOnClickListener(v->detail(rec,t,false));
                page.content.addView(card,Ui.wide(this,8));
            }
            if(limit<list.size()){Button more=Ui.button(this,"Mostra altri viaggi",Ui.TONAL);more.setOnClickListener(v->{limit+=60;build();});page.content.addView(more,Ui.wide(this,8));}
        }catch(IOException e){page.content.addView(Ui.text(this,"Impossibile leggere lo storico.",15,Ui.MUTED));}
    }
    private void metric(LinearLayout parent,String name,String value){
        LinearLayout cell=Ui.column(this);cell.addView(Ui.text(this,name,13,Ui.MUTED));cell.addView(Ui.value(this,value,false),Ui.wide(this,5));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.rightMargin=Ui.dp(this,6);parent.addView(cell,lp);
    }
    private void pair(LinearLayout parent,String a,String av,String b,String bv){LinearLayout row=Ui.row(this);row.setGravity(Gravity.TOP);metric(row,a,av);metric(row,b,bv);parent.addView(row,Ui.wide(this,12));}
    private void summary(LinearLayout parent,List<TripRecorder.Trip> list){
        double km=0,litres=0,cost=0,fuelKm=0;int known=0,priced=0;boolean estimated=false,partial=false;long duration=0;
        TreeMap<Long,double[]> groups=new TreeMap<>();
        boolean monthly=period==3||period==4||period==5&&customTo-customFrom>93L*86400000;
        for(TripRecorder.Trip t:list){
            km+=t.km;duration+=Math.max(0,t.end-t.start);partial|=t.distancePartial;
            Calendar key=Calendar.getInstance();key.setTimeInMillis(t.start);key.set(Calendar.HOUR_OF_DAY,0);key.set(Calendar.MINUTE,0);key.set(Calendar.SECOND,0);key.set(Calendar.MILLISECOND,0);if(monthly)key.set(Calendar.DAY_OF_MONTH,1);
            double[] g=groups.computeIfAbsent(key.getTimeInMillis(),x->new double[]{0,0,0,0,0,0});
            g[0]+=t.km;g[3]++;
            double l=t.reportLitres(),c=t.cost();
            if(Double.isFinite(l)){litres+=l;fuelKm+=t.km;known++;g[1]+=l;g[4]++;estimated|=t.estimated()||t.referenceOnly();}
            if(Double.isFinite(c)){cost+=c;priced++;g[2]+=c;g[5]++;}
        }
        LinearLayout card=Ui.hero(this);card.addView(Ui.heading(this,"Riepilogo",18));
        pair(card,"Distanza",number(km,1," km"),"Viaggi",String.valueOf(list.size()));
        pair(card,"Carburante "+(known<list.size()?"(parziale)":""),number(known>0?litres:Double.NaN,2," L"),"Spesa "+(priced<list.size()?"(parziale)":""),number(priced>0?cost:Double.NaN,2," €"));
        pair(card,"Media "+(known<list.size()?"(viaggi noti)":""),number(fuelKm>0?100*litres/fuelKm:Double.NaN,1," L/100 km"),"Durata",time(duration));
        if(estimated||partial||known<list.size()||priced<list.size())card.addView(Ui.text(this,(estimated?"Include stime. ":"")+(partial?"Distanze parziali. ":"")+"Consumi noti: "+known+"/"+list.size()+" · costi noti: "+priced+"/"+list.size(),12,Ui.MUTED),Ui.wide(this,10));
        parent.addView(card,Ui.wide(this,12));
        long[] times=new long[groups.size()];double[][] values=new double[3][groups.size()];int i=0;
        for(Map.Entry<Long,double[]> e:groups.entrySet()){times[i]=e.getKey();double[] g=e.getValue();values[0][i]=g[0];values[1][i]=g[3]==g[4]?g[1]:Double.NaN;values[2][i]=g[3]==g[5]?g[2]:Double.NaN;i++;}
        addGraph(parent,monthly?"Distanza per mese":"Distanza per giorno",times,values[0],"km",true);
        addGraph(parent,monthly?"Carburante per mese":"Carburante per giorno",times,values[1],"L",true);
        addGraph(parent,monthly?"Spesa per mese":"Spesa per giorno",times,values[2],"€",true);
    }
    private void detail(TripRecorder rec,TripRecorder.Trip t,boolean running){
        ScrollView scroll=new ScrollView(this);LinearLayout body=Ui.column(this);int pad=Ui.dp(this,16);body.setPadding(pad,pad,pad,pad);scroll.addView(body);
        LinearLayout card=Ui.hero(this);
        card.addView(Ui.heading(this,date(t.start,"d MMM yyyy · HH:mm")+" – "+date(t.end,"HH:mm"),16));
        pair(card,"Distanza",number(t.km,2," km"),"Durata",time(t.end-t.start));
        pair(card,"Consumo medio",number(t.reportAverage(),1," L/100 km"),"Percorrenza",number(t.reportAverage()>0?100/t.reportAverage():Double.NaN,1," km/L"));
        pair(card,"Carburante",number(t.reportLitres(),2," L"),"Costo stimato",number(t.cost(),2," €"));
        pair(card,"Velocità in marcia",number(t.averageSpeed(),1," km/h"),"Velocità max",number(t.maxKmh>=0?t.maxKmh:Double.NaN,0," km/h"));
        pair(card,"Giri medi",number(t.rpmMs>0?t.rpmSum/t.rpmMs:Double.NaN,0," rpm"),"Giri max",number(t.maxRpm>=0?t.maxRpm:Double.NaN,0," rpm"));
        card.addView(Ui.text(this,t.fuelLabel()+(t.distancePartial?" · dati di distanza incompleti":""),13,Ui.MUTED),Ui.wide(this,8));
        if(t.referenceUsed||t.referenceOnly())card.addView(Ui.text(this,"La stima da distanza non misura il carburante nelle soste.",12,Ui.MUTED),Ui.wide(this,4));
        if(t.price>0)card.addView(Ui.text(this,"Prezzo di riferimento: "+number(t.price,3," €/L"),12,Ui.MUTED),Ui.wide(this,4));
        body.addView(card);
        LinearLayout split=Ui.card(this);split.addView(Ui.heading(this,"Tempo registrato",16));pair(split,"In marcia",time(t.drivingMs),"Al minimo",time(t.idleMs));
        if(t.drivingMs+t.idleMs>0){ProgressBar bar=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);bar.setMax(1000);bar.setProgress((int)(1000d*t.drivingMs/(t.drivingMs+t.idleMs)));bar.setProgressTintList(android.content.res.ColorStateList.valueOf(Ui.ACCENT));split.addView(bar,Ui.wide(this,8));}
        body.addView(split,Ui.wide(this,10));
        try{
            List<TripRecorder.Sample> samples=rec.samples(t);
            if(samples.isEmpty())body.addView(Ui.text(this,"Nessun campione temporale per questo viaggio.",14,Ui.MUTED),Ui.wide(this,12));
            else{
                long[] at=new long[samples.size()];int[] sources=new int[samples.size()];double[][] v=new double[6][samples.size()];
                for(int i=0;i<samples.size();i++){TripRecorder.Sample s=samples.get(i);at[i]=s.at;sources[i]=s.source;v[0][i]=s.speed;v[1][i]=s.speed>=5&&Double.isFinite(s.rate)?100*s.rate/s.speed:Double.NaN;v[2][i]=s.rate;v[3][i]=s.rpm;v[4][i]=s.temp;v[5][i]=s.litres;}
                addGraph(body,"Velocità",at,v[0],"km/h",false);
                addGraph(body,"Consumo istantaneo (in marcia)",at,v[1],"L/100 km",false,sources);
                addGraph(body,"Portata carburante",at,v[2],"L/h",false,sources);
                addGraph(body,"Giri motore",at,v[3],"rpm",false);
                addGraph(body,"Temperatura refrigerante",at,v[4],"°C",false);
                addGraph(body,"Carburante cumulativo registrato",at,v[5],"L",false);
                if(t.estimated()||t.referenceOnly())body.addView(Ui.text(this,"I grafici carburante possono contenere stime; la curva cumulativa mostra solo gli intervalli registrati.",12,Ui.MUTED),Ui.wide(this,8));
            }
        }catch(IOException e){body.addView(Ui.text(this,"Campioni non leggibili.",14,Ui.MUTED));}
        AlertDialog.Builder dialog=new AlertDialog.Builder(this).setTitle(running?"Viaggio in corso":"Dettaglio viaggio").setView(scroll).setPositiveButton("Chiudi",null);
        if(!running)dialog.setNeutralButton("Elimina",(d,w)->new AlertDialog.Builder(this).setTitle("Eliminare il viaggio?").setNegativeButton("Annulla",null).setPositiveButton("Elimina",(dd,ww)->{try{rec.delete(t.start);build();}catch(IOException e){Toast.makeText(this,"Eliminazione non riuscita",Toast.LENGTH_LONG).show();}}).show());
        dialog.show();
    }
    private void addGraph(LinearLayout parent,String label,long[] at,double[] values,String unit,boolean bars){
        addGraph(parent,label,at,values,unit,bars,null);
    }
    private void addGraph(LinearLayout parent,String label,long[] at,double[] values,String unit,boolean bars,int[] sources){
        boolean has=false;for(double v:values)if(Double.isFinite(v)){has=true;break;}if(!has)return;
        LinearLayout card=Ui.card(this);card.addView(Ui.heading(this,label,16));TextView cursor=Ui.text(this,"Tocca il grafico per leggere il valore",12,Ui.MUTED);
        ObdTripChart chart=new ObdTripChart(this,at,values,unit,cursor,bars);chart.setSources(sources);
        if(sources!=null)card.addView(Ui.text(this,"Colore primario: centralina · Ambra: stima",12,Ui.MUTED),Ui.wide(this,4));
        card.addView(chart,new LinearLayout.LayoutParams(-1,Ui.dp(this,156)));card.addView(cursor,Ui.wide(this,4));parent.addView(card,Ui.wide(this,10));
    }
}
