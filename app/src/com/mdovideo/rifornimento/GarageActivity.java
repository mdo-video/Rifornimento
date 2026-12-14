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
    private final android.os.Handler obdUi=new android.os.Handler(android.os.Looper.getMainLooper());
    private String obdKey="";
    private final Runnable obdTick=new Runnable(){public void run(){String id=Garage.active(GarageActivity.this);String key=id+"|"+Prefs.fillLevel(GarageActivity.this)+"|"+ObdAutoService.garageKm(GarageActivity.this,id).label()+"|"+ObdAutoService.garageKm(GarageActivity.this,id).at+"|"+ObdAutoService.summary(GarageActivity.this,id);if(!key.equals(obdKey)){obdKey=key;build();}obdUi.postDelayed(this,1500L);}};
    @Override protected void onCreate(Bundle b){super.onCreate(b);}
    @Override protected void onPause(){obdUi.removeCallbacks(obdTick);super.onPause();}
    @Override protected void onResume(){
        super.onResume();build();completeActive();obdUi.removeCallbacks(obdTick);obdUi.post(obdTick);
        android.content.SharedPreferences migration=getSharedPreferences("profile_refresh",0);
        if(!migration.getBoolean("photo_v13_attempted",false)){
            migration.edit().putBoolean("photo_v13_attempted",true).apply();
            CarPhoto.refreshGarage(this,false,()->build());
        }
    }
    private void completeActive(){
        final String id=Garage.active(this);if(Prefs.carModel(this).isEmpty())return;
        VehicleParameters.completeAutomatically(this,id,()->{if(id.equals(Garage.active(this)))build();});
    }
    private void addVehicle(){
        Intent i=new Intent(this,SettingsActivity.class);i.putExtra(SettingsActivity.EXTRA_VEHICLE,true);i.putExtra(SettingsActivity.EXTRA_ADD,true);startActivity(i);
    }
    private void manage(){
        Intent i=new Intent(this,SettingsActivity.class);i.putExtra(SettingsActivity.EXTRA_VEHICLE,true);startActivity(i);
    }
    private Button action(String label,int icon,int style,Runnable run){
        Button b=Ui.button(this,label,style);if(icon!=0)Ui.icon(b,icon);b.setOnClickListener(v->run.run());return b;
    }
    private void row(LinearLayout parent,int icon,String title,String description,Runnable run){
        TextView chevron=Ui.text(this,"›",22,Ui.MUTED);
        LinearLayout item=Ui.settingRow(this,icon,title,description,0,chevron,v->run.run());
        Ui.plainRow(item);parent.addView(item,Ui.wide(this,0));
    }
    private String vehicleSubtitle(String id){
        android.content.SharedPreferences profile=Garage.profile(this,id);
        String model=profile.getString("car","");
        int fuel=Math.max(0,Math.min(3,profile.getInt("fuel",0)));
        int factory=Prefs.declaredFuel(model,profile.getInt("factory_fuel_v1",fuel));
        String type=factory>=2?"Benzina + "+Fuel.NAMES[factory]:Fuel.NAMES[factory];
        String details=profile.getString("carDetails","");
        return model.isEmpty()?"Profilo da configurare":(details.isEmpty()?type:details+" · "+type);
    }
    private void switchVehicle(String id){
        if(id.equals(Garage.active(this)))return;
        if(Garage.select(this,id)){ObdAutoService.sync(this);build(false);completeActive();}
        else error("Cambio auto non riuscito");
    }
    private boolean showAllVehicles,vehiclePickerOpen,advancedOpen;
    private void vehiclePicker(LinearLayout parent,String activeId){
        LinearLayout card=Ui.card(this);
        LinearLayout head=Ui.row(this);
        LinearLayout title=Ui.column(this);
        title.addView(Ui.heading(this,"Le tue automobili",18));
        List<String> ids=Garage.ids(this);
        title.addView(Ui.text(this,ids.size()+" / "+Garage.slots(this)+" posti occupati",13,Ui.MUTED),Ui.wide(this,3));
        head.addView(title,new LinearLayout.LayoutParams(0,-2,1));
        Button manageButton=action("Gestisci",R.drawable.i_settings,Ui.TEXT_ONLY,()->manage());
        manageButton.setContentDescription("Gestisci garage");head.addView(manageButton);
        card.addView(head);
        List<String> preview=new ArrayList<String>(ids);
        // Keep the list stable for small garages; always show the active car for larger garages.
        if(preview.size()>5&&!showAllVehicles){preview.remove(activeId);preview.add(0,activeId);preview=new ArrayList<String>(preview.subList(0,3));}
        for(String id:preview){
            final boolean selected=id.equals(activeId);
            LinearLayout item=Ui.row(this);
            item.setMinimumHeight(Ui.dp(this,58));item.setPadding(Ui.dp(this,10),Ui.dp(this,8),Ui.dp(this,10),Ui.dp(this,8));
            android.graphics.drawable.GradientDrawable surface=Ui.shape(this,selected?Ui.PRIMARY_CONTAINER:Ui.CONTAINER,14);
            if(selected)surface.setStroke(Ui.dp(this,1),Ui.ACCENT);
            item.setBackground(Ui.ripple(surface,Ui.shape(this,android.graphics.Color.WHITE,14)));
            ImageView image=new ImageView(this);image.setImageResource(R.drawable.i_car);image.setColorFilter(selected?Ui.ACCENT:Ui.MUTED);image.setBackground(Ui.shape(this,Ui.CONTAINER_HIGHEST,8));image.setPadding(Ui.dp(this,10),Ui.dp(this,6),Ui.dp(this,10),Ui.dp(this,6));image.setOnClickListener(v->switchVehicle(id));
            item.addView(image,new LinearLayout.LayoutParams(Ui.dp(this,64),Ui.dp(this,44)));
            android.content.SharedPreferences profile=Garage.profile(this,id);
            LinearLayout labels=Ui.column(this);labels.setPadding(Ui.dp(this,12),0,Ui.dp(this,8),0);
            labels.addView(Ui.heading(this,Ui.shortVehicle(Garage.title(this,id)),15));
            labels.addView(Ui.text(this,vehicleSubtitle(id),12,Ui.MUTED),Ui.wide(this,3));
            TextView photoStatus=Ui.text(this,"",11,Ui.MUTED);photoStatus.setVisibility(View.GONE);labels.addView(photoStatus,Ui.wide(this,3));
            CarPhoto.bind(this,image,id,profile.getString("car",""),profile.getString("carDetails",""),photoStatus);
            item.addView(labels,new LinearLayout.LayoutParams(0,-2,1));
            if(selected){ImageView tick=new ImageView(this);tick.setImageResource(R.drawable.i_check);tick.setColorFilter(Ui.ACCENT);item.addView(tick,new LinearLayout.LayoutParams(Ui.dp(this,22),Ui.dp(this,22)));}
            else item.addView(Ui.text(this,"›",22,Ui.MUTED));
            item.setSelected(selected);item.setFocusable(true);
            item.setContentDescription(Garage.title(this,id)+(selected?", automobile attiva":", cambia automobile"));
            item.setOnClickListener(v->switchVehicle(id));card.addView(item,Ui.wide(this,6));
        }
        if(ids.size()>5)card.addView(action(showAllVehicles?"Mostra meno":"Mostra tutte ("+ids.size()+")",R.drawable.i_car,Ui.TEXT_ONLY,()->{showAllVehicles=!showAllVehicles;build();}),Ui.wide(this,4));
        if(ids.size()<Garage.MAX_SLOTS||Prefs.carModel(this).isEmpty())card.addView(action("Aggiungi automobile",R.drawable.i_add,Ui.OUTLINED,()->addVehicle()),Ui.wide(this,8));
        // Bulk refresh is available in Gestisci garage > Gestione avanzata.
        parent.addView(card);
    }
    private void build(){build(true);}
    private void build(boolean preserveScroll){
        int oldScroll=0;
        if(preserveScroll&&layoutPage!=null&&layoutPage.content.getParent() instanceof ScrollView)oldScroll=((ScrollView)layoutPage.content.getParent()).getScrollY();
        final String id=Garage.active(this);
        Ui.Page p=Ui.page(this,"Garage",false);p.setNavigation(0);LinearLayout c=p.content;
        LinearLayout[] panes=Ui.split(c,.47f);LinearLayout left=panes[0],right=panes[1];
        LinearLayout activeCard=Ui.card(this);LinearLayout allCars=Ui.column(this);allCars.setVisibility(vehiclePickerOpen?View.VISIBLE:View.GONE);row(activeCard,R.drawable.i_car,"Automobile attiva",Ui.shortVehicle(Prefs.carModel(this)),()->{vehiclePickerOpen=!vehiclePickerOpen;allCars.setVisibility(vehiclePickerOpen?View.VISIBLE:View.GONE);});left.addView(activeCard);left.addView(allCars);vehiclePicker(allCars,id);
        if(Prefs.carModel(this).isEmpty()){
            left.addView(Ui.text(this,"Configura l'automobile per visualizzare autonomia, consumi e scadenze.",14,Ui.MUTED),Ui.wide(this,12));
            left.addView(action("Configura auto",R.drawable.i_add,Ui.FILLED,()->addVehicle()),Ui.wide(this,8));return;
        }
        VehicleParameters.fillKnown(this);
        int[] fuels=Prefs.supportedFuels(this);
        boolean dual=fuels.length>1;
        LinearLayout advanced=Ui.column(this);advanced.setVisibility(advancedOpen?View.VISIBLE:View.GONE);
        LinearLayout photoCard=Ui.card(this);
        ImageView preview=new ImageView(this);preview.setImageResource(R.drawable.i_car);preview.setColorFilter(Ui.MUTED);preview.setScaleType(ImageView.ScaleType.CENTER_CROP);
        preview.setBackground(Ui.shape(this,Ui.CONTAINER_HIGHEST,12));preview.setClipToOutline(true);
        photoCard.addView(preview,new LinearLayout.LayoutParams(-1,Ui.dp(this,170)));
        TextView activePhotoStatus=Ui.text(this,"",12,Ui.MUTED);activePhotoStatus.setVisibility(View.GONE);
        CarPhoto.bind(this,preview,id,Prefs.carModel(this),Prefs.carDetails(this),activePhotoStatus);
        photoCard.addView(Ui.heading(this,Ui.shortVehicle(Prefs.carModel(this)),20),Ui.wide(this,10));
        photoCard.addView(Ui.text(this,vehicleSubtitle(id),13,Ui.MUTED),Ui.wide(this,4));
        photoCard.addView(activePhotoStatus,Ui.wide(this,4));
        advanced.addView(photoCard);
        LinearLayout state=Ui.hero(this);
        int combined=dual?Prefs.combinedRange(this):Prefs.rangeKm(this);
        state.addView(Ui.text(this,dual?"Autonomia totale":"Autonomia stimata",14,Ui.MUTED));
        state.addView(Ui.value(this,combined<0?"— km":(dual&&!Prefs.completeRange(this)?"≥ ":"")+combined+" km",true),Ui.wide(this,4));
        if(dual&&!Prefs.completeRange(this))state.addView(Ui.text(this,"Stima parziale: alcuni dati non sono disponibili.",12,Ui.MUTED),Ui.wide(this,4));
        if(combined==0)state.addView(Ui.text(this,"Autonomia esaurita secondo i dati inseriti.",13,Ui.DANGER),Ui.wide(this,4));
        for(int f:fuels){int level=Prefs.fillLevelFor(this,f);LinearLayout line=Ui.row(this);line.addView(Ui.text(this,Fuel.NAMES[f],14,Ui.TEXT),new LinearLayout.LayoutParams(0,-2,1));line.addView(Ui.text(this,level<0?"—":level+"%",13,Ui.MUTED));state.addView(line,Ui.wide(this,8));state.addView(Ui.meter(this,level,f==0&&dual?Ui.WARNING:Ui.ACCENT),new LinearLayout.LayoutParams(-1,Ui.dp(this,8)));}
        left.addView(state,Ui.wide(this,12));
        LinearLayout obd=Ui.card(this);
        row(obd,R.drawable.i_car,"Diagnostica OBD",ObdAutoService.summary(this,id),()->startActivity(new Intent(this,ObdActivity.class)));
        advanced.addView(obd,Ui.wide(this,8));
        Ui.section(advanced,dual?"Serbatoi":"Serbatoio");
        LinearLayout tanks=Ui.card(this);
        tanks.addView(Ui.text(this,"Tocca un serbatoio per aggiornare il livello.",13,Ui.MUTED));
        for(int i=0;i<fuels.length;i++){
            final int fuel=fuels[i];
            double cap=Prefs.tankCapacityFor(this,fuel),cons=Prefs.consumptionFor(this,fuel);
            int level=Prefs.fillLevelFor(this,fuel),range=Prefs.rangeFor(this,fuel);
            String unit=fuel==3?" kg":" L";
            if(i>0)Ui.rule(tanks,4);
            LinearLayout tank=Ui.column(this);
            tank.setPadding(0,Ui.dp(this,10),0,Ui.dp(this,10));
            tank.setBackground(Ui.ripple(null,Ui.shape(this,android.graphics.Color.WHITE,12)));
            LinearLayout head=Ui.row(this);
            ImageView glyph=new ImageView(this);glyph.setImageResource(R.drawable.i_fuel);glyph.setColorFilter(Ui.fuelColor(fuel));
            head.addView(glyph,new LinearLayout.LayoutParams(Ui.dp(this,24),Ui.dp(this,24)));
            LinearLayout labels=Ui.column(this);labels.setPadding(Ui.dp(this,10),0,Ui.dp(this,8),0);
            labels.addView(Ui.heading(this,Fuel.NAMES[fuel],16));
            labels.addView(Ui.heading(this,cap>0?Fuel.n1(cap)+unit+" · capacità totale":"Capacità non disponibile",15),Ui.wide(this,4));
            if(dual)labels.addView(Ui.text(this,range>=0?range+" km stimati":"Autonomia non disponibile",13,Ui.MUTED),Ui.wide(this,3));
            head.addView(labels,new LinearLayout.LayoutParams(0,-2,1));
            LinearLayout rightValue=Ui.column(this);rightValue.setGravity(android.view.Gravity.END);
            rightValue.addView(Ui.heading(this,level<0?"—":level+"%",20));
            if(level==0)rightValue.addView(Ui.text(this,"Vuoto",12,Ui.WARNING),Ui.wide(this,3));
            else if(level<0)rightValue.addView(Ui.text(this,"Da impostare",12,Ui.MUTED),Ui.wide(this,3));
            head.addView(rightValue);
            TextView arrow=Ui.text(this,"›",22,Ui.MUTED);arrow.setPadding(Ui.dp(this,10),0,0,0);head.addView(arrow);
            tank.addView(head);
            if(level>=0){
                View progress=Ui.meter(this,level,level<=15?Ui.WARNING:Ui.ACCENT);
                LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,Ui.dp(this,8));lp.topMargin=Ui.dp(this,8);tank.addView(progress,lp);
            }
            tank.addView(Ui.text(this,cons>0?"Consumo "+Fuel.n1(cons)+unit+"/100 km":"Consumo da configurare",12,Ui.MUTED),Ui.wide(this,7));
            if(cons>0)tank.addView(Ui.text(this,ConsumptionPlan.catalog(Prefs.consumptionSourceFor(this,fuel))?Prefs.consumptionDescription(this,fuel):VehicleParameters.consumptionLabel(Prefs.consumptionSourceFor(this,fuel)),12,Ui.MUTED),Ui.wide(this,4));
            if(VehicleParameters.tankConflictFor(this,fuel)||VehicleParameters.consumptionConflictFor(this,fuel))tank.addView(Ui.text(this,"Dati da verificare",13,Ui.WARNING),Ui.wide(this,4));
            tank.setFocusable(true);tank.setContentDescription(Fuel.NAMES[fuel]+", "+(level<0?"livello non registrato":level+" percento")+", "+(range<0?"autonomia non disponibile":range+" km stimati")+", aggiorna livello");
            tank.setOnClickListener(v->VehicleParameters.pickLevel(this,fuel,()->build()));
            tanks.addView(tank,Ui.wide(this,4));
        }
        advanced.addView(tanks);
        if(dual){
            LinearLayout selection=Ui.card(this);
            row(selection,R.drawable.i_locate,"Carburante da cercare",Fuel.NAMES[Prefs.fuel(this)],()->VehicleParameters.chooseFuel(this,()->build()));
            selection.addView(Ui.text(this,"Per confrontare i distributori. Non cambia l'alimentazione reale dell'auto.",12,Ui.MUTED),Ui.wide(this,2));
            advanced.addView(selection,Ui.wide(this,10));
        }
        double aci=TripOptions.cachedRate(this);
        LinearLayout technical=Ui.card(this);
        row(technical,R.drawable.i_euro,"Tariffa ACI",aci>0?TripOptions.format(aci)+" €/km · "+TripOptions.source(this):"Non trovata · facoltativa per viaggi",()->TripOptions.aci(this,()->build()));
        Ui.rule(technical,0);
        row(technical,R.drawable.i_settings,"Dati automobile","Consumi, serbatoi e variante",()->VehicleParameters.review(this,()->build(),()->build()));
        Ui.rule(technical,0);
        row(technical,R.drawable.i_refresh,"Aggiorna dati online","Archivi serbatoi e ACI · verifica consumi",()->VehicleParameters.refreshProfile(this,()->build()));
        advanced.addView(technical,Ui.wide(this,10));
        Ui.section(right,"Utilizzo");
        LinearLayout usage=Ui.card(this);
        ObdAutoService.GarageKm km=ObdAutoService.garageKm(this,id);
        row(usage,R.drawable.i_trend,"Chilometraggio",km.label(),()->mileage(id));
        int alerts=Maintenance.alerts(this,id,LocalDate.now());Ui.rule(usage,0);row(usage,R.drawable.i_check,"Manutenzione",alerts+" interventi da eseguire",()->{Intent i=new Intent(this,MaintenanceActivity.class);i.putExtra("vehicle",id);startActivity(i);});right.addView(usage);
        LinearLayout extraUsage=Ui.card(this);
        if(km.km>=0||VehicleCare.odometer(this,id)>=0)row(extraUsage,R.drawable.i_history,"Registro chilometraggio","Letture precedenti e ultima stima",()->readings(id));
        List<History.Entry> entries=Prefs.history(this);double month=History.month(entries,System.currentTimeMillis(),0);
        row(extraUsage,R.drawable.i_euro,"Spese carburante",Fuel.e2(month)+" € questo mese · Apri storico",()->startActivity(new Intent(this,HistoryActivity.class)));
        row(extraUsage,R.drawable.i_euro,"Costi di possesso","Spese annuali e costo per km",()->{Intent i=new Intent(this,ProfessionalActivity.class);i.putExtra("vehicle",id);startActivity(i);});
        row(extraUsage,R.drawable.i_route,"Trasferte professionali","Registro e rimborsi chilometrici",()->{Intent i=new Intent(this,ProfessionalActivity.class);i.putExtra("vehicle",id);i.putExtra("trips",true);startActivity(i);});
        advanced.addView(extraUsage,Ui.wide(this,8));
        Ui.section(right,"Scadenze");
        LinearLayout due=Ui.card(this);
        int[] dueIcons={R.drawable.i_euro,R.drawable.i_check,R.drawable.i_history};
        for(int j=0;j<VehicleCare.DUE.length;j++){
            final int index=j;String d=VehicleCare.due(this,id,VehicleCare.DUE[j]);
            if(j>0)Ui.rule(due,0);
            row(due,dueIcons[j],VehicleCare.LABELS[j],dueText(d),()->date(id,index));
        }
        due.addView(Ui.text(this,"Date inserite da te · nessuna notifica automatica",12,Ui.MUTED),Ui.wide(this,8));
        right.addView(due);
        Button more=action("Dati auto, serbatoi e strumenti",0,Ui.TEXT_ONLY,()->{advancedOpen=!advancedOpen;advanced.setVisibility(advancedOpen?View.VISIBLE:View.GONE);});
        right.addView(more,Ui.wide(this,12));right.addView(advanced);
        final int restoreY=oldScroll;
        if(restoreY>0){ScrollView scroll=(ScrollView)c.getParent();scroll.post(()->scroll.scrollTo(0,restoreY));}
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
    private void mileage(final String id){
        if(!id.equals(Garage.active(this)))return;
        ObdAutoService.GarageKm km=ObdAutoService.garageKm(this,id);
        LinearLayout panel=new LinearLayout(this);panel.setOrientation(LinearLayout.VERTICAL);panel.setPadding(Ui.dp(this,20),Ui.dp(this,8),Ui.dp(this,20),0);
        panel.addView(Ui.heading(this,km.label(),21));
        if(km.at>0)panel.addView(Ui.text(this,"Ultima rilevazione: "+new SimpleDateFormat("dd/MM HH:mm:ss",Locale.ITALY).format(new Date(km.at)),13,Ui.MUTED),Ui.wide(this,6));
        boolean fiat=ObdAutoService.fiatEligible(this);
        if(fiat){
            Double raw=FiatOdometer.reportKm(ObdAutoService.fiatReport(this,id));
            Double offset=FiatOdometer.calibrationOffset(ObdAutoService.fiatComparison(this,id));
            if(raw!=null)panel.addView(Ui.text(this,String.format(Locale.ITALY,"Dato OBD grezzo: %,.1f km",raw),14,Ui.MUTED));
            if(offset!=null)panel.addView(Ui.text(this,String.format(Locale.ITALY,"Correzione software: %,+.1f km",offset),14,Ui.MUTED));
            Switch enabled=new Switch(this);enabled.setText("Correzione OBD automatica");enabled.setChecked(ObdAutoService.fiatCalibrationEnabled(this,id));panel.addView(enabled,Ui.wide(this,8));
            enabled.setOnCheckedChangeListener((b,on)->{ObdAutoService.setFiatCalibrationEnabled(this,id,on);build();});
            panel.addView(Ui.text(this,"La stima si aggiorna durante le soste con OBD collegato. Non è una lettura diretta del quadro e non sostituisce le letture confermate nel registro.",12,Ui.MUTED),Ui.wide(this,8));
        }
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Chilometraggio").setView(panel).setNegativeButton("Chiudi",null).setPositiveButton("Inserisci da cruscotto",(d,w)->record(id)).create();
        if(fiat)dialog.setButton(DialogInterface.BUTTON_NEUTRAL,"Calibra / rileva OBD",(d,w)->new AlertDialog.Builder(this).setTitle("Rilevazione OBD").setMessage("Ad auto ferma, rileva il contatore oppure confronta una lettura recente con il cruscotto.").setPositiveButton("Rileva ora",(dd,ww)->{
            if(ObdAutoService.address(this,id).isEmpty()||!ObdAutoService.permitted(this)){startActivity(new Intent(this,ObdActivity.class));return;}
            ObdAutoService.requestFiatTest(this);Toast.makeText(this,"Rilevazione richiesta ad auto ferma.",Toast.LENGTH_LONG).show();
        }).setNeutralButton("Confronta",(dd,ww)->calibrateMileage(id)).setNegativeButton("Annulla",null).show());
        dialog.show();
    }
    private void calibrateMileage(final String id){
        String report=ObdAutoService.fiatReport(this,id);long at=ObdAutoService.fiatReportTime(this,id),age=System.currentTimeMillis()-at;
        if(FiatOdometer.reportKm(report)==null||at<=0||age<0||age>300000L){error("Serve una nuova rilevazione OBD ad auto ferma, entro cinque minuti.");return;}
        Ui.askNumber(this,"Calibra chilometraggio","Inserisci il totale effettivo del cruscotto. L'app calcola la differenza per questa auto.","km","",VehicleCare.MAX_KM,value->{
            if(value!=Math.floor(value)||!ObdAutoService.saveFiatComparison(this,id,(int)value,report,at)){error("Confronto non valido o scaduto.");return;}
            ObdAutoService.setFiatCalibrationEnabled(this,id,true);
            build();
        });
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
        ObdAutoService.GarageKm current=ObdAutoService.garageKm(this,id);
        if(current.estimated||"Cruscotto confermato".equals(current.source))b.append("Ultimo dato: ").append(current.label()).append("\n").append(fmt.format(new Date(current.at))).append("\n\nRegistro letture:\n");
        for(int i=values.size()-1;i>=Math.max(0,values.size()-30);i--){VehicleCare.Reading r=values.get(i);b.append(fmt.format(new Date(r.time))).append(" · ").append(String.format(Locale.ITALY,"%,d km",r.km)).append('\n');}
        new AlertDialog.Builder(this).setTitle("Ultime letture").setMessage(b.toString()).setNegativeButton("Chiudi",null).setNeutralButton("Correggi ultima",(d,w)->new AlertDialog.Builder(this).setTitle("Rimuovere l'ultima lettura?").setMessage("Le letture precedenti rimangono salvate.").setNegativeButton("Annulla",null).setPositiveButton("Rimuovi",(dd,ww)->{if(VehicleCare.undo(this,id))build();else error("Lettura non rimossa");}).show()).show();
    }
    private void error(String msg){Toast.makeText(this,msg,Toast.LENGTH_LONG).show();}
}
