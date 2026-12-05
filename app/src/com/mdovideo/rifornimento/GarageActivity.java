package com.mdovideo.rifornimento;

import android.app.*;
import android.content.*;
import android.os.Bundle;
import android.view.View;
import android.widget.*;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.text.SimpleDateFormat;
import java.util.*;

public class GarageActivity extends ThemedActivity {
    private static final String EXTRA_MANAGE="manage_garage";
    @Override protected void onCreate(Bundle b){super.onCreate(b);}
    @Override protected void onResume(){super.onResume();build();}
    private void manage(){
        Intent i=new Intent(this,SettingsActivity.class);i.putExtra(SettingsActivity.EXTRA_VEHICLE,true);startActivity(i);
    }
    private void button(LinearLayout c,String label,int style,final Runnable action){
        Button b=Ui.button(this,label,style);b.setOnClickListener(v->action.run());c.addView(b,Ui.wide(this,6));
    }
    private void row(LinearLayout c,int icon,String title,String description,final Runnable action){
        LinearLayout item=Ui.settingRow(this,icon,title,description,0,null,action==null?null:v->action.run());Ui.plainRow(item);c.addView(item,Ui.wide(this,4));
    }
    private void build(){
        final String id=Garage.active(this);
        Ui.Page p=Ui.page(this,"Garage",true);LinearLayout c=p.content;
        if(Prefs.carModel(this).isEmpty()){
            c.addView(Ui.text(this,"Aggiungi la tua automobile",21,Ui.TEXT));
            button(c,"Configura auto",Ui.FILLED,()->manage());return;
        }
        VehicleParameters.fillMissing(this);
        LinearLayout[] panes=Ui.split(c,.47f);LinearLayout left=panes[0],right=panes[1];
        left.addView(Ui.text(this,Garage.ids(this).size()+" auto · "+Garage.slots(this)+" posti",13,Ui.MUTED));
        LinearLayout active=Ui.hero(this);active.addView(Ui.text(this,"Auto attiva",13,Ui.MUTED));
        active.addView(Ui.heading(this,Ui.shortVehicle(Prefs.carModel(this)),24),Ui.wide(this,4));
        active.addView(Ui.text(this,Prefs.carDetails(this)+" · "+Prefs.factoryFuelLabel(this),13,Ui.MUTED));
        Ui.rule(active,14);
        for(final int fuel:Prefs.supportedFuels(this)){
            double cap=Prefs.tankCapacityFor(this,fuel),cons=Prefs.consumptionFor(this,fuel);int level=Prefs.fillLevelFor(this,fuel);
            boolean selected=fuel==Prefs.fuel(this);int range=selected?Prefs.rangeKm(this):Fuel.rangeKm(cap,level,cons);
            String unit=fuel==3?" kg":" L";
            LinearLayout tank=Ui.column(this);tank.addView(Ui.text(this,Fuel.NAMES[fuel]+(selected?" · In uso":""),16,selected?Ui.ACCENT:Ui.TEXT));
            tank.addView(Ui.value(this,range>=0?range+" km":"Da configurare",false),Ui.wide(this,4));
            tank.addView(Ui.text(this,"Autonomia stimata",12,Ui.MUTED));
            tank.addView(Ui.text(this,(level>=0?"Livello "+level+"%":"Livello non registrato")+(cap>0?" · Serbatoio "+Fuel.n1(cap)+unit:" · Capacità da verificare")+(cons>0?" · "+Fuel.n1(cons)+unit+"/100 km":" · Consumo da configurare"),13,Ui.MUTED),Ui.wide(this,3));
            if(selected&&(VehicleParameters.tankConflict(this)||VehicleParameters.consumptionConflict(this)))tank.addView(Ui.text(this,"Dati da verificare",13,Ui.DANGER));
            button(tank,"Livello "+Fuel.NAMES[fuel],Ui.TEXT_ONLY,()->VehicleParameters.pickLevel(this,fuel,()->build()));
            if(!selected)button(tank,"Usa "+Fuel.NAMES[fuel],Ui.TEXT_ONLY,()->VehicleParameters.changeFuel(this,fuel,()->build()));
            active.addView(tank,Ui.wide(this,12));Ui.rule(active,8);
        }
        double aci=TripOptions.rate(this);
        active.addView(Ui.text(this,aci>0?"ACI veicolo · "+TripOptions.format(aci)+" €/km · "+TripOptions.source(this):"ACI veicolo · da configurare",13,Ui.MUTED),Ui.wide(this,6));
        button(active,"Dati automobile",Ui.TEXT_ONLY,()->VehicleParameters.review(this,()->build(),()->build()));left.addView(active,Ui.wide(this,8));
        Ui.section(right,"Chilometraggio");LinearLayout odo=Ui.card(this);
        int km=VehicleCare.odometer(this,id);odo.addView(Ui.text(this,km>=0?String.format(Locale.ITALY,"%,d km",km):"Non registrato",25,Ui.ACCENT),Ui.wide(this,5));
        button(odo,"Aggiorna chilometraggio",Ui.OUTLINED,()->record(id));if(km>=0)button(odo,"Registro chilometraggio",Ui.TEXT_ONLY,()->readings(id));right.addView(odo,Ui.wide(this,8));
        List<History.Entry> entries=Prefs.history(this);double month=History.month(entries,System.currentTimeMillis(),0);
        Ui.section(right,"Spese carburante");LinearLayout expenses=Ui.card(this);expenses.addView(Ui.text(this,"Questo mese",13,Ui.MUTED));expenses.addView(Ui.text(this,Fuel.e2(month)+" €",23,Ui.TEXT),Ui.wide(this,4));
        expenses.addView(Ui.text(this,entries.size()+" rifornimenti registrati · solo importi con data nel mese",12,Ui.MUTED));
        button(expenses,"Apri storico",Ui.TEXT_ONLY,()->startActivity(new Intent(this,HistoryActivity.class)));right.addView(expenses,Ui.wide(this,8));
        Ui.section(right,"Scadenze");LinearLayout due=Ui.card(this);due.addView(Ui.text(this,"Date inserite da te · nessuna notifica automatica",12,Ui.MUTED));
        for(int j=0;j<VehicleCare.DUE.length;j++){final int index=j;String d=VehicleCare.due(this,id,VehicleCare.DUE[j]);row(due,R.drawable.i_history,VehicleCare.LABELS[j],dueText(d),()->date(id,index));}
        right.addView(due,Ui.wide(this,8));
        Ui.section(right,"Le tue automobili");
        for(final String vehicle:Garage.ids(this)){
            row(right,R.drawable.i_car,Garage.title(this,vehicle)+(vehicle.equals(id)?" · Attiva":""),Garage.detail(this,vehicle),vehicle.equals(id)?null:()->{
                if(Garage.select(this,vehicle)){VehicleParameters.fillMissing(this);build();}else error("Cambio auto non riuscito");
            });
        }
        button(right,"Gestisci garage",Ui.OUTLINED,()->manage());
    }
    private String dueText(String raw){
        if(raw.isEmpty())return "Imposta la data";
        LocalDate d=LocalDate.parse(raw);long days=ChronoUnit.DAYS.between(LocalDate.now(),d);
        return d.format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"))+" · "+(days<0?"Scaduta":days==0?"Oggi":days+" giorni");
    }
    private void date(final String id,final int index){
        String kind=VehicleCare.DUE[index],raw=VehicleCare.due(this,id,kind);
        LocalDate d=raw.isEmpty()?LocalDate.now():LocalDate.parse(raw);
        DatePickerDialog dialog=new DatePickerDialog(this,(view,y,m,day)->{
            if(VehicleCare.setDue(this,id,kind,LocalDate.of(y,m+1,day).toString()))build();else error("Data non salvata");
        },d.getYear(),d.getMonthValue()-1,d.getDayOfMonth());
        dialog.setTitle(VehicleCare.LABELS[index]);
        dialog.setButton(DialogInterface.BUTTON_NEUTRAL,"Rimuovi",(di,w)->{if(VehicleCare.setDue(this,id,kind,""))build();else error("Data non rimossa");});
        dialog.show();
    }
    private void record(final String id){
        int km=VehicleCare.odometer(this,id);
        Ui.askNumber(this,"Chilometraggio","Inserisci il totale indicato sul contachilometri, non la distanza del singolo viaggio.","km",km<0?"":Integer.toString(km),VehicleCare.MAX_KM,value->{
            if(value!=Math.floor(value)||!VehicleCare.record(this,id,(int)value,System.currentTimeMillis()))error("Valore non valido o inferiore all'ultima lettura. Per correggerla usa il registro.");else build();
        });
    }
    private void readings(final String id){
        List<VehicleCare.Reading> values=VehicleCare.readings(this,id);
        StringBuilder b=new StringBuilder();SimpleDateFormat fmt=new SimpleDateFormat("dd/MM/yyyy HH:mm",Locale.ITALY);
        for(int i=values.size()-1;i>=Math.max(0,values.size()-30);i--){VehicleCare.Reading r=values.get(i);b.append(fmt.format(new Date(r.time))).append(" · ").append(String.format(Locale.ITALY,"%,d km",r.km)).append('\n');}
        new AlertDialog.Builder(this).setTitle("Ultime letture").setMessage(b.toString()).setNegativeButton("Chiudi",null).setNeutralButton("Correggi ultima",(d,w)->new AlertDialog.Builder(this).setTitle("Rimuovere l'ultima lettura?").setMessage("Le letture precedenti rimangono salvate.").setNegativeButton("Annulla",null).setPositiveButton("Rimuovi",(dd,ww)->{if(VehicleCare.undo(this,id))build();else error("Lettura non rimossa");}).show()).show();
    }
    private void error(String msg){Toast.makeText(this,msg,Toast.LENGTH_LONG).show();}
}
