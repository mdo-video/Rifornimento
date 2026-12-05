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
    static void tank(final Activity a,final Runnable done){
        final String id=Garage.active(a),model=Prefs.carModel(a),details=Prefs.carDetails(a);final int fuel=Prefs.fuel(a);
        fillMissing(a);final List<TankCatalog.Candidate> list=TankCatalog.candidates(a,model,details,fuel);
        String[] names=new String[list.size()+1],desc=new String[names.length];
        for(int i=0;i<list.size();i++){names[i]=list.get(i).name;desc[i]=list.get(i).description();}
        names[list.size()]="Inserisci dal manuale";desc[list.size()]="Capacità utile del serbatoio in "+(fuel==3?"kg":"litri");
        Ui.choiceSheet(a,"Capacità serbatoio",list.isEmpty()?"Nessuna capacità verificata nel catalogo per questa variante.": "Conferma solo la variante esatta. Fonte: "+TankCatalog.CREDIT,names,desc,null,-1,new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int n){
            if(!same(a,id,model,details,fuel))return;
            if(n<list.size()){final TankCatalog.Candidate item=list.get(n);Ui.choiceSheet(a,"Conferma capacità",item.name+" · "+item.description()+". Verifica che corrisponda al manuale della tua auto.",new String[]{"Conferma","Annulla"},null,null,-1,new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int k){if(k==0&&same(a,id,model,details,fuel)){Prefs.setTankCapacity(a,item.capacity);done.run();}}});}
            else Ui.askNumber(a,"Capacità serbatoio","Usa il dato indicato dal costruttore.",fuel==3?"kg":"L",Prefs.tankCapacity(a)>0?Fuel.n1(Prefs.tankCapacity(a)):"",250,new Ui.NumberCallback(){public void onNumber(double value){if(same(a,id,model,details,fuel)&&value>0&&value<=250){Prefs.setTankCapacity(a,value);done.run();}}});
        }});
    }
    static boolean same(Context a,String id,String name,String details,int fuel){return id.equals(Garage.active(a))&&name.equals(Prefs.carModel(a))&&details.equals(Prefs.carDetails(a))&&fuel==Prefs.fuel(a);}
    static void review(final Activity a,final Runnable done){
        fillMissing(a);double capacity=Prefs.tankCapacity(a),rate=TripOptions.rate(a);
        if(!Prefs.carModel(a).isEmpty()&&(capacity<=0||rate<=0&&TripOptions.year()==2026)&&!CatalogSync.recent(a)){
            final String id=Garage.active(a),model=Prefs.carModel(a),details=Prefs.carDetails(a);final int fuel=Prefs.fuel(a);
            CatalogSync.refresh(a,()->{if(same(a,id,model,details,fuel))review(a,done);else done.run();});return;
        }
        Ui.choiceSheet(a,Prefs.carModel(a),"Completa i dati del veicolo. Le corrispondenze non certe richiedono conferma.",new String[]{"Capacità serbatoio","Tariffa ACI","Aggiorna dati online","Continua"},new String[]{capacity>0?Fuel.n1(capacity)+(Prefs.fuel(a)==3?" kg":" L")+" · salva o verifica":"Dato mancante · cerca variante",rate>0?TripOptions.format(rate)+" €/km · "+TripOptions.source(a):"Dato mancante · cerca corrispondenza","Scarica gli archivi aggiornati, se disponibili","Usa i dati disponibili"},null,-1,new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int n){
            Runnable back=new Runnable(){public void run(){review(a,done);}};
            if(n==0)tank(a,back);else if(n==1)TripOptions.aci(a,back);else if(n==2)CatalogSync.refresh(a,back);else done.run();
        }});
    }
}
