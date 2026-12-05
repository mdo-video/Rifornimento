package com.mdovideo.rifornimento;
import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.location.*;
import android.net.Uri;
import android.os.*;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.io.*;

public class TripActivity extends Activity {
    private final Handler ui=new Handler(Looper.getMainLooper());
    private EditText origin,destination,amount;
    private Button roundButton,fullButton,calculate;
    private TextView status;
    private LinearLayout results;
    private boolean round,full,busy;
    private int generation;
    private Thread worker;
    private LocationManager lm;
    private LocationListener listener;
    private TripRouting.Place start,end;
    private static final String ATTRIBUTION="Percorsi: "+TripRouting.CREDIT;
    @Override public void onCreate(Bundle state){super.onCreate(state);build();}
    private android.content.SharedPreferences config(){return getSharedPreferences("trip_private",MODE_PRIVATE);}
    private long lastPlan;
    private void build(){
        Ui.Page page=Ui.page(this,"Viaggio",false);
        LinearLayout c=page.content;
        origin=new EditText(this);origin.setSingleLine(true);origin.setHint("Posizione attuale");c.addView(Ui.field(this,"Partenza (facoltativa)",origin,null),Ui.wide(this,4));
        destination=new EditText(this);destination.setSingleLine(true);destination.setHint("Es. Montesilvano, PE");c.addView(Ui.field(this,"Destinazione",destination,null),Ui.wide(this,8));
        LinearLayout modes=Ui.row(this);
        roundButton=Ui.button(this,"Solo andata",Ui.TONAL);fullButton=Ui.button(this,"Importo €",Ui.OUTLINED);
        modes.addView(roundButton,new LinearLayout.LayoutParams(0,-2,1));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.leftMargin=Ui.dp(this,6);modes.addView(fullButton,lp);c.addView(modes,Ui.wide(this,8));
        amount=new EditText(this);amount.setSingleLine(true);amount.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL);amount.setText(Fuel.e2(Prefs.budget(this)));
        final LinearLayout amountBox=Ui.field(this,"Budget (€)",amount,null);c.addView(amountBox,Ui.wide(this,6));
        roundButton.setOnClickListener(new View.OnClickListener(){public void onClick(View w){if(!busy){round=!round;roundButton.setText(round?"Andata e ritorno":"Solo andata");}}});
        fullButton.setOnClickListener(new View.OnClickListener(){public void onClick(View w){if(!busy){full=!full;fullButton.setText(full?"Pieno":"Importo €");amountBox.setVisibility(full?View.GONE:View.VISIBLE);}}});
        int fuel=Prefs.fuel(this),level=Prefs.fillLevel(this),rangeKm=Prefs.rangeKm(this);double cap=Prefs.tankCapacity(this);
        String vehicle=Prefs.carModel(this).isEmpty()?"Veicolo non configurato":Prefs.carModel(this);
        c.addView(Ui.text(this,vehicle+" · "+Fuel.NAMES[fuel]+" · "+Fuel.n1(Prefs.consumption(this))+(fuel==3?" kg/100 km":" L/100 km")+(level>=0?" · "+level+"%":"")+(rangeKm>=0?" · "+(Prefs.manualRange(this)>=0?"":"≈ ")+rangeKm+" km":" · autonomia non verificabile"),12,Ui.MUTED),Ui.wide(this,8));
        calculate=Ui.button(this,"Calcola convenienza",Ui.FILLED);Ui.icon(calculate,R.drawable.i_route);c.addView(calculate,Ui.wide(this,8));
        status=Ui.text(this,"Confronta il rifornimento prima, durante e alla fine del viaggio.",13,Ui.MUTED);c.addView(status,Ui.wide(this,8));
        results=Ui.column(this);c.addView(results,Ui.wide(this,4));
        c.addView(Ui.text(this,ATTRIBUTION+" · Servizio online beta",11,Ui.MUTED),Ui.wide(this,12));
        TextView fix=Ui.text(this,"Correggi la mappa · Informazioni sul servizio",12,Ui.ACCENT);fix.setMinHeight(Ui.dp(this,44));fix.setGravity(Gravity.CENTER_VERTICAL);fix.setOnClickListener(new View.OnClickListener(){public void onClick(View w){try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://www.openstreetmap.org/")));}catch(Exception ignored){}}});c.addView(fix);
        calculate.setOnClickListener(new View.OnClickListener(){public void onClick(View w){if(busy){cancel();return;}begin();}});
        LinearLayout nav=Ui.column(this);Ui.navigation(this,nav,3);page.bottom.setVisibility(View.VISIBLE);page.bottom.addView(nav,new LinearLayout.LayoutParams(-1,-2));
    }
    private void setBusy(boolean b){busy=b;calculate.setText(b?"Annulla calcolo":"Calcola convenienza");origin.setEnabled(!b);destination.setEnabled(!b);amount.setEnabled(!b);roundButton.setEnabled(!b);fullButton.setEnabled(!b);}
    private void cancel(){generation++;if(worker!=null)worker.interrupt();stopLocation();setBusy(false);status.setText("Calcolo annullato.");}
    private void fail(int token,String message){if(token!=generation||isDestroyed())return;stopLocation();setBusy(false);status.setText(message);}
    private void begin(){
        String dest=destination.getText().toString().trim(),from=origin.getText().toString().trim();
        if(dest.isEmpty()){destination.setError("Inserisci la destinazione");return;}
        double budget=0;try{budget=Double.parseDouble(amount.getText().toString().trim().replace(',','.'));}catch(Exception ignored){}
        if(!full&&!(budget>0&&budget<=500)){amount.setError("Importo non valido");return;}
        if(full&&(Prefs.tankCapacity(this)<=0||Prefs.fillLevel(this)<0)){status.setText("Per il pieno imposta capacità e livello del serbatoio dalla Home.");return;}
        if(!config().getBoolean("routing_beta_consent",false)){
            Ui.choiceSheet(this,"Calcolo del viaggio","Per calcolare il percorso, gli indirizzi vengono cercati tramite il servizio Android e le coordinate vengono inviate a OSRM / FOSSGIS. Il servizio pubblico può registrare le richieste. Nessun account o chiave.",
                new String[]{"Continua","Non ora"},null,new int[]{R.drawable.i_route,0},-1,new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int n){if(n==0){config().edit().putBoolean("routing_beta_consent",true).apply();begin();}}});return;
        }
        long now=System.currentTimeMillis();
        if(now-lastPlan<30000){status.setText("Hai appena avviato un calcolo. Riprova tra poco.");return;}
        String day=new java.text.SimpleDateFormat("yyyy-MM-dd",Locale.ITALY).format(new Date(now));
        int count=day.equals(config().getString("beta_day",""))?config().getInt("beta_count",0):0;
        if(count>=10){status.setText("Limite giornaliero della beta raggiunto. Puoi usare Google Maps per il viaggio.");return;}
        lastPlan=now;config().edit().putString("beta_day",day).putInt("beta_count",count+1).apply();
        results.removeAllViews();setBusy(true);final int token=++generation;final String target=dest;final double euros=budget;
        if(!from.isEmpty()){resolve(token,from,"Scegli partenza",new PlaceCallback(){public void picked(TripRouting.Place p){start=p;resolveDestination(token,target,euros);}});}
        else locate(token,target,euros);
    }
    private interface PlaceCallback{void picked(TripRouting.Place p);}
    private void resolve(final int token,final String query,final String title,final PlaceCallback callback){
        status.setText("Cerco "+query+"…");final TripRouting api=new TripRouting(this);
        worker=new Thread(new Runnable(){public void run(){
            try{final List<TripRouting.Place> places=api.search(query);ui.post(new Runnable(){public void run(){
                if(token!=generation||isDestroyed())return;if(places.isEmpty()){fail(token,"Indirizzo non trovato. Specifica comune e provincia oppure inserisci le coordinate.");return;}
                String[] labels=new String[places.size()];for(int i=0;i<labels.length;i++)labels[i]=places.get(i).label;
                final boolean[] picked={false};
                final Dialog sheet=Ui.choiceSheet(TripActivity.this,title,null,labels,null,null,-1,new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int n){picked[0]=true;callback.picked(places.get(n));}});
                // Selection dismisses before the callback; a short posted check detects cancellation.
                sheet.setOnDismissListener(new DialogInterface.OnDismissListener(){public void onDismiss(DialogInterface d){ui.post(new Runnable(){public void run(){if(token==generation&&busy&&!picked[0])fail(token,"Ricerca annullata.");}});}});
            }});}catch(final Exception e){ui.post(new Runnable(){public void run(){fail(token,"Ricerca indirizzo non riuscita. "+safe(e));}});}
        }});worker.start();
    }
    private void resolveDestination(final int token,String target,final double euros){resolve(token,target,"Scegli destinazione",new PlaceCallback(){public void picked(TripRouting.Place p){end=p;plan(token,euros);}});}
    private void locate(final int token,final String target,final double euros){
        if(checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)!=PackageManager.PERMISSION_GRANTED&&checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION)!=PackageManager.PERMISSION_GRANTED){setBusy(false);status.setText("Consenti la posizione oppure scrivi la partenza.");requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION},71);return;}
        lm=(LocationManager)getSystemService(LOCATION_SERVICE);Location best=null;
        if(lm!=null)for(String provider:new String[]{LocationManager.GPS_PROVIDER,LocationManager.NETWORK_PROVIDER})try{Location l=lm.getLastKnownLocation(provider);if(l!=null&&(best==null||l.getTime()>best.getTime()))best=l;}catch(Exception ignored){}
        if(best!=null&&System.currentTimeMillis()-best.getTime()<120000){located(token,best.getLatitude(),best.getLongitude(),target,euros);return;}
        Intent in=getIntent();if(in.hasExtra("tripLat")&&System.currentTimeMillis()-in.getLongExtra("tripFixTime",0)<120000){located(token,in.getDoubleExtra("tripLat",0),in.getDoubleExtra("tripLng",0),target,euros);return;}
        status.setText("Cerco la posizione…");
        listener=new LocationListener(){public void onLocationChanged(Location l){if(token==generation&&listener!=null){stopLocation();located(token,l.getLatitude(),l.getLongitude(),target,euros);}}public void onStatusChanged(String p,int s,Bundle b){}public void onProviderEnabled(String p){}public void onProviderDisabled(String p){}};
        boolean started=false;if(lm!=null)for(String provider:new String[]{LocationManager.GPS_PROVIDER,LocationManager.NETWORK_PROVIDER})try{if(lm.isProviderEnabled(provider)){lm.requestLocationUpdates(provider,0,0,listener,Looper.getMainLooper());started=true;}}catch(Exception ignored){}
        if(!started){fail(token,"Posizione non disponibile. Inserisci un indirizzo di partenza.");return;}
        ui.postDelayed(new Runnable(){public void run(){if(token==generation&&listener!=null)fail(token,"Posizione non disponibile. Inserisci un indirizzo di partenza.");}},20000);
    }
    private void stopLocation(){if(listener!=null&&lm!=null)try{lm.removeUpdates(listener);}catch(Exception ignored){}listener=null;}
    private void located(int token,double lat,double lng,String target,double euros){start=new TripRouting.Place("Posizione attuale",lat,lng);resolveDestination(token,target,euros);}
    private static String safe(Exception e){String msg=e.getMessage();return e instanceof IOException&&msg!=null&&(msg.startsWith("Limite richieste")||msg.startsWith("Servizio percorso")||msg.startsWith("Percorso non")||msg.startsWith("Ricerca indirizzi Android"))?msg:"Verifica la connessione. Il servizio di percorso potrebbe essere temporaneamente non disponibile.";}
    private void progress(final int token,final String text){ui.post(new Runnable(){public void run(){if(token==generation&&!isDestroyed())status.setText(text);}});}
    private void plan(final int token,final double euros){
        final TripRouting.Place a=start,b=end;final boolean rtn=round,fill=full;final int fuel=Prefs.fuel(this),mode=Prefs.mode(this),level=Prefs.fillLevel(this);
        final double consumption=Prefs.consumption(this),capacity=Prefs.tankCapacity(this);final int manualRange=Prefs.manualRange(this);
        final TripRouting api=new TripRouting(this);final File dir=getFilesDir();status.setText("Calcolo il percorso stradale…");
        worker=new Thread(new Runnable(){public void run(){
            try{
                if(!Fuel.hasCache(dir)||Fuel.cacheDue(dir,System.currentTimeMillis()))Fuel.refreshCache(dir,false);
                final TripLogic.Route out=api.route(a.point,b.point),back=rtn?api.route(b.point,a.point):null;
                if(out.km+(back==null?0:back.km)>1200)throw new IOException("Percorso non valido: massimo 1200 km complessivi.");
                final TripLogic.Corridor co=new TripLogic.Corridor(out),cb=back==null?null:new TripLogic.Corridor(back);
                progress(token,"Cerco distributori lungo il percorso…");
                Fuel.Dataset d=Fuel.parseFiltered(new File(dir,"anagrafica.csv"),new File(dir,"prezzi.csv"),a.point.lat,a.point.lng,new Fuel.StationFilter(){public boolean accept(double lat,double lng){return co.project(lat,lng).distance<=TripLogic.CORRIDOR||(cb!=null&&cb.project(lat,lng).distance<=TripLogic.CORRIDOR);}});
                if(Prefs.livePrices(TripActivity.this))LivePrices.overlay(d,dir,a.point.lat,a.point.lng);
                double sum=0;int n=0;for(Fuel.Station s:d.stations){double p=s.priceFor(fuel,mode);if(p>0){sum+=p;n++;}}
                if(n==0){ui.post(new Runnable(){public void run(){fail(token,"Nessun prezzo disponibile lungo il percorso.");}});return;}
                final double reference=sum/n,target=fill?Fuel.spaceRemaining(capacity,level):euros/reference;
                List<TripLogic.Candidate> candidates=TripLogic.shortlist(d,co,cb,fuel,mode,fill?Math.max(target,5):target,consumption,reference);
                final List<TripLogic.Result> found=new ArrayList<TripLogic.Result>();int checked=0,failed=0;
                for(TripLogic.Candidate c:candidates){
                    if(Thread.currentThread().isInterrupted())return;
                    progress(token,"Verifico deviazioni "+(++checked)+"/"+candidates.size()+"…");
                    TripLogic.Point station=new TripLogic.Point(c.station.lat,c.station.lng);
                    try{
                        TripLogic.Route via=c.leg==0?api.route(a.point,station,b.point):api.route(b.point,station,a.point);
                        TripLogic.Result result=TripLogic.evaluate(c,out,back,via,fuel,mode,target,reference,consumption,capacity,level,fill,manualRange);
                        if(result!=null)found.add(result);
                    }catch(IOException e){failed++;String msg=e.getMessage();if(msg!=null&&msg.startsWith("Limite richieste"))break;}
                    catch(Exception ignored){failed++;}
                    try{Thread.sleep(350);}catch(InterruptedException e){return;}
                }
                final int tested=checked,errors=failed,shortlisted=candidates.size();final String date=d.date;
                Collections.sort(found,new Comparator<TripLogic.Result>(){public int compare(TripLogic.Result a,TripLogic.Result b){return Double.compare(a.score,b.score);}});
                ui.post(new Runnable(){public void run(){if(token!=generation||isDestroyed())return;setBusy(false);showResults(a,b,out,back,found,tested,shortlisted,errors,date,reference,fill,capacity>0&&level>=0,fuel,mode,euros,capacity,level,manualRange,consumption);}});
            }catch(final Exception e){ui.post(new Runnable(){public void run(){fail(token,"Calcolo non riuscito. "+safe(e));}});}
        }});worker.start();
    }
    private void showResults(TripRouting.Place a,TripRouting.Place b,TripLogic.Route out,TripLogic.Route back,List<TripLogic.Result> found,int tested,int candidates,int errors,String date,double reference,boolean fill,boolean range,int fuel,int mode,double euros,double capacity,int level,int manualRange,double consumption){
        double km=out.km+(back==null?0:back.km),minutes=out.minutes+(back==null?0:back.minutes);
        status.setText(Fuel.n1(km)+" km · "+Math.round(minutes)+" min stimati · "+tested+"/"+candidates+" candidati verificati"+(errors>0?" · "+errors+" percorsi non disponibili":""));
        results.removeAllViews();
        results.addView(Ui.text(this,a.label+" – "+b.label,13,Ui.MUTED),Ui.wide(this,4));
        if(!range)results.addView(Ui.text(this,"Capacità o livello non noti: verifica lo spazio per il rifornimento dalla Home.",13,Ui.DANGER),Ui.wide(this,4));
        if(TripLogic.canTravel(km,consumption,capacity,level,manualRange))results.addView(Ui.text(this,"Autonomia stimata sufficiente: puoi completare il viaggio anche senza rifornirti.",13,Ui.ACCENT),Ui.wide(this,4));
        double limit=Fuel.maxPumpBudget(capacity,level,reference);
        if(!fill&&limit>=0&&euros>limit+.005)results.addView(Ui.text(this,"Alla partenza entra carburante per circa "+Fuel.e2(limit)+" €. Durante il viaggio lo spazio aumenta; verifico il budget alla sosta.",13,Ui.MUTED),Ui.wide(this,4));
        if(found.isEmpty()){results.addView(Ui.text(this,"Nessun rifornimento compatibile verificato. Prova un budget diverso o aggiorna l'autonomia; potrebbe servire più di una sosta.",14,Ui.MUTED),Ui.wide(this,8));return;}
        TripLogic.Result best=found.get(0);
        results.addView(resultCard(best,a,b,back!=null,fuel,mode,true),Ui.wide(this,6));
        final LinearLayout others=Ui.column(this);others.setVisibility(View.GONE);
        Button expand=Ui.button(this,"Confronta alternative",Ui.TEXT_ONLY);results.addView(expand,Ui.wide(this,4));expand.setOnClickListener(new View.OnClickListener(){public void onClick(View w){others.setVisibility(others.getVisibility()==View.VISIBLE?View.GONE:View.VISIBLE);}});
        for(int group=0;group<(back==null?3:4);group++){TripLogic.Result chosen=null;for(TripLogic.Result candidate:found)if(candidate.candidate.group==group){chosen=candidate;break;}if(chosen==null)others.addView(Ui.text(this,TripLogic.groupName(group)+" · nessuna opzione verificata",13,Ui.MUTED),Ui.wide(this,6));else if(chosen!=best)others.addView(resultCard(chosen,a,b,back!=null,fuel,mode,false),Ui.wide(this,6));}
        results.addView(others);
        results.addView(Ui.text(this,"Prezzi CSV MIMIT "+(date.isEmpty()?"(data non disponibile)":date)+"; eventuali prezzi Osservaprezzi già salvati vicino alla partenza. Ricerca entro circa 3 km dal tracciato, un candidato per categoria nella beta. Non include traffico in tempo reale, pedaggi, orari o disponibilità effettiva. "+(fill?"Per il pieno confronto il costo equivalente a parità di carburante finale, valorizzando la differenza a "+Fuel.p3(reference)+" "+Fuel.UNITS[fuel]+".":"Stessa quantità di carburante; costo della sola deviazione aggiunto al prezzo alla pompa."),12,Ui.MUTED),Ui.wide(this,8));
    }
    private View resultCard(final TripLogic.Result r,final TripRouting.Place a,final TripRouting.Place b,final boolean round,int fuel,int mode,boolean best){
        Fuel.Station s=r.candidate.station;LinearLayout c=Ui.card(this);
        if(best)c.setBackground(Ui.shape(this,android.graphics.Color.parseColor("#14472A"),20));
        c.addView(Ui.text(this,(best?"Migliore tra i verificati · ":"")+TripLogic.groupName(r.candidate.group),13,best?android.graphics.Color.parseColor("#81C995"):Ui.ACCENT));
        TextView title=Ui.text(this,s.title,20,Ui.TEXT);title.setTypeface(Ui.medium());c.addView(title,Ui.wide(this,4));
        c.addView(Ui.text(this,s.address,13,Ui.MUTED));
        int priceMode=Fuel.priceMode(s,fuel,mode);long stamp=s.communicated[fuel][priceMode];
        String date=stamp>0?new java.text.SimpleDateFormat("dd/MM HH:mm",Locale.ITALY).format(new Date(stamp)):"data non disponibile";
        c.addView(Ui.text(this,Fuel.p3(r.price)+" "+Fuel.UNITS[fuel]+(fuel<2?" · "+Fuel.modeName(priceMode):"")+" · "+Fuel.n1(r.quantity)+(fuel==3?" kg":" L"),14,Ui.TEXT),Ui.wide(this,6));
        c.addView(Ui.text(this,"Alla pompa "+Fuel.e2(r.pump)+" € · deviazione +"+Fuel.n1(r.extraKm)+" km / "+Math.round(r.extraMin)+" min",14,Ui.TEXT),Ui.wide(this,4));
        double cap=Prefs.tankCapacity(this);int level=Prefs.fillLevel(this);
        if(cap>0&&level>=0){double space=Math.min(cap,Fuel.spaceRemaining(cap,level)+r.beforeKm*Prefs.consumption(this)/100);c.addView(Ui.text(this,"Max alla sosta ≈ "+Fuel.e2(space*r.price)+" €",12,Ui.MUTED),Ui.wide(this,2));}
        TextView cost=Ui.text(this,Fuel.e2(r.score)+" € · costo confrontabile",19,best?android.graphics.Color.parseColor("#81C995"):Ui.TEXT);cost.setTypeface(Ui.medium());c.addView(cost,Ui.wide(this,4));
        c.addView(Ui.text(this,(s.live[fuel][priceMode]?"Osservaprezzi":"CSV MIMIT")+" · "+date+(r.verifiedRange?" · autonomia stimata compatibile":""),11,Ui.MUTED),Ui.wide(this,4));
        Button map=Ui.button(this,"Indicazioni con sosta",Ui.OUTLINED);Ui.icon(map,R.drawable.i_route);c.addView(map,Ui.wide(this,8));map.setOnClickListener(new View.OnClickListener(){public void onClick(View w){openMap(a,b,r,round);}});
        return c;
    }
    private void openMap(TripRouting.Place a,TripRouting.Place b,TripLogic.Result r,boolean round){
        Fuel.Station s=r.candidate.station;
        String start=a.point.lat+","+a.point.lng,end=b.point.lat+","+b.point.lng,stop=s.lat+","+s.lng;
        String way=round?(r.candidate.leg==0?stop+"|"+end:end+"|"+stop):stop;
        Uri uri=Uri.parse("https://www.google.com/maps/dir/").buildUpon().appendQueryParameter("api","1").appendQueryParameter("origin",start).appendQueryParameter("destination",round?start:end).appendQueryParameter("waypoints",way).appendQueryParameter("travelmode","driving").build();
        try{startActivity(new Intent(Intent.ACTION_VIEW,uri));}catch(Exception e){Toast.makeText(this,"Mappe non disponibili",Toast.LENGTH_SHORT).show();}
    }
    @Override protected void onDestroy(){generation++;if(worker!=null)worker.interrupt();stopLocation();super.onDestroy();}
}
