package com.mdovideo.rifornimento;
import android.app.Activity;
import android.content.*;
import java.util.*;
final class VehicleParameters{
    static double officialConsumption(String model,String details,int fuel){
        TankCatalog.Spec s=TankCatalog.Spec.parse(details);String n=TankCatalog.canonical(model);
        if(TankCatalog.quboNaturalPower(model,details)){
            // Generation spanning different homologations: conservative upper values from MY2019.
            boolean newer=s.end>=2019;return fuel==0?(newer?7.5:6.8):fuel==3?(newer?5.0:4.3):0;
        }
        if(s==null||s.start!=2021||s.end!=2021||!n.startsWith("lancia ypsilon "))return 0;
        // Upper end of the declared combined WLTP range, not measured road consumption.
        if(s.cc==1242&&Math.abs(s.hp-69)<=1&&Prefs.declaredFuel(model,0)==2)return fuel==0?6.2:fuel==2?7.7:0;
        if(s.cc==875&&(Math.abs(s.hp-70)<=1||Math.abs(s.hp-85)<=1)&&Prefs.declaredFuel(model,0)==3)return fuel==0?6.6:fuel==3?4.2:0;
        return 0;
    }
    private static String consumptionSource(String model,String details){return TankCatalog.quboNaturalPower(model,details)?"Fiat · consumo combinato dichiarato (stima prudenziale)":"Lancia · WLTP dicembre 2021 (limite superiore)";}
    static void fillKnown(Context c){fillMissing(c,false);}
    static void fillMissing(Context c){fillMissing(c,true);}
    private static void fillMissing(Context c,boolean scan){
        if(Prefs.carModel(c).isEmpty())return;
        synchronized(Garage.class){
            String model=Prefs.carModel(c),details=Prefs.carDetails(c);
            for(int fuel:Prefs.supportedFuels(c)){
                if(Prefs.tankCapacityFor(c,fuel)<=0){
                    double value=scan?TankCatalog.lookup(c,model,details,fuel):TankCatalog.officialCapacity(model,details,fuel);if(value>0)Prefs.suggestTank(c,fuel,value);
                }
                double cons=officialConsumption(model,details,fuel);
                if(cons>0)Prefs.suggestConsumption(c,fuel,cons,consumptionSource(model,details));
            }
        }
    }
    // The full offline scan runs off the UI thread, never replacing a saved value.
    private static boolean recoverCatalogConsumption(Context c,String id,String model,String details){
        boolean changed=false;
        for(int fuel:Prefs.supportedFuels(c)){
            if(!id.equals(Garage.active(c))||!model.equals(Prefs.carModel(c))||!details.equals(Prefs.carDetails(c)))return changed;
            if(Prefs.consumptionFor(c,fuel)>0)continue;
            double value=0;try{value=VehicleCatalog.exactConsumption(c.getAssets().open("vehicles.tsv"),model,details,fuel);}catch(Exception ignored){}
            synchronized(Garage.class){
                if(!id.equals(Garage.active(c))||!model.equals(Prefs.carModel(c))||!details.equals(Prefs.carDetails(c)))return changed;
                if(value>0&&Prefs.consumptionFor(c,fuel)<=0){Prefs.suggestConsumption(c,fuel,value,"Catalogo locale · variante e carburante corrispondenti");changed=true;}
            }
        }
        return changed;
    }
    static void refreshProfile(final Activity a,final Runnable done){
        final String id=Garage.active(a),model=Prefs.carModel(a),details=Prefs.carDetails(a);
        CatalogSync.refresh(a,()->{
            new Thread(()->{
                Context c=a.getApplicationContext();boolean current=id.equals(Garage.active(c))&&model.equals(Prefs.carModel(c))&&details.equals(Prefs.carDetails(c));
                if(current){fillMissing(c);recoverCatalogConsumption(c,id,model,details);}
                a.runOnUiThread(()->{if(a.isFinishing()||a.isDestroyed())return;
                    if(id.equals(Garage.active(a))&&model.equals(Prefs.carModel(a))&&details.equals(Prefs.carDetails(a))){
                        int missing=0;for(int f:Prefs.supportedFuels(a)){if(Prefs.consumptionFor(a,f)<=0)missing++;if(Prefs.tankCapacityFor(a,f)<=0)missing++;}
                        if(TripOptions.rate(a)<=0)missing++;
                        android.widget.Toast.makeText(a,missing==0?"Parametri presenti · verifica le fonti":missing+" dati ancora mancanti · nessun valore inventato",android.widget.Toast.LENGTH_LONG).show();
                        FuelWidgets.redraw(a);
                    }done.run();
                });
            },"vehicle-profile-recovery").start();
        });
    }
    static String consumptionLabel(String source){
        String s=source==null?"":source.toLowerCase(java.util.Locale.ROOT);
        if(s.contains("misurato pieno-pieno"))return "Consumo misurato pieno-pieno · registro utente";
        if(s.contains("stima"))return "Consumo indicativo · da verificare";
        if(s.contains("manuale"))return "Consumo inserito dall'utente";
        if(s.contains("catalogo")||s.contains("wltp")||s.contains("dichiarato"))return "Consumo dichiarato / da catalogo · non misurato";
        return "Consumo non verificato";
    }
    private static int fillSavedProfile(Context c,String id){
        SharedPreferences p=Garage.profile(c,id);
        String model=p.getString("car",""),details=p.getString("carDetails","");
        if(model.isEmpty())return 0;
        int selected=Math.max(0,Math.min(3,p.getInt("fuel",0)));
        int factory=Prefs.declaredFuel(model,p.getInt("factory_fuel_v1",selected)),added=0;
        int[] fuels=factory>=2?new int[]{0,factory}:new int[]{factory};
        for(int fuel:fuels){
            String key=Prefs.parameterKey(model,details,fuel);
            double tank=p.getFloat(key,0),cons=p.getFloat("cons:"+key,!p.getBoolean("cons_profiles_v1",false)&&selected==fuel?p.getFloat("cons",0):0);
            double cap=tank>0?0:TankCatalog.lookup(c,model,details,fuel);
            double value=cons>0?0:officialConsumption(model,details,fuel);
            String source=value>0?consumptionSource(model,details):"Catalogo locale · variante e carburante corrispondenti";
            if(cons<=0&&value<=0)try{value=VehicleCatalog.exactConsumption(c.getAssets().open("vehicles.tsv"),model,details,fuel);}catch(Exception ignored){}
            synchronized(Garage.class){
                if(!Garage.ids(c).contains(id)||!model.equals(p.getString("car",""))||!details.equals(p.getString("carDetails","")))return added;
                SharedPreferences.Editor e=p.edit();boolean dirty=false;
                if(cap>0&&p.getFloat(key,0)<=0){e.putFloat(key,(float)cap);added++;dirty=true;}
                int current=p.getInt("fuel",0);
                double existing=p.getFloat("cons:"+key,!p.getBoolean("cons_profiles_v1",false)&&current==fuel?p.getFloat("cons",0):0);
                if(value>0&&existing<=0){
                    e.putFloat("cons:"+key,(float)value).putString("cons_source:"+key,source).putBoolean("cons_checked:"+key,true);
                    if(current==fuel)e.putFloat("cons",(float)value).putString("carSource",source).putBoolean("cons_profiles_v1",true);
                    added++;dirty=true;
                }
                if(dirty)e.apply();
            }
        }
        return added;
    }
    private static boolean pendingData(Context c,String id){
        SharedPreferences p=Garage.profile(c,id);String model=p.getString("car",""),details=p.getString("carDetails","");
        if(model.isEmpty())return false;
        int selected=Math.max(0,Math.min(3,p.getInt("fuel",0))),factory=Prefs.declaredFuel(model,p.getInt("factory_fuel_v1",selected));
        for(int fuel:factory>=2?new int[]{0,factory}:new int[]{factory}){
            String key=Prefs.parameterKey(model,details,fuel);
            if(p.getFloat(key,0)<=0||p.getFloat("cons:"+key,!p.getBoolean("cons_profiles_v1",false)&&selected==fuel?p.getFloat("cons",0):0)<=0)return true;
        }
        String k=Prefs.parameterKey(model,details,factory);
        return TripOptions.year()==2026&&p.getFloat("aci_ref:"+k,0)<=0&&!(p.getFloat("aci_rate:"+k,0)>0&&p.getInt("aci_year:"+k,0)==2026);
    }
    private static void recoverAci(Context c,String id){
        if(TripOptions.year()!=2026)return;
        SharedPreferences p=Garage.profile(c,id);String model=p.getString("car",""),details=p.getString("carDetails","");
        if(model.isEmpty())return;
        int factory=Prefs.declaredFuel(model,p.getInt("factory_fuel_v1",p.getInt("fuel",0)));String k=Prefs.parameterKey(model,details,factory);
        if(p.getFloat("aci_ref:"+k,0)>0||p.getFloat("aci_rate:"+k,0)>0&&p.getInt("aci_year:"+k,0)==2026)return;
        try{
            AciCatalog.Entry exact=AciCatalog.exact(AciCatalog.match(CatalogFiles.open(c,CatalogFiles.ACI),model,details,factory));
            if(exact==null)return;
            synchronized(Garage.class){
                if(Garage.ids(c).contains(id)&&model.equals(p.getString("car",""))&&details.equals(p.getString("carDetails",""))&&p.getFloat("aci_ref:"+k,0)<=0&&!(p.getFloat("aci_rate:"+k,0)>0&&p.getInt("aci_year:"+k,0)==2026))
                    p.edit().putFloat("aci_ref:"+k,(float)exact.rate).putString("aci_ref_name:"+k,exact.name).apply();
            }
        }catch(Exception e){android.util.Log.w("Rifornimento","Verifica tariffa ACI",e);}
    }
    private static final java.util.concurrent.ExecutorService autoWorker=java.util.concurrent.Executors.newSingleThreadExecutor();
    private static final Map<String,Long> autoAttempts=new HashMap<>();
    private static final Map<String,List<Runnable>> autoWaiting=new HashMap<>();
    private static String profileState(Context c,String id){
        SharedPreferences p=Garage.profile(c,id);
        String model=p.getString("car",""),details=p.getString("carDetails","");
        StringBuilder s=new StringBuilder(model+"|"+details);
        for(int fuel=0;fuel<4;fuel++){String k=Prefs.parameterKey(model,details,fuel);s.append('|').append(p.getFloat(k,0)).append('|').append(p.getFloat("cons:"+k,0)).append('|').append(p.getFloat("aci_ref:"+k,0));}
        return s.toString();
    }
    static void completeAutomatically(Activity a,String id,Runnable done){
        final Context c=a.getApplicationContext();
        if(!pendingData(c,id))return;
        String signature=id+"|"+profileState(c,id)+"|"+CatalogFiles.installed(c).lastModified();
        Runnable notify=()->{if(!a.isFinishing()&&!a.isDestroyed())done.run();};
        synchronized(autoAttempts){
            List<Runnable> waiting=autoWaiting.get(signature);
            if(waiting!=null){waiting.add(notify);return;}
            long now=System.currentTimeMillis();Long last=autoAttempts.get(signature);
            if(last!=null&&now-last>=0&&now-last<10*60*1000L)return;
            if(autoAttempts.size()>100)autoAttempts.clear();autoAttempts.put(signature,now);
            waiting=new ArrayList<>();waiting.add(notify);autoWaiting.put(signature,waiting);
        }
        final String before=profileState(c,id);
        autoWorker.execute(()->{
            try{
                if(!Garage.ids(c).contains(id))return;
                fillSavedProfile(c,id);recoverAci(c,id);
                if(pendingData(c,id)&&!CatalogSync.recent(c)){CatalogSync.refreshQuiet(c);fillSavedProfile(c,id);recoverAci(c,id);}
                FuelWidgets.redraw(c);
            }catch(Exception e){android.util.Log.w("Rifornimento","Completamento profilo",e);}
            finally{
                List<Runnable> callbacks;
                synchronized(autoAttempts){callbacks=autoWaiting.remove(signature);}
                if(callbacks!=null&&!before.equals(profileState(c,id)))a.runOnUiThread(()->{for(Runnable callback:callbacks)callback.run();});
            }
        });
    }
    static void refreshGarage(final Activity a,final Runnable done){
        CatalogSync.refresh(a,()->{
            final Context c=a.getApplicationContext();
            new Thread(()->{
                int added=0;for(String id:Garage.ids(c)){added+=fillSavedProfile(c,id);recoverAci(c,id);}
                final int count=added;
                a.runOnUiThread(()->{if(a.isFinishing()||a.isDestroyed())return;
                    FuelWidgets.redraw(a);
                    android.widget.Toast.makeText(a,"Parametri mancanti recuperati: "+count+". Dati già salvati conservati; controllo foto in corso.",android.widget.Toast.LENGTH_LONG).show();
                    done.run();
                    CarPhoto.refreshGarage(a,true,done);
                });
            },"garage-profile-refresh").start();
        });
    }
    static boolean consumptionConflict(Context c){
        double official=officialConsumption(Prefs.carModel(c),Prefs.carDetails(c),Prefs.fuel(c)),raw=Prefs.rawConsumptionFor(c,Prefs.fuel(c));
        return !Prefs.consumptionChecked(c)&&official>0&&raw>0&&Math.abs(official-raw)>.5;
    }
    static void chooseFuel(final Activity a,final Runnable done){
        final int[] fuels=Prefs.supportedFuels(a);String[] names=new String[fuels.length],details=new String[fuels.length];int selected=-1;
        for(int i=0;i<fuels.length;i++){int fuel=fuels[i],level=Prefs.fillLevelFor(a,fuel);names[i]=Fuel.NAMES[fuel];details[i]=level<0?"Livello non registrato":level==0?"Serbatoio vuoto · puoi cercare dove rifornirti":"Livello "+level+"%";if(fuel==Prefs.fuel(a))selected=i;}
        Ui.choiceSheet(a,"Carburante da cercare","Selezione per il confronto dei distributori e i calcoli a singolo carburante. Non comanda l'alimentazione dell'auto.",names,details,null,selected,(d,n)->{if(n>=0&&n<fuels.length)changeFuel(a,fuels[n],done);});
    }
    private static String unit(int fuel){return fuel==3?"kg":"L";}
    static void consumption(final Activity a,final Runnable done){
        final String id=Garage.active(a),model=Prefs.carModel(a),details=Prefs.carDetails(a);final int fuel=Prefs.fuel(a);
        if(consumptionConflict(a)){
            final double suggested=officialConsumption(model,details,fuel),old=Prefs.consumption(a);
            Ui.choiceSheet(a,"Verifica consumo "+Fuel.NAMES[fuel],"Il valore salvato potrebbe riferirsi all’altra alimentazione. Il dato del costruttore è indicativo, non un consumo misurato.",new String[]{"Usa "+Fuel.n1(suggested)+" "+unit(fuel)+"/100 km","Mantieni "+Fuel.n1(old)+" "+unit(fuel)+"/100 km","Inserisci consumo reale"},new String[]{consumptionSource(model,details),"Solo se corretto per questa alimentazione","Valore misurato da te"},null,-1,(d,n)->{if(!same(a,id,model,details,fuel))return;if(n==0){Prefs.setOfficialConsumption(a,suggested,consumptionSource(model,details));FuelWidgets.redraw(a);done.run();}else if(n==1){Prefs.setConsumption(a,old);FuelWidgets.redraw(a);done.run();}else if(n==2)editConsumption(a,done);});return;
        }
        editConsumption(a,done);
    }
    private static void editConsumption(final Activity a,final Runnable done){
        final String id=Garage.active(a),model=Prefs.carModel(a),details=Prefs.carDetails(a);final int fuel=Prefs.fuel(a);
        double value=Prefs.consumption(a);
        Ui.askNumber(a,"Consumo "+Fuel.NAMES[fuel],(ConsumptionPlan.catalog(Prefs.carSource(a))?Prefs.consumptionDescription(a,fuel):consumptionLabel(Prefs.carSource(a)))+". I valori omologati possono essere molto inferiori a quelli reali. Per autonomia e costi inserisci un consumo misurato o una stima prudenziale.",unit(fuel)+"/100 km",value>0?Fuel.n1(value):"",50,n->{
            if(same(a,id,model,details,fuel)&&n>0&&n<=50){Prefs.setConsumption(a,n);FuelWidgets.redraw(a);done.run();}
        });
    }
    static void changeFuel(final Activity a,final int fuel,final Runnable done){
        if(fuel<0||fuel>=Fuel.NAMES.length)return;
        if(!Prefs.carModel(a).isEmpty()&&!Prefs.supportsFuel(a,fuel)){android.widget.Toast.makeText(a,"Carburante non previsto dal profilo auto. Modifica il veicolo nel Garage.",android.widget.Toast.LENGTH_LONG).show();return;}
        fillMissing(a);
        final int old=Prefs.fuel(a);if(old==fuel){done.run();return;}
        final String id=Garage.active(a),model=Prefs.carModel(a),details=Prefs.carDetails(a);
        if(model.isEmpty()||Prefs.consumptionFor(a,fuel)>0){
            Prefs.setFuel(a,fuel);fillMissing(a);FuelWidgets.redraw(a);done.run();return;
        }
        final android.app.ProgressDialog progress=new android.app.ProgressDialog(a);
        progress.setMessage("Verifico il consumo della variante…");progress.setIndeterminate(true);progress.setCancelable(true);
        final Thread lookup=new Thread(()->{
            recoverCatalogConsumption(a.getApplicationContext(),id,model,details);
            boolean cancelled=Thread.currentThread().isInterrupted();
            a.runOnUiThread(()->{
                if(a.isFinishing()||a.isDestroyed())return;progress.dismiss();
                if(cancelled||!same(a,id,model,details,old))return;
                if(Prefs.consumptionFor(a,fuel)>0){Prefs.setFuel(a,fuel);fillMissing(a);FuelWidgets.redraw(a);done.run();return;}
                Ui.askNumber(a,"Consumo "+Fuel.NAMES[fuel],"Nessun consumo trovato per la variante e il carburante esatti. Inserisci il valore dichiarato o misurato; l'altro serbatoio resta invariato.",unit(fuel)+"/100 km","",50,n->{
                    if(n>0&&n<=50&&same(a,id,model,details,old)){Prefs.setFuel(a,fuel);Prefs.setConsumption(a,n);fillMissing(a);FuelWidgets.redraw(a);done.run();}
                });
            });
        },"fuel-consumption-match");
        progress.setOnCancelListener(d->lookup.interrupt());progress.show();lookup.start();
    }
    private static TankCatalog.Candidate official(Context c){
        TankCatalog.Candidate m=TankCatalog.manufacturerCandidate(Prefs.carModel(c),Prefs.carDetails(c),Prefs.fuel(c));
        if(m!=null)return m;
        return TankCatalog.manufacturerSuggestion(Prefs.carModel(c),Prefs.carDetails(c),Prefs.fuel(c));
    }
    static boolean tankConflict(Context c){return tankConflictFor(c,Prefs.fuel(c));}
    static boolean tankConflictFor(Context c,int fuel){
        if(Prefs.tankReviewedFor(c,fuel)||Prefs.tankCapacityFor(c,fuel)<=0)return false;
        TankCatalog.Candidate m=TankCatalog.manufacturerCandidate(Prefs.carModel(c),Prefs.carDetails(c),fuel);
        if(m==null)m=TankCatalog.manufacturerSuggestion(Prefs.carModel(c),Prefs.carDetails(c),fuel);
        return m!=null&&Math.abs(m.capacity-Prefs.tankCapacityFor(c,fuel))>.5;
    }
    static boolean consumptionConflictFor(Context c,int fuel){
        double official=officialConsumption(Prefs.carModel(c),Prefs.carDetails(c),fuel),saved=Prefs.rawConsumptionFor(c,fuel);
        return !Prefs.consumptionCheckedFor(c,fuel)&&official>0&&saved>0&&Math.abs(official-saved)>.5;
    }
    static void pickLevel(final Activity a,final int fuel,final Runnable done){
        final String id=Garage.active(a),model=Prefs.carModel(a),details=Prefs.carDetails(a);
        String[] labels=new String[21];for(int i=0;i<labels.length;i++)labels[i]=(i*5)+"%";
        int old=Prefs.fillLevelFor(a,fuel);
        Ui.choiceSheet(a,"Livello "+Fuel.NAMES[fuel],"Indica il livello reale prima di partire.",labels,null,null,old>=0&&old%5==0?old/5:-1,(d,n)->{
            if(n>=0&&n<=20&&id.equals(Garage.active(a))&&model.equals(Prefs.carModel(a))&&details.equals(Prefs.carDetails(a))){Prefs.setFillLevelFor(a,fuel,n*5);done.run();}
        });
    }
    // Returns false if an explicit user confirmation is needed. Never overwrite an existing tank silently.
    static boolean readyForTrip(final Activity a,final Runnable done){
        fillMissing(a);
        final String id=Garage.active(a),model=Prefs.carModel(a),details=Prefs.carDetails(a);final int fuel=Prefs.fuel(a);
        if(!model.isEmpty()&&!Prefs.supportsFuel(a,fuel)){chooseFuel(a,done);return false;}
        if(tankConflict(a)){
            final TankCatalog.Candidate m=official(a);final double old=Prefs.tankCapacity(a);
            Ui.choiceSheet(a,"Verifica serbatoio "+Fuel.NAMES[fuel],"Hai salvato "+Fuel.n1(old)+" "+unit(fuel)+". La scheda ufficiale di "+m.name+" indica "+Fuel.n1(m.capacity)+" "+unit(fuel)+". Usa il dato ufficiale solo se la versione coincide.",new String[]{"Usa "+Fuel.n1(m.capacity)+" "+unit(fuel),"Conferma il mio dato","Modifica capacità"},new String[]{m.source,"Se verificato sul manuale o impianto modificato","Inserisci il dato corretto"},null,-1,(d,n)->{
                if(!same(a,id,model,details,fuel))return;
                Runnable next=done;
                if(n==0||n==1){Prefs.confirmTankCapacity(a,n==0?m.capacity:old);FuelWidgets.redraw(a);next.run();}
                else if(n==2)tank(a,next);
            });
            return false;
        }
        if(consumptionConflict(a)){consumption(a,done);return false;}
        if(!(Prefs.consumption(a)>0)||!model.isEmpty()&&(TankCatalog.bifuelName(model)&&!Prefs.scopedConsumption(a)||Prefs.carSource(a).contains("da verificare"))){
            consumption(a,done);return false;
        }
        return true;
    }
    static void tank(final Activity a,final Runnable done){
        final String id=Garage.active(a),model=Prefs.carModel(a),details=Prefs.carDetails(a);final int fuel=Prefs.fuel(a);
        fillMissing(a);final List<TankCatalog.Candidate> list=TankCatalog.candidates(a,model,details,fuel);
        String[] names=new String[list.size()+1],desc=new String[names.length];
        for(int i=0;i<list.size();i++){names[i]=list.get(i).name;desc[i]=list.get(i).description();}
        names[list.size()]="Inserisci dal manuale";desc[list.size()]="Capacità utile del serbatoio in "+(fuel==3?"kg":"litri");
        Ui.choiceSheet(a,"Capacità serbatoio "+Fuel.NAMES[fuel],list.isEmpty()?"Nessuna capacità verificata nel catalogo per questa variante.": "Conferma solo la variante esatta. Fonte: "+TankCatalog.CREDIT,names,desc,null,-1,new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int n){
            if(!same(a,id,model,details,fuel))return;
            if(n<list.size()){final TankCatalog.Candidate item=list.get(n);double exact=TankCatalog.officialCapacity(model,details,fuel);if(exact>0&&!item.source.isEmpty()&&Math.abs(exact-item.capacity)<.01){Prefs.confirmTankCapacity(a,item.capacity);FuelWidgets.redraw(a);done.run();return;}Ui.choiceSheet(a,"Conferma capacità",item.name+" · "+item.description()+". Verifica che corrisponda al manuale della tua auto.",new String[]{"Conferma","Annulla"},null,null,-1,new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int k){if(k==0&&same(a,id,model,details,fuel)){Prefs.confirmTankCapacity(a,item.capacity);FuelWidgets.redraw(a);done.run();}}});}
            else Ui.askNumber(a,"Capacità serbatoio","Usa il dato indicato dal costruttore.",fuel==3?"kg":"L",Prefs.tankCapacity(a)>0?Fuel.n1(Prefs.tankCapacity(a)):"",250,new Ui.NumberCallback(){public void onNumber(double value){if(same(a,id,model,details,fuel)&&value>0&&value<=250){Prefs.confirmTankCapacity(a,value);FuelWidgets.redraw(a);done.run();}}});
        }});
    }
    static boolean same(Context a,String id,String name,String details,int fuel){return id.equals(Garage.active(a))&&name.equals(Prefs.carModel(a))&&details.equals(Prefs.carDetails(a))&&fuel==Prefs.fuel(a);}
    private static void officialSources(Activity a,Runnable back){
        Ui.choiceSheet(a,"Fonti ufficiali","Consulta la variante esatta; i consumi dichiarati non sono consumi reali.",new String[]{"VCA · consumi dichiarati","EEA · dati omologazione","Torna ai dati veicolo"},null,null,-1,(d,choice)->{
            if(choice==2){back.run();return;}
            String url=choice==0?"https://www.vehicle-certification-agency.gov.uk/fuel-consumption-co2/new-car-fuel-consumption/":"https://co2cars.apps.eea.europa.eu/";
            try{a.startActivity(new Intent(Intent.ACTION_VIEW,android.net.Uri.parse(url)));}catch(Exception ignored){}
        });
    }
    static void review(final Activity a,final Runnable done){review(a,done,()->{});}
    static void review(final Activity a,final Runnable done,final Runnable refreshed){
        fillMissing(a);double capacity=Prefs.tankCapacity(a),rate=TripOptions.rate(a);
        if(!Prefs.carModel(a).isEmpty()&&(capacity<=0||rate<=0&&TripOptions.year()==2026)&&!CatalogSync.recent(a)){
            final String id=Garage.active(a),model=Prefs.carModel(a),details=Prefs.carDetails(a);final int fuel=Prefs.fuel(a);
            CatalogSync.refresh(a,()->{if(same(a,id,model,details,fuel)){refreshed.run();review(a,done,refreshed);}else done.run();});return;
        }
        Ui.choiceSheet(a,Prefs.carModel(a),"Completa i dati del veicolo. Le corrispondenze non certe richiedono conferma. Scaricare un catalogo non garantisce di trovare la variante.",new String[]{"Capacità serbatoio "+Fuel.NAMES[Prefs.fuel(a)],"Consumo "+Fuel.NAMES[Prefs.fuel(a)],"Tariffa ACI","Aggiorna dati online","Consulta dati ufficiali","Continua"},new String[]{capacity>0?Fuel.n1(capacity)+(Prefs.fuel(a)==3?" kg":" L")+(tankConflict(a)?" · verifica dato in conflitto":" · salva o verifica"):"Dato mancante · cerca variante",Prefs.consumption(a)>0?Fuel.n1(Prefs.consumption(a))+" "+unit(Prefs.fuel(a))+"/100 km"+(consumptionConflict(a)?" · da verificare":""):"Dato da configurare",rate>0?TripOptions.format(rate)+" €/km · "+TripOptions.source(a):"Dato mancante · cerca corrispondenza","Scarica gli archivi aggiornati, se disponibili","VCA · EEA, verifica modello e variante","Usa i dati disponibili"},null,-1,new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int n){
            Runnable back=new Runnable(){public void run(){refreshed.run();review(a,done,refreshed);}};
            if(n==0)tank(a,back);else if(n==1)consumption(a,back);else if(n==2)TripOptions.aci(a,back);else if(n==3)refreshProfile(a,back);else if(n==4)officialSources(a,back);else done.run();
        }});
    }
}
