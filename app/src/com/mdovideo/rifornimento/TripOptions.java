package com.mdovideo.rifornimento;
import android.app.Activity;
import android.content.*;
import android.net.Uri;
import java.util.*;
final class TripOptions {
    private static final String ACI="https://aci.gov.it/servizio/costi-chilometrici-di-esercizio/";
    private static final String TABLE="https://aci.gov.it/servizio/fringe-benefit/";
    static int year(){return Calendar.getInstance().get(Calendar.YEAR);}
    static String format(double rate){return String.format(Locale.ITALY,"%.4f",rate);}
    static double suggestion(Activity a){
        if(year()!=2026)return 0;
        if(Prefs.aciReference(a)>0)return Prefs.aciReference(a);
        AciCatalog.Entry exact=AciCatalog.exact(AciCatalog.match(a));return exact==null?cachedSuggestion(a):exact.rate;
    }
    static double cachedRate(Activity a){double saved=Prefs.aciRate(a);return saved>0&&Prefs.aciYear(a)==year()?saved:cachedSuggestion(a);}
    private static double cachedSuggestion(Activity a){
        if(year()!=2026)return 0;
        if(Prefs.aciReference(a)>0)return Prefs.aciReference(a);
        if(Prefs.factoryFuel(a)!=0)return 0;
        String name=(Prefs.carModel(a)+" "+Prefs.carDetails(a)).toLowerCase(Locale.ROOT);
        if(name.contains("fiat")&&name.contains("panda")&&name.contains("twinair")&&(name.contains("0.9")||name.contains("0,9"))&&(name.contains("85 hp")||name.contains("85 cv")||name.contains("85cv"))&&name.contains("fwd")&&!name.contains("4x4")&&!name.contains("cross"))return .3540;
        return 0;
    }
    static double rate(Activity a){double saved=Prefs.aciRate(a);return saved>0&&Prefs.aciYear(a)==year()?saved:suggestion(a);}
    static String source(Activity a){return Prefs.aciRate(a)>0&&Prefs.aciYear(a)==year()?"Tariffa inserita "+year():"Tabella convenzionale 2026 · da confermare";}
    static void reserve(final Activity a,final Runnable changed){
        final int[] levels={15,20,25,30};
        Ui.choiceSheet(a,"Riserva minima","Da conservare prima di ogni sosta e a destinazione.",new String[]{"15%","20%","25%","30%"},new String[]{"Minimo consigliato","Margine aggiuntivo","Margine ampio","Massimo margine"},null,(Prefs.tripReserve(a)-15)/5,new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int n){Prefs.setTripReserve(a,levels[n]);changed.run();}});
    }
    static void chooseReference(final Activity a,final Runnable changed){if(year()==2026&&!CatalogSync.recent(a)&&AciCatalog.match(a).isEmpty()){final String id=Garage.active(a),model=Prefs.carModel(a),details=Prefs.carDetails(a);final int fuel=Prefs.fuel(a);CatalogSync.refresh(a,()->{if(VehicleParameters.same(a,id,model,details,fuel))chooseReference(a,model,changed);});return;}chooseReference(a,Prefs.carModel(a),changed); }
    private static void searchReference(final Activity a,final Runnable changed){
        final android.widget.EditText query=new android.widget.EditText(a);query.setSingleLine(true);query.setText(Prefs.carModel(a));
        new android.app.AlertDialog.Builder(a).setTitle("Cerca modello ACI").setView(query).setNegativeButton("Annulla",null).setPositiveButton("Cerca",new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int n){chooseReference(a,query.getText().toString().trim(),changed);}}).show();
    }
    private static void chooseReference(final Activity a,String query,final Runnable changed){
        List<AciCatalog.Entry> result=new ArrayList<AciCatalog.Entry>();try{if(year()==2026)result=AciCatalog.match(CatalogFiles.open(a,CatalogFiles.ACI),query,Prefs.carDetails(a),Prefs.factoryFuel(a));}catch(Exception ignored){}
        final List<AciCatalog.Entry> matches=result;
        if(matches.isEmpty()){
            Ui.choiceSheet(a,"Nessuna corrispondenza","Modello non trovato nell’archivio convenzionale disponibile, che può avere una copertura parziale. Non viene stimata una tariffa per un’auto diversa.",new String[]{"Cerca con un altro nome","Consulta tabelle ACI","Annulla"},null,null,-1,new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int n){if(n==0)searchReference(a,changed);else if(n==1)try{a.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(TABLE)));}catch(Exception ignored){}}});return;
        }
        String[] names=new String[matches.size()+1],details=new String[names.length];for(int i=0;i<matches.size();i++){names[i]=matches.get(i).name;details[i]=format(matches.get(i).rate)+" €/km";}names[matches.size()]="Cerca con un altro nome";details[matches.size()]="Se la variante esatta non compare";
        Ui.choiceSheet(a,"Corrispondenze ACI 2026","Conferma la versione "+Prefs.factoryFuelLabel(a)+". Tariffe annuali convenzionali, non costi settimanali.",names,details,null,-1,new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int n){if(n==matches.size()){searchReference(a,changed);return;}AciCatalog.Entry e=matches.get(n);Prefs.setAciReference(a,e.rate,e.name);changed.run();}});
    }
    static void aci(final Activity a,final Runnable changed){
        double current=rate(a);
        Ui.choiceSheet(a,"Tariffa chilometrica","Il servizio ACI per le trasferte aggiorna i costi settimanalmente. Verifica modello, percorrenza annua e accordi. La tabella annuale fringe benefit è solo un riferimento convenzionale.",new String[]{"Trova il veicolo in tabella ACI","Inserisci tariffa €/km","Consulta costi ACI","Tabelle annuali 2026"},new String[]{Prefs.carModel(a)+" · "+Prefs.factoryFuelLabel(a),"Costo effettivo verificato per la trasferta","Servizio ufficiale per i rimborsi","Riferimento annuale convenzionale"},null,-1,new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int n){
            if(n==0){chooseReference(a,changed);return;}
            if(n==1){Ui.askNumber(a,"Tariffa ACI","Inserisci il costo chilometrico verificato per il veicolo. Verrà salvato per l'anno corrente.","€/km",rate(a)>0?format(rate(a)):"",20,new Ui.NumberCallback(){public void onNumber(double value){if(!Double.isFinite(value)||value<=0)return;Prefs.setAciRate(a,value);changed.run();}});}
            else try{a.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(n==2?ACI:TABLE)));}catch(Exception ignored){}
        }});
    }
}
