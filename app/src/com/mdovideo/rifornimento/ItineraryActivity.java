package com.mdovideo.rifornimento;
import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.*;
import android.view.View;
import android.widget.*;
import android.text.InputType;
import java.util.*;
import java.io.*;

/** Fixed-order itinerary, shared reserve and fuel engines. */
public class ItineraryActivity extends ThemedActivity {
    private final Handler ui=new Handler(Looper.getMainLooper());
    private final ArrayList<String> destinations=new ArrayList<>();
    private final ArrayList<EditText> fields=new ArrayList<>();
    private EditText origin,budget;
    private LinearLayout list,results;
    private Button add,calculate;
    private CheckBox returnHome,dual;
    private Spinner purchase;
    private TextView status;
    private String vehicle,model,details;private int fuel,reserve,mode,policy;
    private boolean busy;private int generation;private Thread worker;
    private final ArrayList<View> controls=new ArrayList<>();
    @Override protected void onCreate(Bundle b){
        super.onCreate(b);vehicle=Garage.active(this);model=Prefs.carModel(this);details=Prefs.carDetails(this);fuel=Prefs.fuel(this);
        reserve=Prefs.tripReserve(this);mode=Prefs.mode(this);policy=TripLogic.policy(getSharedPreferences("trip_private",0).getInt("trip_policy",0));
        ArrayList<String> old=b==null?null:b.getStringArrayList("destinations");
        if(old!=null)destinations.addAll(old);else{destinations.add("");String end=getIntent().getStringExtra("end");destinations.add(end==null?"":end);}
        while(destinations.size()<2)destinations.add("");
        build(b);
    }
    private boolean current(){return vehicle.equals(Garage.active(this))&&model.equals(Prefs.carModel(this))&&details.equals(Prefs.carDetails(this))&&fuel==Prefs.fuel(this);}
    @Override protected void onResume(){super.onResume();if(!current()){finish();}}
    @Override protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);collect();b.putStringArrayList("destinations",destinations);b.putString("origin",origin.getText().toString());b.putString("budget",budget.getText().toString());b.putBoolean("return",returnHome.isChecked());b.putBoolean("dual",dual.isChecked());b.putInt("purchase",purchase.getSelectedItemPosition());}
    private Button action(String title,int style,Runnable fn){Button b=Ui.button(this,title,style);b.setOnClickListener(v->fn.run());return b;}
    private EditText edit(String text,String hint){EditText e=new EditText(this);e.setSingleLine(true);e.setHint(hint);e.setText(text);return e;}
    private void build(Bundle b){
        Ui.Page p=Ui.page(this,"Viaggio itinerante",true);LinearLayout[] panes=Ui.split(p.content,.46f);LinearLayout form=Ui.card(this);panes[0].addView(form);
        form.addView(Ui.heading(this,"Itinerario",20));
        form.addView(Ui.text(this,"Visita le destinazioni nell'ordine indicato. Il rientro è facoltativo.",13,Ui.MUTED),Ui.wide(this,4));
        String start=b==null?getIntent().getStringExtra("start"):b.getString("origin");
        origin=edit(start==null?"":start,"Città, indirizzo o coordinate");form.addView(Ui.field(this,"Partenza",origin,null),Ui.wide(this,8));controls.add(origin);
        list=Ui.column(this);form.addView(list);add=action("Aggiungi destinazione",Ui.OUTLINED,()->{collect();if(destinations.size()<ItineraryLogic.MAX_DESTINATIONS){destinations.add("");drawFields();invalidateResult();}});form.addView(add,Ui.wide(this,8));controls.add(add);drawFields();
        returnHome=new CheckBox(this);returnHome.setText("Rientra alla partenza dopo l'ultima tappa");returnHome.setTextColor(Ui.TEXT);returnHome.setChecked(b==null?getIntent().getBooleanExtra("round",false):b.getBoolean("return"));form.addView(returnHome,Ui.wide(this,8));controls.add(returnHome);
        dual=new CheckBox(this);dual.setText("Usa entrambe le alimentazioni");dual.setTextColor(Ui.TEXT);dual.setChecked(Prefs.supportedFuels(this).length==2&&(b==null?getIntent().getBooleanExtra("dual",true):b.getBoolean("dual")));dual.setVisibility(Prefs.supportedFuels(this).length==2?View.VISIBLE:View.GONE);form.addView(dual);controls.add(dual);
        purchase=new Spinner(this);ArrayAdapter<String> a=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,new String[]{"Solo il necessario","Pieno alle soste","Budget complessivo"});a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);purchase.setAdapter(a);purchase.setSelection(b==null?getIntent().getIntExtra("purchase",0):b.getInt("purchase"));form.addView(Ui.text(this,"Rifornimenti",13,Ui.MUTED),Ui.wide(this,8));form.addView(purchase);controls.add(purchase);
        budget=edit(b==null?Fuel.e2(Prefs.budget(this)):b.getString("budget"),"Budget in euro");budget.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL);
        LinearLayout budgetField=Ui.field(this,"Budget totale (€)",budget,null);form.addView(budgetField,Ui.wide(this,6));controls.add(budget);budgetField.setVisibility(purchase.getSelectedItemPosition()==2?View.VISIBLE:View.GONE);
        purchase.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){public void onItemSelected(android.widget.AdapterView<?> a,View v,int i,long id){budgetField.setVisibility(i==2?View.VISIBLE:View.GONE);invalidateResult();}public void onNothingSelected(android.widget.AdapterView<?> a){}});
        form.addView(Ui.text(this,Ui.shortVehicle(model)+" · Riserva "+reserve+"% · "+TripRouting.attribution(this),12,Ui.MUTED),Ui.wide(this,10));
        calculate=action("Calcola itinerario",Ui.FILLED,()->{if(busy)cancel();else begin();});form.addView(calculate,Ui.wide(this,12));
        status=Ui.text(this,"",13,Ui.MUTED);panes[1].addView(status,Ui.wide(this,8));results=Ui.column(this);panes[1].addView(results,Ui.wide(this,4));
        origin.addTextChangedListener(watch());budget.addTextChangedListener(watch());returnHome.setOnCheckedChangeListener((x,c)->invalidateResult());dual.setOnCheckedChangeListener((x,c)->invalidateResult());
    }
    private android.text.TextWatcher watch(){return new android.text.TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int c,int a){}public void onTextChanged(CharSequence s,int st,int b,int c){invalidateResult();}public void afterTextChanged(android.text.Editable e){}};}
    private void invalidateResult(){if(!busy&&results!=null){results.removeAllViews();status.setText("");}}
    private void collect(){if(fields.size()==destinations.size())for(int i=0;i<fields.size();i++)destinations.set(i,fields.get(i).getText().toString());}
    private void drawFields(){
        list.removeAllViews();fields.clear();
        for(int i=0;i<destinations.size();i++){final int index=i;LinearLayout row=Ui.row(this);EditText e=edit(destinations.get(i),"Città o indirizzo");fields.add(e);e.addTextChangedListener(watch());
            row.addView(Ui.field(this,"Destinazione "+(i+1),e,null),new LinearLayout.LayoutParams(0,-2,1));
            if(i>0){Button up=action("↑",Ui.TEXT_ONLY,()->{if(busy)return;collect();Collections.swap(destinations,index,index-1);drawFields();invalidateResult();});up.setContentDescription("Sposta tappa "+(i+1)+" in alto");row.addView(up);}
            Button del=action("×",Ui.TEXT_ONLY,()->{if(busy)return;collect();destinations.remove(index);drawFields();invalidateResult();});del.setEnabled(destinations.size()>2);del.setContentDescription("Rimuovi tappa "+(i+1));row.addView(del);list.addView(row,Ui.wide(this,8));
        }add.setEnabled(destinations.size()<ItineraryLogic.MAX_DESTINATIONS);
    }
    private void setBusy(boolean b){busy=b;for(View v:controls)v.setEnabled(!b);for(EditText e:fields)e.setEnabled(!b);for(int i=0;i<list.getChildCount();i++){LinearLayout row=(LinearLayout)list.getChildAt(i);for(int j=1;j<row.getChildCount();j++)row.getChildAt(j).setEnabled(!b&&(j<row.getChildCount()-1||destinations.size()>2));}add.setEnabled(!b&&destinations.size()<ItineraryLogic.MAX_DESTINATIONS);calculate.setText(b?"Annulla calcolo":"Calcola itinerario");}
    private void cancel(){generation++;if(worker!=null)worker.interrupt();setBusy(false);status.setText("Calcolo annullato.");}
    private void progress(int token,String s){ui.post(()->{if(token==generation&&busy&&!isDestroyed())status.setText(s);});}
    private void fail(int token,String s){ui.post(()->{if(token==generation&&!isDestroyed()){setBusy(false);status.setText(s);}});}
    private static final class Input{
        final boolean round,full;final double budget;final int fuel,level,manual;final double cap,cons;final TripDual.Tank[] tanks;
        Input(boolean round,boolean full,double budget,int fuel,int level,int manual,double cap,double cons,TripDual.Tank[] tanks){this.round=round;this.full=full;this.budget=budget;this.fuel=fuel;this.level=level;this.manual=manual;this.cap=cap;this.cons=cons;this.tanks=tanks;}
    }
    private void begin(){
        if(!current()){finish();return;}collect();ArrayList<String> queries=new ArrayList<>();queries.add(origin.getText().toString().trim());for(String s:destinations)queries.add(s.trim());
        for(String q:queries)if(q.isEmpty()||q.length()>300){status.setText("Completa partenza e tutte le destinazioni.");return;}
        double max=Double.POSITIVE_INFINITY;if(purchase.getSelectedItemPosition()==2)try{max=Double.parseDouble(budget.getText().toString().replace(',','.'));if(!Double.isFinite(max)||max<=0||max>5000)throw new Exception();}catch(Exception e){budget.setError("Inserisci da 0,01 a 5.000 €");return;}
        TripDual.Tank[] tanks=null;int[] fuels=dual.isChecked()?Prefs.supportedFuels(this):new int[]{fuel};
        if(fuels.length==2)tanks=new TripDual.Tank[2];
        for(int i=0;i<fuels.length;i++){int f=fuels[i];TripDual.Tank t=new TripDual.Tank(f,Prefs.tankCapacityFor(this,f),Prefs.fillLevelFor(this,f),Prefs.consumptionFor(this,f),Prefs.manualRangeFor(this,f),reserve);
            if(!t.valid()||VehicleParameters.tankConflictFor(this,f)||VehicleParameters.consumptionConflictFor(this,f)||Prefs.consumptionSourceFor(this,f).contains("da verificare")){status.setText("Verifica livello, capacità e consumo "+Fuel.NAMES[f]+" nel Garage.");return;}if(tanks!=null)tanks[i]=t;}
        final Input input=new Input(returnHome.isChecked(),purchase.getSelectedItemPosition()==1,max,fuel,Prefs.fillLevel(this),Prefs.manualRange(this),Prefs.tankCapacity(this),Prefs.consumption(this),tanks);
        results.removeAllViews();setBusy(true);int token=++generation;resolve(token,new TripRouting(this),queries,new ArrayList<>(),input);
    }
    private void resolve(int token,TripRouting api,List<String> queries,ArrayList<TripRouting.Place> resolved,Input input){
        if(token!=generation||isDestroyed())return;
        if(resolved.size()==queries.size()){confirmPlaces(token,api,resolved,input);return;}
        int n=resolved.size();progress(token,"Ricerca indirizzo "+(n+1)+"/"+queries.size()+"…");
        worker=new Thread(()->{try{
            List<TripRouting.Place> found=api.search(queries.get(n));if(Thread.currentThread().isInterrupted())return;
            ui.post(()->{if(token!=generation||isDestroyed())return;if(found.isEmpty()){fail(token,"Indirizzo non trovato: "+queries.get(n));return;}
                if(found.size()==1){resolved.add(found.get(0));resolve(token,api,queries,resolved,input);return;}
                String[] names=new String[found.size()];for(int i=0;i<names.length;i++)names[i]=found.get(i).label;
                AlertDialog d=new AlertDialog.Builder(this).setTitle("Scegli: "+queries.get(n)).setItems(names,(x,i)->{resolved.add(found.get(i));resolve(token,api,queries,resolved,input);}).setNegativeButton("Annulla",(x,i)->cancel()).create();d.setOnCancelListener(x->cancel());d.show();
            });
        }catch(Exception e){fail(token,"Ricerca indirizzi non riuscita: "+queries.get(n));}},"itinerary-geocode");worker.start();
    }
    private void confirmPlaces(int token,TripRouting api,ArrayList<TripRouting.Place> places,Input input){
        StringBuilder text=new StringBuilder();for(int i=0;i<places.size();i++)text.append(i==0?"Partenza: ":i+". ").append(places.get(i).label).append("\n");if(input.round)text.append("Rientro: ").append(places.get(0).label);
        AlertDialog d=new AlertDialog.Builder(this).setTitle("Conferma le tappe").setMessage(text.toString()).setNegativeButton("Modifica",(x,n)->cancel()).setPositiveButton("Calcola",(x,n)->plan(token,api,places,input)).create();d.setOnCancelListener(x->cancel());d.show();
    }
    private static final class Purchase{
        final TripMulti.Stop stop;final int fuel;final double quantity,cost;
        Purchase(TripMulti.Stop s,int f,double q,double c){stop=s;fuel=f;quantity=q;cost=c;}
    }
    private static final class Result{
        ItineraryLogic.Verified route;final List<Purchase> purchases=new ArrayList<>();
        double cost,score;double[] arrival;boolean fresh=true;int count;
    }
    private boolean better(Result a,Result b,double budget){if(b==null)return true;if(a.fresh!=b.fresh)return a.fresh;boolean x=a.cost<=budget+.005,y=b.cost<=budget+.005;if(x!=y)return x;return a.score<b.score;}
    private double baseKm(List<TripLogic.Route> r){double n=0;for(TripLogic.Route t:r)n+=t.km;return n;}
    private double baseMin(List<TripLogic.Route> r){double n=0;for(TripLogic.Route t:r)n+=t.minutes;return n;}
    private static List<TripMulti.Stop> roadStops(List<TripDual.Stop> s){List<TripMulti.Stop> out=new ArrayList<>();for(TripDual.Stop x:s)out.add(x.stop);return out;}
    private ItineraryLogic.Verified verify(int token,TripRouting api,List<TripLogic.Point> points,List<TripLogic.Route> base,List<TripMulti.Stop> stops,int attempt)throws Exception{return ItineraryLogic.verify(points,base,stops,api::route,(done,total)->progress(token,"Verifica piano "+attempt+" · tratti "+done+"/"+total));}
    private void plan(int token,TripRouting api,ArrayList<TripRouting.Place> places,Input input){
        if(token!=generation||!current())return;
        final boolean live=Prefs.livePrices(this);final double threshold=Prefs.manualSaving(this);final File dir=getFilesDir();
        worker=new Thread(()->{
            try{
                ArrayList<TripLogic.Point> original=new ArrayList<>();for(TripRouting.Place p:places)original.add(p.point);
                List<TripLogic.Point> points=ItineraryLogic.ordered(original,input.round);ArrayList<TripLogic.Route> base=new ArrayList<>();
                for(int i=0;i<points.size()-1;i++){if(Thread.currentThread().isInterrupted())return;progress(token,"Calcolo tratta "+(i+1)+"/"+(points.size()-1));TripLogic.Route r=api.route(points.get(i),points.get(i+1));if(!Double.isFinite(r.km)||r.km<0||!Double.isFinite(r.minutes)||r.minutes<0)throw new IOException("Tratta non valida");base.add(r);}
                final double km=baseKm(base),minutes=baseMin(base);
                if(km<=.001){fail(token,"Itinerario senza distanza percorribile.");return;}
                ItineraryLogic.Verified direct=ItineraryLogic.verify(points,base,Collections.emptyList(),api::route,null);
                Result best=null;int checked=0;
                if(input.tanks==null&&TripLogic.canTravel(km,input.cons,input.cap,input.level,input.manual,reserve)){
                    best=new Result();best.route=direct;best.arrival=new double[]{input.cap*input.level/100.0-km*TripMulti.burn(input.cons,input.cap*input.level/100.0,input.manual)};best.score=0;checked=1;
                }else if(input.tanks!=null){
                    for(int first=0;first<2;first++){TripDual.Plan p=TripDual.evaluate(Collections.emptyList(),new double[0],km,minutes,input.tanks,first,false);if(p!=null){best=new Result();best.route=direct;best.arrival=p.arrival;best.score=0;checked=1;break;}}
                }
                if(best==null){
                    progress(token,"Ricerca distributori lungo tutte le tappe…");if(!Fuel.hasCache(dir)||Fuel.cacheDue(dir,System.currentTimeMillis()))Fuel.refreshCache(dir,false);
                    ArrayList<TripLogic.Corridor> corridors=new ArrayList<>();for(TripLogic.Route r:base)corridors.add(new TripLogic.Corridor(r));
                    Fuel.Dataset data=Fuel.parseFiltered(new File(dir,"anagrafica.csv"),new File(dir,"prezzi.csv"),points.get(0).lat,points.get(0).lng,(lat,lng)->{for(TripLogic.Corridor c:corridors)if(c.project(lat,lng).distance<=TripLogic.CORRIDOR)return true;return false;});
                    if(live)LivePrices.overlay(data,dir,points.get(0).lat,points.get(0).lng);
                    long now=System.currentTimeMillis();Set<String> seen=new HashSet<>();
                    double[] fractions={.85,.70,.90};double[] offsets={1,3,3};
                    if(input.tanks==null){
                        List<TripMulti.Stop> all=ItineraryLogic.candidates(data,base,input.fuel,mode,now);
                        double ref=0;for(TripMulti.Stop s:all)ref+=s.price;ref=all.isEmpty()?0:ref/all.size();
                        List<TripMulti.Plan> plans=new ArrayList<>();IdentityHashMap<TripMulti.Plan,ItineraryLogic.Verified> routes=new IdentityHashMap<>();
                        for(int i=0;i<fractions.length;i++){
                            if(Thread.currentThread().isInterrupted())return;
                            List<TripMulti.Stop> stops=TripMulti.chooseFrom(all,km,input.cap,input.level,input.cons,input.manual,fractions[i],reserve,policy,offsets[i]);if(stops.isEmpty()||!seen.add(TripMulti.signature(stops)))continue;
                            try{ItineraryLogic.Verified v=verify(token,api,points,base,stops,i+1);TripMulti.Plan p=TripMulti.evaluate(stops,v.stopKm,v.km,v.minutes,km,minutes,input.cap,input.level,input.cons,input.manual,input.full,reserve);
                                if(p!=null&&p.purchases.size()!=stops.size()){stops=new ArrayList<>();for(TripMulti.Purchase q:p.purchases)stops.add(q.stop);v=verify(token,api,points,base,stops,i+1);p=TripMulti.evaluate(stops,v.stopKm,v.km,v.minutes,km,minutes,input.cap,input.level,input.cons,input.manual,input.full,reserve);if(p!=null&&p.purchases.size()!=stops.size())p=null;}
                                if(p!=null){plans.add(p);routes.put(p,v);checked++;}
                            }catch(InterruptedException ex){throw ex;}catch(Exception ex){if(ex.getMessage()!=null&&ex.getMessage().startsWith("Limite richieste"))break;}
                        }
                        TripMulti.Plan p=TripMulti.select(plans,ref,policy,Math.max(0,threshold),input.budget);if(p!=null){best=new Result();best.route=routes.get(p);best.cost=p.pump;best.arrival=new double[]{p.arrival};best.fresh=p.fresh;for(TripMulti.Purchase q:p.purchases)best.purchases.add(new Purchase(q.stop,input.fuel,q.quantity,q.cost));}
                    }else{
                        List<TripDual.Stop> all=new ArrayList<>();double[] ref=new double[2];
                        for(int k=0;k<2;k++){List<TripMulti.Stop> candidates=ItineraryLogic.candidates(data,base,input.tanks[k].fuel,mode,now);for(TripMulti.Stop s:candidates){all.add(new TripDual.Stop(s,k));ref[k]+=s.price;}if(!candidates.isEmpty())ref[k]/=candidates.size();}
                        for(int i=0;i<4;i++){if(Thread.currentThread().isInterrupted())return;int first=i%2;double fraction=i<2?.80:.65;
                            List<TripDual.Stop> stops=TripDual.choose(all,input.tanks,km,first,fraction,policy,3);if(stops.isEmpty()||!seen.add(first+"|"+TripDual.signature(stops)))continue;
                            try{ItineraryLogic.Verified v=verify(token,api,points,base,roadStops(stops),i+1);TripDual.Plan p=TripDual.evaluate(stops,v.stopKm,v.km,v.minutes,input.tanks,first,input.full);
                                if(p!=null&&p.purchases.size()!=stops.size()){stops=new ArrayList<>();for(TripDual.Purchase q:p.purchases)stops.add(q.stop);v=verify(token,api,points,base,roadStops(stops),i+1);p=TripDual.evaluate(stops,v.stopKm,v.km,v.minutes,input.tanks,first,input.full);if(p!=null&&p.purchases.size()!=stops.size())p=null;}
                                if(p==null)continue;checked++;Result r=new Result();r.route=v;r.cost=p.pump;r.arrival=p.arrival;r.fresh=p.fresh;r.score=TripDual.score(p,input.tanks,ref,policy);for(TripDual.Purchase q:p.purchases)r.purchases.add(new Purchase(q.stop.stop,input.tanks[q.stop.tank].fuel,q.quantity,q.cost));if(better(r,best,input.budget))best=r;
                            }catch(InterruptedException ex){throw ex;}catch(Exception ex){if(ex.getMessage()!=null&&ex.getMessage().startsWith("Limite richieste"))break;}
                        }
                    }
                }
                final Result result=best;final int verified=checked;final ArrayList<TripRouting.Place> visits=new ArrayList<>(places);if(input.round)visits.add(places.get(0));
                ui.post(()->{if(token!=generation||isDestroyed()||!current())return;setBusy(false);render(visits,input,direct,result,verified);});
            }catch(Exception ex){if(!Thread.currentThread().isInterrupted())fail(token,"Calcolo interrotto: "+(ex instanceof IOException&&ex.getMessage()!=null?ex.getMessage():"verifica mappe, collegamento e indirizzi."));}
        },"itinerary-plan");worker.start();
    }
    private void line(LinearLayout card,String name,String value){LinearLayout row=Ui.row(this);row.addView(Ui.text(this,name,14,Ui.MUTED),new LinearLayout.LayoutParams(0,-2,1));row.addView(Ui.heading(this,value,15));card.addView(row,Ui.wide(this,8));}
    private String duration(double min){long m=Math.round(min);return m/60+" h "+m%60+" min";}
    private void render(List<TripRouting.Place> visits,Input input,ItineraryLogic.Verified base,Result r,int checked){
        results.removeAllViews();status.setText(r==null?"Percorso trovato · piano carburante non verificato":"Itinerario calcolato");
        LinearLayout hero=Ui.hero(this);hero.addView(Ui.text(this,r==null?"Distanza del percorso":"Spesa prevista alla pompa",13,Ui.MUTED));
        hero.addView(Ui.value(this,r==null?Fuel.n1(base.km)+" km":Fuel.e2(r.cost)+" €",true),Ui.wide(this,5));
        ItineraryLogic.Verified route=r==null?base:r.route;
        if(Double.isFinite(route.tollKm)&&route.tollKm>0){
            double toll=TripLogic.estimatedToll(route.tollKm);Ui.rule(hero,12);
            hero.addView(Ui.text(this,"Pedaggio stimato",14,Ui.MUTED),Ui.wide(this,10));
            LinearLayout prices=Ui.row(this);prices.setGravity(android.view.Gravity.BOTTOM);
            TextView value=Ui.text(this,Fuel.e2(toll)+" €",40,Ui.ACCENT);value.setTypeface(Ui.medium());prices.addView(value,new LinearLayout.LayoutParams(0,-2,1));
            if(r!=null){LinearLayout total=Ui.column(this);total.setGravity(android.view.Gravity.END);total.addView(Ui.text(this,"Totale viaggio",12,Ui.MUTED));total.addView(Ui.heading(this,Fuel.e2(r.cost+toll)+" €",20));prices.addView(total);}
            hero.addView(prices,Ui.wide(this,8));hero.addView(Ui.text(this,"Stima classe A · "+Fuel.n1(route.tollKm)+" km a pedaggio · non prezzo del casello",12,Ui.MUTED),Ui.wide(this,5));
        }else if(!Double.isFinite(route.tollKm))hero.addView(Ui.text(this,"Pedaggio non verificabile con i dati del percorso.",12,Ui.MUTED),Ui.wide(this,5));
        line(hero,"Distanza",Fuel.n1(route.km)+" km");line(hero,"Durata di guida",duration(route.minutes));line(hero,"Destinazioni",Integer.toString(visits.size()-1-(input.round?1:0)));
        if(r==null)hero.addView(Ui.text(this,"Non è stato trovato un piano di rifornimento verificato. Non partire contando su questo risultato.",14,Ui.DANGER),Ui.wide(this,8));
        else{line(hero,"Soste carburante",Integer.toString(r.purchases.size()));if(r.cost>input.budget+.005)hero.addView(Ui.text(this,"Budget insufficiente di "+Fuel.e2(r.cost-input.budget)+" €",14,Ui.DANGER),Ui.wide(this,6));if(!r.fresh)hero.addView(Ui.text(this,"Alcuni prezzi non sono recenti.",13,Ui.WARNING),Ui.wide(this,5));}
        results.addView(hero,Ui.wide(this,8));Ui.section(results,"Tappe in ordine");
        double last=0;
        for(int leg=0;leg<visits.size()-1;leg++){
            TripRouting.Place from=visits.get(leg),to=visits.get(leg+1);LinearLayout card=Ui.card(this);
            card.addView(Ui.heading(this,input.round&&leg==visits.size()-2?"Rientro alla partenza":"Tappa "+(leg+1),16));card.addView(Ui.text(this,from.displayLabel()+" → "+to.displayLabel(),14,Ui.TEXT),Ui.wide(this,5));
            line(card,"Tratta",Fuel.n1(route.arrivalKm[leg]-last)+" km · "+duration(route.legMinutes[leg]));last=route.arrivalKm[leg];
            ArrayList<TripLogic.Point> nav=new ArrayList<>();nav.add(from.point);
            if(r!=null)for(Purchase p:r.purchases)if(p.stop.leg==leg){Ui.rule(card,8);card.addView(Ui.heading(this,p.stop.station.title+" · "+Fuel.NAMES[p.fuel],15),Ui.wide(this,5));card.addView(Ui.text(this,p.stop.station.address,12,Ui.MUTED));line(card,Fuel.n1(p.quantity)+(p.fuel==3?" kg":" L"),Fuel.e2(p.cost)+" €");nav.add(new TripLogic.Point(p.stop.station.lat,p.stop.station.lng));}
            nav.add(to.point);if(r!=null)for(int start=0;start<nav.size()-1;){int end=Math.min(start+4,nav.size()-1);final List<TripLogic.Point> chunk=new ArrayList<>(nav.subList(start,end+1));card.addView(action("Indicazioni"+(nav.size()>5?" · "+(start/4+1):""),Ui.OUTLINED,()->navigate(chunk)),Ui.wide(this,8));start=end;}
            results.addView(card,Ui.wide(this,10));
        }
        if(r!=null){LinearLayout fuelCard=Ui.card(this);fuelCard.addView(Ui.heading(this,"Carburante all'arrivo",18));
            for(int i=0;i<r.arrival.length;i++){int f=input.tanks==null?input.fuel:input.tanks[i].fuel;double cap=input.tanks==null?input.cap:input.tanks[i].cap,min=input.tanks==null?TripMulti.reserve(cap,cap*input.level/100.0,input.manual,reserve):input.tanks[i].reserve;line(fuelCard,Fuel.NAMES[f],Math.round(r.arrival[i]/cap*100)+"%");if(r.arrival[i]+.00001<min)fuelCard.addView(Ui.text(this,"Serbatoio sotto la riserva impostata",12,Ui.WARNING));}
            results.addView(fuelCard,Ui.wide(this,10));
        }
        LinearLayout professional=Ui.card(this);professional.addView(Ui.heading(this,"Trasferta professionale",17));double rate=TripOptions.cachedRate(this);if(rate>0)line(professional,"Rimborso indicativo",Fuel.e2(route.km*rate)+" €");
        final StringBuilder path=new StringBuilder();for(TripRouting.Place p:visits){if(path.length()>0)path.append(" → ");path.append(p.displayLabel());}
        professional.addView(action("Registra trasferta",Ui.OUTLINED,()->{Intent i=new Intent(this,ProfessionalActivity.class);i.putExtra("vehicle",vehicle);i.putExtra("trips",true);i.putExtra("newTrip",true);i.putExtra("km",route.km);i.putExtra("route",path.toString());startActivity(i);}),Ui.wide(this,8));results.addView(professional,Ui.wide(this,12));
        results.addView(Ui.text(this,checked+" piani carburante verificati. Ordine delle tappe invariato; percorso indicativo, senza traffico o tempi di visita; eventuali pedaggi sono indicativi. Controlla prezzi e accessibilità prima della partenza.",12,Ui.MUTED),Ui.wide(this,10));
    }
    private void navigate(List<TripLogic.Point> points){
        TripLogic.Point a=points.get(0),b=points.get(points.size()-1);Uri.Builder u=Uri.parse("https://www.google.com/maps/dir/").buildUpon().appendQueryParameter("api","1").appendQueryParameter("origin",a.lat+","+a.lng).appendQueryParameter("destination",b.lat+","+b.lng).appendQueryParameter("travelmode","driving");
        StringBuilder s=new StringBuilder();for(int i=1;i<points.size()-1;i++){TripLogic.Point p=points.get(i);if(s.length()>0)s.append('|');s.append(p.lat).append(',').append(p.lng);}if(s.length()>0)u.appendQueryParameter("waypoints",s.toString());
        try{startActivity(new Intent(Intent.ACTION_VIEW,u.build()));}catch(Exception ex){Toast.makeText(this,"Navigatore non disponibile",Toast.LENGTH_SHORT).show();}
    }
    @Override protected void onDestroy(){generation++;if(worker!=null)worker.interrupt();super.onDestroy();}
}
