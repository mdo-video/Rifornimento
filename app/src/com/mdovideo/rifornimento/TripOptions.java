package com.mdovideo.rifornimento;
import android.app.Activity;
import android.content.*;
import android.net.Uri;
import java.util.*;
final class TripOptions {
    private static final String ACI="https://aci.gov.it/servizio/costi-chilometrici-di-esercizio/";
    private static final String TABLE="https://www.gazzettaufficiale.it/eli/id/2025/12/23/25A06822/SG";
    static int year(){return Calendar.getInstance().get(Calendar.YEAR);}
    static String format(double rate){return String.format(Locale.ITALY,"%.4f",rate);}
    static double suggestion(Activity a){
        if(year()!=2026||Prefs.fuel(a)!=0)return 0;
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
    static void aci(final Activity a,final Runnable changed){
        double current=rate(a);
        Ui.choiceSheet(a,"Tariffa chilometrica","Il servizio ACI per le trasferte aggiorna i costi settimanalmente. Verifica modello, percorrenza annua e accordi. La tabella annuale fringe benefit è solo un riferimento convenzionale.",new String[]{"Inserisci tariffa €/km","Consulta costi ACI","Tabella Gazzetta Ufficiale 2026"},new String[]{current>0?format(current)+" €/km · "+source(a):"Usa il costo del veicolo verificato","Servizio ufficiale per i rimborsi","Riferimento annuale convenzionale"},null,-1,new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int n){
            if(n==0){Ui.askNumber(a,"Tariffa ACI","Inserisci il costo chilometrico verificato per il veicolo. Verrà salvato per l'anno corrente.","€/km",rate(a)>0?format(rate(a)):"",20,new Ui.NumberCallback(){public void onNumber(double value){if(!Double.isFinite(value)||value<=0)return;Prefs.setAciRate(a,value);changed.run();}});}
            else try{a.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(n==1?ACI:TABLE)));}catch(Exception ignored){}
        }});
    }
}
