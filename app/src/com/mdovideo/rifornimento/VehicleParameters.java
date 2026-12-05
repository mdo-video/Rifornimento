package com.mdovideo.rifornimento;
import android.app.Activity;
import android.content.*;
import java.util.*;
final class VehicleParameters{
    static void fillMissing(Context c){
        if(Prefs.tankCapacity(c)>0||Prefs.carModel(c).isEmpty())return;
        String id=Garage.active(c),model=Prefs.carModel(c),details=Prefs.carDetails(c);int fuel=Prefs.fuel(c);
        double value=TankCatalog.lookup(c,model,details,fuel);
        if(value>0&&id.equals(Garage.active(c))&&model.equals(Prefs.carModel(c))&&details.equals(Prefs.carDetails(c))&&fuel==Prefs.fuel(c)&&Prefs.tankCapacity(c)<=0)Prefs.setTankCapacity(c,value);
    }
    private static String unit(int fuel){return fuel==3?"kg":"L";}
    static void consumption(final Activity a,final Runnable done){
        final String id=Garage.active(a),model=Prefs.carModel(a),details=Prefs.carDetails(a);final int fuel=Prefs.fuel(a);
        double value=Prefs.consumption(a);
        Ui.askNumber(a,"Consumo "+Fuel.NAMES[fuel],"Inserisci o conferma il consumo relativo a questa alimentazione, non quello dell'altro serbatoio.",unit(fuel)+"/100 km",value>0?Fuel.n1(value):"",50,n->{
            if(same(a,id,model,details,fuel)&&n>0&&n<=50){Prefs.setConsumption(a,n);FuelWidgets.redraw(a);done.run();}
        });
    }
    static void changeFuel(final Activity a,final int fuel,final Runnable done){
        if(fuel<0||fuel>=Fuel.NAMES.length)return;
        final int old=Prefs.fuel(a);if(old==fuel){done.run();return;}
        final String id=Garage.active(a),model=Prefs.carModel(a),details=Prefs.carDetails(a);
        if(model.isEmpty()||Prefs.consumptionFor(a,fuel)>0){
            Prefs.setFuel(a,fuel);fillMissing(a);FuelWidgets.redraw(a);done.run();return;
        }
        Ui.askNumber(a,"Consumo "+Fuel.NAMES[fuel],"Stai cambiando l'alimentazione usata per i calcoli dell'auto. Inserisci il consumo specifico; il valore dell'altra alimentazione resta salvato.",unit(fuel)+"/100 km","",50,n->{
            if(n>0&&n<=50&&same(a,id,model,details,old)){Prefs.setFuel(a,fuel);Prefs.setConsumption(a,n);fillMissing(a);FuelWidgets.redraw(a);done.run();}
        });
    }
    private static TankCatalog.Candidate official(Context c){
        TankCatalog.Candidate m=TankCatalog.manufacturerCandidate(Prefs.carModel(c),Prefs.carDetails(c),Prefs.fuel(c));
        if(m!=null)return m;
        return TankCatalog.manufacturerSuggestion(Prefs.carModel(c),Prefs.carDetails(c),Prefs.fuel(c));
    }
    static boolean tankConflict(Context c){
        if(Prefs.tankReviewed(c)||Prefs.tankCapacity(c)<=0)return false;
        TankCatalog.Candidate m=official(c);
        return m!=null&&Math.abs(m.capacity-Prefs.tankCapacity(c))>.5;
    }
    // Returns false if an explicit user confirmation is needed. Never overwrite an existing tank silently.
    static boolean readyForTrip(final Activity a,final Runnable done){
        fillMissing(a);
        final String id=Garage.active(a),model=Prefs.carModel(a),details=Prefs.carDetails(a);final int fuel=Prefs.fuel(a);
        if(tankConflict(a)){
            final TankCatalog.Candidate m=official(a);final double old=Prefs.tankCapacity(a);
            Ui.choiceSheet(a,"Verifica serbatoio "+Fuel.NAMES[fuel],"Hai salvato "+Fuel.n1(old)+" "+unit(fuel)+". La scheda ufficiale di "+m.name+" indica "+Fuel.n1(m.capacity)+" "+unit(fuel)+". Usa il dato ufficiale solo se la versione coincide.",new String[]{"Usa "+Fuel.n1(m.capacity)+" "+unit(fuel),"Conferma il mio dato","Modifica capacità"},new String[]{m.source,"Se verificato sul manuale o impianto modificato","Inserisci il dato corretto"},null,-1,(d,n)->{
                if(!same(a,id,model,details,fuel))return;
                Runnable next=()->{if(!Prefs.scopedConsumption(a)||Prefs.carSource(a).contains("da verificare"))consumption(a,done);else done.run();};
                if(n==0||n==1){Prefs.confirmTankCapacity(a,n==0?m.capacity:old);FuelWidgets.redraw(a);next.run();}
                else if(n==2)tank(a,next);
            });
            return false;
        }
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
        Ui.choiceSheet(a,"Capacità serbatoio",list.isEmpty()?"Nessuna capacità verificata nel catalogo per questa variante.": "Conferma solo la variante esatta. Fonte: "+TankCatalog.CREDIT,names,desc,null,-1,new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int n){
            if(!same(a,id,model,details,fuel))return;
            if(n<list.size()){final TankCatalog.Candidate item=list.get(n);Ui.choiceSheet(a,"Conferma capacità",item.name+" · "+item.description()+". Verifica che corrisponda al manuale della tua auto.",new String[]{"Conferma","Annulla"},null,null,-1,new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int k){if(k==0&&same(a,id,model,details,fuel)){Prefs.confirmTankCapacity(a,item.capacity);FuelWidgets.redraw(a);done.run();}}});}
            else Ui.askNumber(a,"Capacità serbatoio","Usa il dato indicato dal costruttore.",fuel==3?"kg":"L",Prefs.tankCapacity(a)>0?Fuel.n1(Prefs.tankCapacity(a)):"",250,new Ui.NumberCallback(){public void onNumber(double value){if(same(a,id,model,details,fuel)&&value>0&&value<=250){Prefs.confirmTankCapacity(a,value);FuelWidgets.redraw(a);done.run();}}});
        }});
    }
    static boolean same(Context a,String id,String name,String details,int fuel){return id.equals(Garage.active(a))&&name.equals(Prefs.carModel(a))&&details.equals(Prefs.carDetails(a))&&fuel==Prefs.fuel(a);}
    static void review(final Activity a,final Runnable done){
        fillMissing(a);double capacity=Prefs.tankCapacity(a),rate=TripOptions.rate(a);
        if(!Prefs.carModel(a).isEmpty()&&(capacity<=0||rate<=0&&TripOptions.year()==2026)&&!CatalogSync.recent(a)){
            final String id=Garage.active(a),model=Prefs.carModel(a),details=Prefs.carDetails(a);final int fuel=Prefs.fuel(a);
            CatalogSync.refresh(a,()->{if(same(a,id,model,details,fuel))review(a,done);else done.run();});return;
        }
        Ui.choiceSheet(a,Prefs.carModel(a),"Completa i dati del veicolo. Le corrispondenze non certe richiedono conferma.",new String[]{"Capacità serbatoio","Consumo "+Fuel.NAMES[Prefs.fuel(a)],"Tariffa ACI","Aggiorna dati online","Continua"},new String[]{capacity>0?Fuel.n1(capacity)+(Prefs.fuel(a)==3?" kg":" L")+(tankConflict(a)?" · verifica dato in conflitto":" · salva o verifica"):"Dato mancante · cerca variante",Prefs.consumption(a)>0?Fuel.n1(Prefs.consumption(a))+" "+unit(Prefs.fuel(a))+"/100 km":"Dato da configurare",rate>0?TripOptions.format(rate)+" €/km · "+TripOptions.source(a):"Dato mancante · cerca corrispondenza","Scarica gli archivi aggiornati, se disponibili","Usa i dati disponibili"},null,-1,new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int n){
            Runnable back=new Runnable(){public void run(){review(a,done);}};
            if(n==0)tank(a,back);else if(n==1)consumption(a,back);else if(n==2)TripOptions.aci(a,back);else if(n==3)CatalogSync.refresh(a,back);else done.run();
        }});
    }
}
