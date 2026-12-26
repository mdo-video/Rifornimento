package com.mdovideo.rifornimento;

import android.app.Activity;
import android.content.Intent;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.Toast;

/** Impostazioni: una schermata a liste, tutta in Material 3. */
public class SettingsActivity extends ThemedActivity {

    static final String EXTRA_VEHICLE = "open_vehicle", EXTRA_ADD = "add_vehicle";
    private boolean quickVehicle,addingVehicle;
    private final java.util.Set<String> expanded=new java.util.HashSet<String>();

    private final Handler ui = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        quickVehicle = getIntent().getBooleanExtra(EXTRA_VEHICLE, false);
        build();
        if(state==null&&getIntent().getBooleanExtra(EXTRA_ADD,false))ui.post(()->beginAdd());
    }

    @Override protected void onResume(){super.onResume();if(!quickVehicle){build();final String id=Garage.active(this);VehicleParameters.completeAutomatically(this,id,()->{if(id.equals(Garage.active(this)))build();});}}

    private void vehicleSaved() {
        addingVehicle=false;VehicleParameters.fillKnown(this);FuelWidgets.redraw(this);
        if(!quickVehicle)VehicleParameters.completeAutomatically(this,Garage.active(this),()->build());
        finishVehicle();
    }
    private void finishVehicle(){
        if(quickVehicle)finish();else build();
    }

    private LinearLayout group(LinearLayout root,final String title,final String subtitle,int icon){
        final LinearLayout body=Ui.column(this);boolean open=expanded.contains(title);body.setVisibility(open?View.VISIBLE:View.GONE);
        body.setPadding(Ui.dp(this,12),Ui.dp(this,4),Ui.dp(this,4),Ui.dp(this,10));
        android.graphics.drawable.GradientDrawable bg=Ui.glass(this,Ui.CONTAINER,20);body.setBackground(bg);
        final android.widget.TextView arrow=Ui.text(this,open?"▴":"▾",20,Ui.MUTED);
        LinearLayout header=Ui.settingRow(this,icon,title,subtitle,0,arrow,null);
        header.setBackground(Ui.ripple(Ui.glass(this,Ui.CONTAINER,20),Ui.shape(this,android.graphics.Color.WHITE,20)));header.setMinimumHeight(Ui.dp(this,64));header.setPadding(Ui.dp(this,12),Ui.dp(this,8),Ui.dp(this,12),Ui.dp(this,8));
        if(header.getChildCount()>1&&header.getChildAt(1) instanceof LinearLayout){
            LinearLayout mid=(LinearLayout)header.getChildAt(1);if(mid.getChildCount()>0&&mid.getChildAt(0) instanceof android.widget.TextView)((android.widget.TextView)mid.getChildAt(0)).setTextSize(17);
        }
        header.setFocusable(true);header.setContentDescription(title+", "+subtitle+(open?", aperto":", chiuso"));
        header.setOnClickListener(v->{boolean show=body.getVisibility()!=View.VISIBLE;body.setVisibility(show?View.VISIBLE:View.GONE);arrow.setText(show?"▴":"▾");header.setContentDescription(title+", "+subtitle+(show?", aperto":", chiuso"));if(show)expanded.add(title);else expanded.remove(title);});
        root.addView(header,Ui.wide(this,root.getChildCount()>0?8:0));root.addView(body);return body;
    }
    private void styleGroups(LinearLayout root){
        for(int i=0;i<root.getChildCount();i++){
            View v=root.getChildAt(i);
            if(!(v instanceof LinearLayout))continue;
            LinearLayout body=(LinearLayout)v;
            if(body.getOrientation()!=LinearLayout.VERTICAL)continue;
            for(int j=0;j<body.getChildCount();j++){
                View child=body.getChildAt(j);
                if(child instanceof LinearLayout&&((LinearLayout)child).getOrientation()==LinearLayout.HORIZONTAL){LinearLayout row=(LinearLayout)child;Ui.plainRow(row);
                    if(row.getChildCount()>0&&row.getChildAt(0) instanceof android.widget.ImageView){android.widget.ImageView icon=(android.widget.ImageView)row.getChildAt(0);icon.setBackground(Ui.shape(this,Ui.PRIMARY_CONTAINER,12));icon.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(this,36),Ui.dp(this,36)));}
                }
            }
        }
    }
    private void build() {
        if(quickVehicle){buildGarageManagement();return;}
        final Activity a = this;
        Ui.Page page = Ui.page(this, "Impostazioni", quickVehicle);
        LinearLayout root = page.content;
        root.setPadding(Ui.dp(this, 16), Ui.dp(this, 8), Ui.dp(this, 16), Ui.dp(this, 24));

        
        LinearLayout[] panes=Ui.split(root,.5f);LinearLayout left=panes[0],right=panes[1];
        VehicleParameters.fillKnown(this);
        LinearLayout carGroup=group(left,"Automobile","Auto attiva e gestione del garage",R.drawable.i_car);
        vehicleGroup(carGroup);
        LinearLayout appearance=group(right,"Aspetto","Tema e colori",R.drawable.i_settings);
        appearance.addView(Ui.settingRow(this,R.drawable.i_settings,"Tema",Appearance.label(this),0,null,v->{
            Ui.choiceSheet(this,"Tema dell'app","Stesso layout e stesse funzioni in tutte le modalità.",new String[]{"Scuro","Chiaro","Automatico"},new String[]{"Palette scura attuale","Palette chiara ad alto contrasto","Segue il tema del sistema"},null,Appearance.mode(this),(d,n)->{
                if(Appearance.mode(this)!=n){Appearance.set(this,n);recreate();}
            });
        }),Ui.wide(this,4));
        appearance.addView(Ui.settingRow(this,R.drawable.i_settings,"Colore di accento",Appearance.accentLabel(this),0,null,v->{
            Ui.choiceSheet(this,"Colore di accento","Personalizza gli accenti del design MDO Fluid.",new String[]{"Verde menta","Blu","Lavanda"},null,null,Appearance.accent(this),(d,n)->{
                if(Appearance.accent(this)!=n){Appearance.setAccent(this,n);recreate();}
            });
        }),Ui.wide(this,4));
        // ---- Rifornimento ----
        LinearLayout col=group(left,"Rifornimento","Budget, spesa media e registro",R.drawable.i_fuel);
        col.addView(Ui.settingRow(this, R.drawable.i_euro, "Spesa media per il pieno",
                Fuel.e2(Prefs.budget(this)) + " € · " + Prefs.budgetSource(this), 0, null,
                new View.OnClickListener() {
                    public void onClick(View v) {
                        Ui.askNumber(a, "Spesa media per il pieno",
                                "Quanti euro metti di solito? Lo uso per calcolare quanti litri fai.",
                                "Euro", Fuel.n1(Prefs.manualEuros(a)), 500, new Ui.NumberCallback() {
                                    public void onNumber(double value) {
                                        Prefs.setManualEuros(a, value);
                                        build();
                                    }
                                });
                    }
                }), Ui.wide(this, 4));

        final Switch sw = Ui.toggle(this, Prefs.auto(this));
        col.addView(Ui.settingRow(this, R.drawable.i_history, "Calcolo automatico",
                "Dopo " + Prefs.AUTO_AFTER + " rifornimenti registrati uso la media degli ultimi " + Prefs.AUTO_AFTER,
                0, sw, new View.OnClickListener() {
                    public void onClick(View v) {
                        Prefs.setAuto(a, !Prefs.auto(a));
                        build();
                    }
                }), Ui.wide(this, 4));

        int n = Prefs.history(this).size();
        col.addView(Ui.settingRow(this, R.drawable.i_delete, "Cancella i rifornimenti registrati",
                n == 0 ? "Nessun rifornimento registrato" : n + " registrati", Ui.DANGER, null,
                new View.OnClickListener() {
                    public void onClick(View v) {
                        if (Prefs.history(a).isEmpty()) return;
                        new AlertDialog.Builder(a)
                                .setTitle("Cancellare il registro?")
                                .setMessage("La spesa media tornerà quella impostata da te.")
                                .setNegativeButton("Annulla", null)
                                .setPositiveButton("Cancella", new DialogInterface.OnClickListener() {
                                    public void onClick(DialogInterface d, int w) {
                                        Prefs.clearLog(a);
                                        build();
                                    }
                                })
                                .show();
                    }
                }), Ui.wide(this, 4));

        col=group(left,"Viaggio","Riserva, rimborsi e mappe",R.drawable.i_route);
        col.addView(Ui.settingRow(this,R.drawable.i_location,"Mappe offline",EmbeddedRouting.maps(this).length+" zone disponibili",0,null,new View.OnClickListener(){public void onClick(View v){startActivity(new Intent(SettingsActivity.this,RoutingMapsActivity.class));}}),Ui.wide(this,4));
        col.addView(Ui.settingRow(this,R.drawable.i_fuel,"Riserva minima",Prefs.tripReserve(this)+"% · prima delle soste e a destinazione",0,null,new View.OnClickListener(){public void onClick(View v){TripOptions.reserve(a,new Runnable(){public void run(){build();}});}}),Ui.wide(this,4));
        col.addView(Ui.settingRow(this,R.drawable.i_euro,"Tariffa rimborso ACI",TripOptions.cachedRate(this)>0?TripOptions.format(TripOptions.cachedRate(this))+" €/km · "+TripOptions.source(this):"Da configurare per il veicolo",0,null,new View.OnClickListener(){public void onClick(View v){TripOptions.aci(a,new Runnable(){public void run(){build();}});}}),Ui.wide(this,4));
        // ---- Convenienza ----
        col=group(right,"Convenienza","Risparmio e deviazioni",R.drawable.i_trend);
        col.addView(Ui.settingRow(this, R.drawable.i_trend, "Come scegliamo il distributore",
                "Il costo totale include il carburante A/R. Il consigliato valuta anche distanza e soglia; il più economico considera solo il costo totale.",
                0, null, null), Ui.wide(this, 0));

        col.addView(Ui.settingRow(this,R.drawable.i_euro,"Risparmio minimo per una deviazione",(Prefs.dynamicSaving(this)?"Dinamica · 1% del budget · ":"Manuale · ")+Fuel.e2(Prefs.minSaving(this))+" €",0,null,new View.OnClickListener(){public void onClick(View v){
            final double[] values={-1,0,.25,.50,1,2,5};
            String[] labels={"Dinamica · 1% del budget","Nessuna soglia minima","0,25 €","0,50 €","1,00 €","2,00 €","5,00 €"};
            int selected=Prefs.dynamicSaving(a)?0:-1;
            if(!Prefs.dynamicSaving(a))for(int i=1;i<values.length;i++)if(Math.abs(values[i]-Prefs.manualSaving(a))<.001)selected=i;
            new AlertDialog.Builder(a).setTitle("Quando vale la pena deviare?").setSingleChoiceItems(labels,selected,new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int w){Prefs.setDynamicSaving(a,w==0);if(w>0)Prefs.setMinSaving(a,values[w]);d.dismiss();build();}}).setNegativeButton("Annulla",null).show();
        }}),Ui.wide(this,4));
        double weight=Prefs.detourWeight(this);
        col.addView(Ui.settingRow(this,R.drawable.i_route,"Priorità alla distanza",weight==0?"Nessuna penalizzazione · privilegia il costo":Fuel.e2(weight)+" €/km A/R aggiuntivo · peso virtuale",0,null,v->{
            final double[] weights={0,.10,.20,.30,.50};
            String[] labels={"Solo costo","Leggera","Equilibrata (predefinita)","Alta","Massima"};
            String[] descriptions={"0 €/km · resta valida la soglia minima","0,10 €/km A/R aggiuntivo","0,20 €/km A/R aggiuntivo","0,30 €/km A/R aggiuntivo","0,50 €/km A/R aggiuntivo"};
            int selected=-1;for(int i=0;i<weights.length;i++)if(Math.abs(Prefs.detourWeight(this)-weights[i])<.001)selected=i;
            Ui.choiceSheet(this,"Quanto conta la distanza?","Peso virtuale per tempo e disagio, non una spesa reale né una tariffa ACI. Il carburante del tragitto è già incluso nel costo totale.",labels,descriptions,null,selected,(dialog,choice)->{
                Prefs.setDetourWeight(this,weights[choice]);new Thread(()->FuelWidgets.refreshSaved(getApplicationContext())).start();build();
            });
        }),Ui.wide(this,4));
        col=group(right,"Prezzi carburante","Fonte e aggiornamento dei prezzi",R.drawable.i_fuel);
        col.addView(Ui.settingRow(this,R.drawable.i_trend,"Fonte prezzi MIMIT",Prefs.livePrices(this)?"Osservaprezzi + CSV · zona approssimata":"CSV giornaliero",0,null,new View.OnClickListener(){public void onClick(View w){
            Ui.choiceSheet(a,"Fonte prezzi","Il portale riceve solo le coordinate arrotondate della zona. Fonte: MIMIT Osservaprezzi.",new String[]{"Osservaprezzi + CSV","Solo CSV giornaliero"},new String[]{"Ricerca in primo piano, CSV di riserva","Nessun invio della posizione al portale"},new int[]{R.drawable.i_trend,R.drawable.i_fuel},Prefs.livePrices(a)?0:1,new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int n){Prefs.setLivePrices(a,n==0);build();}});
        }}),Ui.wide(this,4));
        col=group(right,"Dati personali","Backup e ripristino",R.drawable.i_history);
        col.addView(Ui.settingRow(this,R.drawable.i_history,"Backup e ripristino","Esporta o trasferisci garage, storico e preferenze",0,null,new View.OnClickListener(){public void onClick(View v){startActivity(new Intent(SettingsActivity.this,BackupActivity.class));}}),Ui.wide(this,4));
        col=group(right,"Salute e intelligenza artificiale","OBD · MDO AI offline · Gemini online",R.drawable.i_health);
        col.addView(Ui.settingRow(this,R.drawable.i_health,"Salute veicolo","Bacheca anomalie, notifiche e analisi AI",0,null,v->startActivity(new Intent(SettingsActivity.this,HealthActivity.class))),Ui.wide(this,4));
        col.addView(Ui.settingRow(this,R.drawable.i_settings,"Visione avanzata (facoltativa)","Gemma 4 separato · solo se desideri analisi foto offline",0,null,v->startActivity(new Intent(SettingsActivity.this,LocalAiActivity.class))),Ui.wide(this,4));
        // ---- App ----
        col=group(right,"Applicazione","Aggiornamenti e diagnostica",R.drawable.i_settings);
        col.addView(Ui.settingRow(this,R.drawable.i_update,"Notifiche aggiornamenti",UpdateJob.allowed(this)?"Attive · controllo ogni 15 min circa":"Disattivate · tocca per abilitarle",0,null,new View.OnClickListener(){public void onClick(View v){Intent i=new Intent("android.settings.APP_NOTIFICATION_SETTINGS");i.putExtra("android.provider.extra.APP_PACKAGE",getPackageName());try{startActivity(i);}catch(Exception e){startActivity(new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,android.net.Uri.parse("package:"+getPackageName())));}}}),Ui.wide(this,4));
        col.addView(Ui.settingRow(this, R.drawable.i_update, "Cerca aggiornamenti",
                "Versione " + Updater.installed(this), 0, null, new View.OnClickListener() {
                    public void onClick(View v) {
                        startActivity(new Intent(SettingsActivity.this,UpdatesActivity.class));
                    }
                }), Ui.wide(this, 4));
        col.addView(Ui.settingRow(this,R.drawable.i_history,"Diagnostica locale",CrashLog.hasReport(this)?"Ultimo errore disponibile":"Nessun errore registrato",0,null,new View.OnClickListener(){public void onClick(View v){CrashLog.show(SettingsActivity.this);}}),Ui.wide(this,4));
        styleGroups(left);styleGroups(right);
        if(!Ui.wideTablet(this)){
            LinearLayout core=Ui.column(this);left.addView(core,0);
            moveReferenceGroup(core,left,right,"ASPETTO",new String[]{"Tema","Colore di accento"});
            moveReferenceGroup(core,left,right,"VIAGGIO",new String[]{"Riserva minima","Tariffa rimborso ACI","Come scegliamo il distributore"});
            moveReferenceGroup(core,left,right,"DATI",new String[]{"Mappe offline","Backup e ripristino","Notifiche aggiornamenti"});
            Ui.section(core,"ALTRE IMPOSTAZIONI");
            hideEmptyGroups(left);hideEmptyGroups(right);
        }
        if(!quickVehicle){
            page.setNavigation(2);
        }
    }

    private void moveReferenceGroup(LinearLayout target,LinearLayout left,LinearLayout right,String name,String[] titles){
        Ui.section(target,name);LinearLayout card=Ui.card(this);
        for(String title:titles){View row=takeReferenceRow(left,title);if(row==null)row=takeReferenceRow(right,title);if(row!=null){if(card.getChildCount()>0)Ui.rule(card,0);decorateReferenceRow((LinearLayout)row,title);card.addView(row);}}
        if(card.getChildCount()>0)target.addView(card);
    }
    private void decorateReferenceRow(LinearLayout row,String title){
        LinearLayout mid=(LinearLayout)row.getChildAt(1);
        if("Colore di accento".equals(title)){
            if(mid.getChildCount()>1)mid.removeViewAt(1);
            LinearLayout swatches=Ui.row(this);
            int[] colors={0xFF68D39D,0xFFA8C7FA,0xFFD0BCFF};String[] names={"Verde menta","Blu","Lavanda"};
            for(int i=0;i<colors.length;i++){final int accent=i;
                android.widget.FrameLayout hit=new android.widget.FrameLayout(this);
                View circle=new View(this);android.graphics.drawable.GradientDrawable bg=new android.graphics.drawable.GradientDrawable();bg.setShape(android.graphics.drawable.GradientDrawable.OVAL);bg.setColor(colors[i]);if(Appearance.accent(this)==i)bg.setStroke(Ui.dp(this,2),Ui.TEXT);circle.setBackground(bg);
                hit.addView(circle,new android.widget.FrameLayout.LayoutParams(Ui.dp(this,26),Ui.dp(this,26),android.view.Gravity.CENTER));hit.setContentDescription(names[i]);hit.setSelected(Appearance.accent(this)==i);hit.setFocusable(true);hit.setOnClickListener(v->{if(Appearance.accent(this)!=accent){Appearance.setAccent(this,accent);recreate();}});
                swatches.addView(hit,new LinearLayout.LayoutParams(Ui.dp(this,42),Ui.dp(this,48)));
            }row.addView(swatches);
        }else if("Tema".equals(title)){row.addView(Ui.text(this,"Cambia",13,Ui.MUTED));}
        else if("Notifiche aggiornamenti".equals(title)){row.addView(Ui.toggle(this,UpdateJob.allowed(this)));}
        else row.addView(Ui.text(this,"›",22,Ui.MUTED));
    }
    private View takeReferenceRow(LinearLayout pane,String title){
        for(int i=0;i<pane.getChildCount();i++){View v=pane.getChildAt(i);if(!(v instanceof LinearLayout))continue;LinearLayout group=(LinearLayout)v;if(group.getOrientation()!=LinearLayout.VERTICAL)continue;
            for(int j=0;j<group.getChildCount();j++){View child=group.getChildAt(j);if(!(child instanceof LinearLayout))continue;LinearLayout row=(LinearLayout)child;if(row.getOrientation()!=LinearLayout.HORIZONTAL||row.getChildCount()<2||!(row.getChildAt(1) instanceof LinearLayout))continue;
                LinearLayout mid=(LinearLayout)row.getChildAt(1);if(mid.getChildCount()>0&&mid.getChildAt(0) instanceof android.widget.TextView&&title.contentEquals(((android.widget.TextView)mid.getChildAt(0)).getText())){group.removeViewAt(j);return row;}
            }}
        return null;
    }
    private void hideEmptyGroups(LinearLayout pane){
        for(int i=1;i<pane.getChildCount();i++){View v=pane.getChildAt(i);if(v instanceof LinearLayout){LinearLayout body=(LinearLayout)v;if(body.getOrientation()==LinearLayout.VERTICAL&&body.getChildCount()==0){v.setVisibility(View.GONE);pane.getChildAt(i-1).setVisibility(View.GONE);}}}
    }
    /** Single vehicle identity followed by specific, fuel-scoped actions. */
    private void vehicleGroup(LinearLayout body){
        final boolean configured=!Prefs.carModel(this).isEmpty();
        body.setPadding(Ui.dp(this,12),Ui.dp(this,12),Ui.dp(this,12),Ui.dp(this,8));
        LinearLayout identity=Ui.column(this);
        identity.setPadding(Ui.dp(this,4),Ui.dp(this,2),Ui.dp(this,4),Ui.dp(this,4));
        identity.addView(Ui.text(this,configured?"Auto attiva":"Nessuna auto configurata",12,Ui.MUTED));
        if(configured){
            identity.addView(Ui.heading(this,Ui.shortVehicle(Prefs.carModel(this)),20),Ui.wide(this,4));
            identity.addView(Ui.text(this,Prefs.factoryFuelLabel(this)+" · "+Garage.ids(this).size()+"/"+Garage.slots(this)+" posti garage",13,Ui.MUTED),Ui.wide(this,4));
        }else identity.addView(Ui.text(this,"Aggiungi il veicolo per configurare consumi e serbatoio.",14,Ui.TEXT),Ui.wide(this,4));
        if(configured){
            LinearLayout identityRow=Ui.row(this);
            android.widget.ImageView thumbnail=new android.widget.ImageView(this);thumbnail.setImageResource(R.drawable.i_car);thumbnail.setColorFilter(Ui.MUTED);
            identityRow.addView(thumbnail,new LinearLayout.LayoutParams(Ui.dp(this,64),Ui.dp(this,44)));
            identityRow.addView(identity,new LinearLayout.LayoutParams(0,-2,1));
            android.widget.TextView photoStatus=Ui.text(this,"",12,Ui.MUTED);identity.addView(photoStatus,Ui.wide(this,3));
            CarPhoto.bind(this,thumbnail,Garage.active(this),Prefs.carModel(this),Prefs.carDetails(this),photoStatus);body.addView(identityRow);
        }else body.addView(identity);
        android.widget.Button garageButton=Ui.button(this,configured?"Apri garage":"Configura automobile",configured?Ui.OUTLINED:Ui.FILLED);
        Ui.icon(garageButton,R.drawable.i_car);
        garageButton.setOnClickListener(v->startActivity(new Intent(this,GarageActivity.class)));
        body.addView(garageButton,Ui.wide(this,10));
        if(!configured)return;
        final int fuel=Prefs.fuel(this);
        final String unit=fuel==3?"kg":"L";
        Ui.rule(body,12);
        if(Prefs.supportedFuels(this).length>1){
            vehicleRow(body,R.drawable.i_fuel,"Carburante da cercare",Fuel.NAMES[fuel],()->VehicleParameters.chooseFuel(this,()->build()));
            Ui.rule(body,0);
        }
        String consumption=Prefs.consumption(this)>0?Fuel.n1(Prefs.consumption(this))+" "+unit+"/100 km":"Da configurare";
        String consumptionInfo=VehicleParameters.consumptionConflict(this)?" · Da verificare":Prefs.consumption(this)>0?" · "+Prefs.consumptionDescription(this,fuel):"";
        vehicleRow(body,R.drawable.i_trend,"Consumo",consumption+consumptionInfo,()->VehicleParameters.consumption(this,()->build()));
        Ui.rule(body,0);
        String capacity=Prefs.tankCapacity(this)>0?Fuel.n1(Prefs.tankCapacity(this))+" "+unit:"Da configurare";
        vehicleRow(body,R.drawable.i_fuel,"Capacità serbatoio",capacity+(VehicleParameters.tankConflict(this)?" · Da verificare":""),()->VehicleParameters.tank(this,()->build()));
        Ui.rule(body,0);
        double aci=TripOptions.cachedRate(this);
        String details=(Prefs.tankCapacity(this)<=0||Prefs.consumption(this)<=0||aci<=0||VehicleParameters.tankConflict(this)||VehicleParameters.consumptionConflict(this))?"Dati mancanti o da verificare":"Variante, dati tecnici e tariffa ACI";
        vehicleRow(body,R.drawable.i_settings,"Verifica dati veicolo",details,()->VehicleParameters.review(this,()->build(),()->build()));
    }
    private void vehicleRow(LinearLayout body,int icon,String title,String subtitle,Runnable action){
        android.widget.TextView chevron=Ui.text(this,"›",22,Ui.MUTED);
        LinearLayout item=Ui.settingRow(this,icon,title,subtitle,0,chevron,v->action.run());
        body.addView(item,Ui.wide(this,0));
    }

    /** Dedicated management page. Dialog cancellation never exposes general settings. */
    private void buildGarageManagement(){
        addingVehicle=false;
        Ui.Page page=Ui.page(this,"Gestisci garage",true);
        LinearLayout[] panes=Ui.split(page.content,.54f);
        LinearLayout root=panes[0],secondary=panes[1];
        final java.util.List<String> ids=Garage.ids(this);
        final int size=ids.size(),slots=Garage.slots(this);
        final boolean configured=!Prefs.carModel(this).isEmpty();
        LinearLayout summary=Ui.card(this);
        summary.addView(Ui.heading(this,"Le tue automobili",18));
        summary.addView(Ui.text(this,configured?size+" / "+slots+" posti occupati":"Nessuna auto configurata",13,Ui.MUTED),Ui.wide(this,4));
        if(configured){
            for(String id:ids){
                android.content.SharedPreferences profile=Garage.profile(this,id);
                String model=profile.getString("car",""),details=profile.getString("carDetails","");
                final boolean active=id.equals(Garage.active(this));
                LinearLayout item=Ui.row(this);
                item.setMinimumHeight(Ui.dp(this,56));
                if(active){android.graphics.drawable.GradientDrawable bg=Ui.shape(this,Ui.HERO,12);bg.setStroke(Ui.dp(this,1),Ui.ACCENT);item.setBackground(bg);item.setPadding(Ui.dp(this,6),Ui.dp(this,4),Ui.dp(this,6),Ui.dp(this,4));}
                android.widget.ImageView image=new android.widget.ImageView(this);
                image.setImageResource(R.drawable.i_car);image.setColorFilter(Ui.MUTED);
                image.setBackground(Ui.shape(this,Ui.CONTAINER_HIGHEST,8));
                image.setPadding(Ui.dp(this,8),Ui.dp(this,5),Ui.dp(this,8),Ui.dp(this,5));
                item.addView(image,new LinearLayout.LayoutParams(Ui.dp(this,64),Ui.dp(this,44)));
                LinearLayout labels=Ui.column(this);labels.setPadding(Ui.dp(this,12),0,Ui.dp(this,4),0);
                labels.addView(Ui.heading(this,Ui.shortVehicle(Garage.title(this,id)),15));
                labels.addView(Ui.text(this,details+(active?" · Auto attiva":""),12,active?Ui.ACCENT:Ui.MUTED),Ui.wide(this,3));
                item.addView(labels,new LinearLayout.LayoutParams(0,-2,1));
                android.widget.TextView photoState=Ui.text(this,"",11,Ui.MUTED);photoState.setVisibility(View.GONE);labels.addView(photoState,Ui.wide(this,3));
                CarPhoto.bind(this,image,id,model,details,photoState);
                if(size>1){
                    android.widget.ImageButton remove=Ui.iconButton(this,R.drawable.i_delete,"Rimuovi "+Ui.shortVehicle(Garage.title(this,id)),Ui.MUTED);
                    remove.setOnClickListener(v->confirmRemove(id));
                    item.addView(remove,new LinearLayout.LayoutParams(Ui.dp(this,48),Ui.dp(this,48)));
                }
                summary.addView(item,Ui.wide(this,6));
            }
        }
        android.widget.Button add=Ui.button(this,configured?"Aggiungi automobile":"Configura automobile",Ui.FILLED);
        Ui.icon(add,R.drawable.i_add);add.setEnabled(!configured||size<Garage.MAX_SLOTS);add.setOnClickListener(v->beginAdd());
        summary.addView(add,Ui.wide(this,10));root.addView(summary);
        if(configured){
            Ui.section(secondary,"Auto attiva");
            LinearLayout profile=Ui.card(this);
            profile.addView(Ui.heading(this,Ui.shortVehicle(Prefs.carModel(this)),17));
            managementRow(profile,R.drawable.i_car,"Modifica dati automobile","Modello e motorizzazione",0,()->{addingVehicle=false;vehicle();});
            Ui.rule(profile,0);
            managementRow(profile,R.drawable.i_car,"Foto e colore",CarPhoto.colorName(Prefs.carColor(this)),0,()->photoOptions());
            secondary.addView(profile);
            LinearLayout tools=Ui.disclosure(secondary,"Gestione avanzata","Aggiornamenti e capacità",false);
            managementRow(tools,R.drawable.i_refresh,"Aggiorna auto attiva","Controlla i parametri",0,()->VehicleParameters.refreshProfile(this,()->build()));
            Ui.rule(tools,0);
            managementRow(tools,R.drawable.i_refresh,"Aggiorna tutte le auto","Dati e fotografie mancanti",0,()->VehicleParameters.refreshGarage(this,()->build()));
            Ui.rule(tools,0);
            managementRow(tools,R.drawable.i_add,"Capacità del garage",slots<Garage.MAX_SLOTS?slots+" posti · cresce automaticamente":"Massimo 20 posti",0,()->expandGarage(false));
        }
    }
    private static final int PICK_CAR_PHOTO=461;
    private String photoId,photoModel,photoDetails;
    private void photoOptions(){
        final String id=Garage.active(this),model=Prefs.carModel(this),details=Prefs.carDetails(this);
        boolean personal=CarPhoto.hasPersonal(this,id,model,details);
        String[] names=personal?new String[]{"Scegli foto personale","Colore preferito per foto online","Ripristina immagine online"}:new String[]{"Scegli foto personale","Colore preferito per foto online","Riprova ricerca online"};
        Ui.choiceSheet(this,"Foto automobile","Le foto personali restano sul dispositivo e non sono incluse nel backup. Le foto online sono indicative; tieni premuta l'immagine per i crediti.",names,null,null,-1,(dialog,choice)->{
            if(choice==2){if(personal)CarPhoto.removePersonal(this,id,model,details);CarPhoto.refreshOne(this,id,model,details,()->build());return;}
            if(choice==1){String[] colors={"Qualsiasi","Bianco","Nero","Grigio","Argento","Rosso","Blu","Verde","Giallo","Marrone","Arancione"};Ui.choiceSheet(this,"Colore automobile","Per le serie riconosciute cerco prima la carrozzeria corretta e il colore reale. Quando disponibile, una simulazione del colore è indicata come tale. Le foto personali hanno priorità.",colors,null,null,Prefs.carColor(this),(d,index)->{if(id.equals(Garage.active(this))&&model.equals(Prefs.carModel(this))){Prefs.setCarColor(this,index);CarPhoto.refreshOne(this,id,model,details,()->build());build();}});return;}
            photoId=id;photoModel=model;photoDetails=details;
            Intent intent=new Intent(Intent.ACTION_OPEN_DOCUMENT);intent.setType("image/*");intent.addCategory(Intent.CATEGORY_OPENABLE);
            try{startActivityForResult(intent,PICK_CAR_PHOTO);}catch(Exception ex){Toast.makeText(this,"Selettore foto non disponibile",Toast.LENGTH_SHORT).show();}
        });
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request!=PICK_CAR_PHOTO||result!=RESULT_OK||data==null||data.getData()==null||photoId==null)return;
        final String id=photoId,model=photoModel,details=photoDetails;final android.net.Uri uri=data.getData();
        new Thread(()->{
            boolean ok=false;try{ok=CarPhoto.importPersonal(getApplicationContext(),id,model,details,uri);}catch(Exception ignored){}
            final boolean saved=ok;runOnUiThread(()->{if(isFinishing()||isDestroyed())return;Toast.makeText(this,saved?"Foto salvata":"Impossibile salvare la foto",Toast.LENGTH_SHORT).show();if(saved)build();});
        },"car-photo-import").start();
    }
    private void managementRow(LinearLayout parent,int icon,String title,String description,int tint,Runnable action){
        android.widget.TextView chevron=Ui.text(this,"›",22,Ui.MUTED);
        LinearLayout row=Ui.settingRow(this,icon,title,description,tint,chevron,v->action.run());
        Ui.plainRow(row);row.setFocusable(true);parent.addView(row,Ui.wide(this,0));
    }
    private void expandGarage(final boolean add){
        final int current=Garage.slots(this);java.util.List<Integer> choices=new java.util.ArrayList<Integer>();for(int n:new int[]{5,10,15,20})if(n>current)choices.add(n);
        if(choices.isEmpty()){Toast.makeText(this,"Garage già al massimo",Toast.LENGTH_SHORT).show();return;}
        final Integer[] values=choices.toArray(new Integer[choices.size()]);String[] names=new String[values.length];for(int i=0;i<values.length;i++)names[i]=values[i]+" posti";
        Ui.choiceSheet(this,"Amplia garage","Fino a 20 auto, senza costi.",names,null,null,-1,new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int n){if(Garage.expand(SettingsActivity.this,values[n])){if(add){addingVehicle=true;vehicle();}else{build();}}}});
    }
    private void confirmRemove(final String id){
        if(!Garage.ids(this).contains(id)||Garage.ids(this).size()<=1)return;
        String name=Ui.shortVehicle(Garage.title(this,id));
        AlertDialog confirm=new AlertDialog.Builder(this)
            .setTitle("Rimuovere "+name+"?")
            .setMessage("Il veicolo e il suo storico non saranno più visibili nel garage. L'operazione non è reversibile dall'app.")
            .setNegativeButton("Annulla",null)
            .setPositiveButton("Rimuovi",(dialog,choice)->{
                if(Garage.remove(this,id)){
                    VehicleParameters.fillKnown(this);build();
                    final String active=Garage.active(this);
                    VehicleParameters.completeAutomatically(this,active,()->{if(active.equals(Garage.active(this)))build();});
                    Toast.makeText(this,name+" rimossa",Toast.LENGTH_SHORT).show();
                }else Toast.makeText(this,"Rimozione non riuscita",Toast.LENGTH_SHORT).show();
            }).create();
        confirm.show();confirm.getButton(DialogInterface.BUTTON_POSITIVE).setTextColor(Ui.DANGER);
    }
    private void beginAdd(){
        if(!Prefs.carModel(this).isEmpty()&&Garage.ids(this).size()>=Garage.MAX_SLOTS){Toast.makeText(this,"Garage completo: massimo 20 auto",Toast.LENGTH_LONG).show();return;}
        addingVehicle=!Prefs.carModel(this).isEmpty();vehicle();
    }
    private void vehicle() {
        final LinearLayout form=new LinearLayout(this); form.setOrientation(LinearLayout.VERTICAL); form.setPadding(Ui.dp(this,24),Ui.dp(this,12),Ui.dp(this,24),Ui.dp(this,8));
        final android.widget.EditText query=new android.widget.EditText(this); query.setHint("Es. BMW E87 2005 o Fiat Panda 2014"); query.setSingleLine(true); query.setPadding(Ui.dp(this,12),Ui.dp(this,12),Ui.dp(this,12),Ui.dp(this,12)); form.addView(Ui.field(this,"Marca, modello e anno",query,null),Ui.wide(this,0));
        final android.widget.TextView status=new android.widget.TextView(this); status.setText("Cerca marca, modello, anno, motore o potenza"); status.setPadding(0,Ui.dp(this,12),0,Ui.dp(this,8)); form.addView(status);
        final android.widget.ListView list=new android.widget.ListView(this); form.addView(list,new LinearLayout.LayoutParams(-1,Ui.dp(this,260)));
        final AlertDialog dialog=new AlertDialog.Builder(this).setTitle("La tua automobile").setView(form).setNegativeButton("Chiudi",null).setPositiveButton("Cerca online EEA",null).setNeutralButton("Manuale",new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int w){vehicleManual(query.getText().toString());}}).create();
        final int[] generation={0}; final Runnable[] pending={null}; final java.util.concurrent.Future<?>[] active={null};
        final java.util.concurrent.ExecutorService worker=java.util.concurrent.Executors.newSingleThreadExecutor();
        final java.util.function.BiConsumer<String,Boolean> runSearch=(input,online)->{
                final String term=input.trim(); final int token=++generation[0];
                if(pending[0]!=null)ui.removeCallbacks(pending[0]); if(active[0]!=null)active[0].cancel(true); list.setAdapter(null);
                if(term.length()<3){status.setText("Digita almeno 3 caratteri");return;}
                status.setText(online?"Ricerca nel catalogo europeo EEA…":"Ricerca nei cataloghi locali…");
                pending[0]=new Runnable(){public void run(){if(!dialog.isShowing()||worker.isShutdown()||isFinishing()||isDestroyed())return; active[0]=worker.submit(new Runnable(){public void run(){
                    if(Thread.currentThread().isInterrupted())return;
                    java.util.List<VehicleCatalog.Car> result=null;String issue="";
                    try{result=VehicleCatalog.search(SettingsActivity.this,term);}catch(Exception e){android.util.Log.e("VehicleCatalog","Ricerca offline fallita",e);}
                    if(online){try{java.util.List<VehicleCatalog.Car> remote=EeaVehicleCatalog.search(term);result=VehicleCatalog.merge(result==null?java.util.Collections.emptyList():result,remote);if(remote.isEmpty())issue="Nessuna variante aggiuntiva EEA.";}catch(Exception e){android.util.Log.e("VehicleCatalog","Ricerca EEA fallita",e);String msg=e.getMessage();issue=msg==null?"EEA non disponibile":msg;}}
                    final java.util.List<VehicleCatalog.Car> cars=result;final String warning=issue;
                    ui.post(new Runnable(){public void run(){if(!dialog.isShowing()||isDestroyed()||token!=generation[0])return;
                        if(cars==null||cars.isEmpty()){status.setText(!warning.isEmpty()?warning+"\nNessun risultato locale.":cars==null?"Catalogo locale non disponibile.":"Nessun risultato locale. Prova Cerca online EEA oppure Manuale.");return;}
                        status.setText((cars.size()>=200?"Primi 200 risultati: precisa la ricerca":"Seleziona la motorizzazione ("+cars.size()+")")+(warning.isEmpty()?"":"\n"+warning));
                        list.setAdapter(new android.widget.ArrayAdapter<VehicleCatalog.Car>(SettingsActivity.this,android.R.layout.simple_list_item_2,android.R.id.text1,cars){
                            @Override public View getView(int position,View convertView,android.view.ViewGroup parent){
                                View row=convertView!=null?convertView:getLayoutInflater().inflate(android.R.layout.simple_list_item_2,parent,false);
                                VehicleCatalog.Car item=getItem(position);
                                ((android.widget.TextView)row.findViewById(android.R.id.text1)).setText(Ui.shortVehicle(item.name));
                                ((android.widget.TextView)row.findViewById(android.R.id.text2)).setText(item.year+" · "+item.fuel+" · "+item.power+" CV · "+item.cc+" cm³\n"+item.source);
                                return row;
                            }
                        });
                        list.setOnItemClickListener(new android.widget.AdapterView.OnItemClickListener(){public void onItemClick(android.widget.AdapterView<?> parent,View view,int position,long id){if(position<0||position>=cars.size()||isFinishing()||isDestroyed())return;final VehicleCatalog.Car selected=cars.get(position);dialog.dismiss();ui.post(new Runnable(){public void run(){if(!isFinishing()&&!isDestroyed())try{confirmCar(selected);}catch(RuntimeException e){android.util.Log.e("VehicleProfile","Conferma veicolo",e);Toast.makeText(SettingsActivity.this,"Errore apertura profilo: "+e.getClass().getSimpleName(),Toast.LENGTH_LONG).show();}}});}});
                    }});
                }});}}; ui.postDelayed(pending[0],online?0:250);
        };
        query.addTextChangedListener(new android.text.TextWatcher(){
            public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            public void onTextChanged(CharSequence s,int start,int before,int count){runSearch.accept(s.toString(),false);}
            public void afterTextChanged(android.text.Editable e){}
        });
        dialog.setOnShowListener(d->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view->{String term=query.getText().toString().trim();new AlertDialog.Builder(this).setTitle("Cerca nel catalogo europeo").setMessage("Invia soltanto marca, modello e anno al servizio pubblico EEA. Non inserire targa, telaio o altri dati personali. I dati identificano le immatricolazioni, non il consumo reale.").setNegativeButton("Annulla",null).setPositiveButton("Cerca",(x,y)->runSearch.accept(term,true)).show();}));
        dialog.setOnDismissListener(new DialogInterface.OnDismissListener(){public void onDismiss(DialogInterface d){generation[0]++;if(pending[0]!=null)ui.removeCallbacks(pending[0]);if(active[0]!=null)active[0].cancel(true);worker.shutdownNow();}});dialog.show();
    }
    private void quickConfirm(final VehicleCatalog.Car car){
        final int f=car.fuelIndex()<0?-1:Prefs.declaredFuel(car.name,car.fuelIndex());
        if(f<0||f>3){Toast.makeText(this,"Alimentazione non supportata",Toast.LENGTH_LONG).show();vehicle();return;}
        final String details=car.cc+" / "+car.year+" · "+car.power+" CV";
        double declared=VehicleParameters.officialConsumption(car.name,details,f);
        final boolean official=ConsumptionPlan.valid(declared);
        if(!official)declared=car.fuelIndex()==f&&ConsumptionPlan.valid(car.consumption)?car.consumption:0;
        final double raw=declared;
        final String source=official?"Costruttore · consumo dichiarato":raw>0?ConsumptionPlan.CATALOG:Garage.UNKNOWN_CONSUMPTION;
        final double plan=ConsumptionPlan.effective(car.name,details,f,raw,source);
        final boolean add=addingVehicle&&!Prefs.carModel(this).isEmpty();
        final int next=add?Garage.slotsForAdd(this):Garage.slots(this);
        if(add&&next==0){Toast.makeText(this,"Garage completo",Toast.LENGTH_LONG).show();return;}
        LinearLayout form=Ui.column(this);form.setPadding(Ui.dp(this,24),Ui.dp(this,8),Ui.dp(this,24),Ui.dp(this,12));
        form.addView(Ui.text(this,car.year+" · "+(f>=2?"Benzina + ":"")+Fuel.NAMES[f]+" · "+car.power+" CV",14,Ui.MUTED));
        form.addView(Ui.text(this,car.source,12,Ui.MUTED),Ui.wide(this,4));
        if(plan>0){
            String unit=f==3?" kg/100 km":" L/100 km";
            form.addView(Ui.value(this,Fuel.n1(plan)+unit,true),Ui.wide(this,12));
            form.addView(Ui.text(this,"Consumo per i calcoli · "+(ConsumptionPlan.catalog(source)&&f<=1?"stima di viaggio":"dato dichiarato")+" · modificabile nel Garage",13,Ui.MUTED),Ui.wide(this,4));
        }else form.addView(Ui.text(this,"Consumo da recuperare",14,Ui.MUTED),Ui.wide(this,12));
        form.addView(Ui.text(this,"Serbatoio, ACI e foto vengono cercati automaticamente. Se un dato non è disponibile, potrai completarlo dal Garage.",13,Ui.MUTED),Ui.wide(this,12));
        if(add&&next>Garage.slots(this))form.addView(Ui.text(this,"Il garage passerà a "+next+" posti, gratuitamente.",13,Ui.MUTED),Ui.wide(this,8));
        form.addView(Ui.text(this,"Colore (facoltativo)",13,Ui.MUTED),Ui.wide(this,12));
        final android.widget.Spinner colors=new android.widget.Spinner(this);
        String[] colorNames={"Qualsiasi","Bianco","Nero","Grigio","Argento","Rosso","Blu","Verde","Giallo","Marrone","Arancione"};
        android.widget.ArrayAdapter<String> adapter=new android.widget.ArrayAdapter<String>(this,android.R.layout.simple_spinner_item,colorNames);adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);colors.setAdapter(adapter);form.addView(colors);
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle(Ui.shortVehicle(car.name)).setView(form).setNegativeButton("Indietro",(d,n)->vehicle()).setPositiveButton("Salva auto",null).create();
        dialog.setOnShowListener(d->dialog.getButton(-1).setOnClickListener(v->{
            boolean ok=add?Garage.createCatalog(this,car.name,details,f,raw,source):Prefs.saveVehicle(this,car.name,details,f,raw,source,false);
            if(!ok){Toast.makeText(this,"Impossibile salvare il veicolo",Toast.LENGTH_LONG).show();return;}
            Prefs.setCarColor(this,Math.max(0,colors.getSelectedItemPosition()));dialog.dismiss();vehicleSaved();
        }));dialog.show();
    }
    private void confirmCar(final VehicleCatalog.Car car){
        if(addingVehicle||Prefs.carModel(this).isEmpty()){quickConfirm(car);return;}
        final LinearLayout form=Ui.column(this);
        form.setPadding(Ui.dp(this,24),Ui.dp(this,8),Ui.dp(this,24),Ui.dp(this,12));
        final android.widget.TextView specs=Ui.text(this,car.year+" · "+car.fuel+" · "+car.power+" CV · "+car.cc+" cm³",14,Ui.MUTED);
        form.addView(specs,Ui.wide(this,0));
        final int f=car.fuelIndex()<0?-1:Prefs.declaredFuel(car.name,car.fuelIndex());
        if(f<0||f>=Fuel.NAMES.length){new AlertDialog.Builder(this).setTitle("Carburante non supportato").setMessage("Seleziona un veicolo compatibile oppure inseriscilo manualmente.").setPositiveButton("Manuale",new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int w){vehicleManual();}}).setNegativeButton("Chiudi",null).show();return;}
        final android.widget.EditText cons=new android.widget.EditText(this);
        cons.setInputType(8194); cons.setHint("Es. 6,0");
        final String tankDetails=car.cc+" / "+car.year+" · "+car.power+" CV";
        // Never relabel a gasoline row as LPG/CNG solely from the model name.
        final boolean hasCatalog=ConsumptionPlan.valid(car.consumption)&&car.fuelIndex()==f;
        final boolean sameProfile=!addingVehicle&&Prefs.carModel(this).equals(car.name)&&Prefs.carDetails(this).equals(tankDetails)&&Prefs.fuel(this)==f;
        final double savedRaw=sameProfile?Prefs.rawConsumptionFor(this,f):0;
        final String savedSource=sameProfile?Prefs.consumptionSourceFor(this,f):"";
        final double savedEffective=sameProfile?Prefs.consumptionFor(this,f):0;
        final double suggestedConsumption=hasCatalog?ConsumptionPlan.estimate(car.name,tankDetails,f,car.consumption):0;
        final double initial=savedEffective>0?savedEffective:suggestedConsumption;
        if(initial>0)cons.setText(Fuel.n1(initial));
        String unit=f==3?" kg/100 km":" L/100 km";
        if(hasCatalog){
            form.addView(Ui.text(this,"Dichiarato nel catalogo: "+Fuel.n1(car.consumption)+unit,14,Ui.MUTED),Ui.wide(this,12));
            if(f<=1)form.addView(Ui.text(this,"Consigliato per il viaggio: "+Fuel.n1(suggestedConsumption)+unit+" · "+ConsumptionPlan.explanation(car.name,tankDetails,f,car.consumption),14,Ui.TEXT),Ui.wide(this,4));
        }
        final android.widget.TextView note=Ui.text(this,savedEffective>0?"Valore già salvato conservato.":!hasCatalog?"Nessun consumo verificato. Puoi lasciarlo vuoto e completarlo in seguito.":f>=2?"Verifica il dato e le unità del carburante.":"Stima modificabile: non è una misurazione della tua auto.",13,Ui.MUTED);
        form.addView(note,Ui.wide(this,10));
        form.addView(Ui.field(this,f==3?"Consumo usato nei calcoli (kg/100 km)":"Consumo usato nei calcoli (L/100 km)",cons,null),Ui.wide(this,12));
        final android.widget.EditText tank=new android.widget.EditText(this);
        tank.setInputType(8194);tank.setHint("Facoltativo");
        final double existing=!addingVehicle&&Prefs.carModel(this).equals(car.name)&&Prefs.carDetails(this).equals(tankDetails)&&Prefs.fuel(this)==f?Prefs.tankCapacity(this):0;
        final double suggested=existing>0?existing:TankCatalog.lookup(this,car.name,tankDetails,f);
        if(suggested>0)tank.setText(Fuel.n1(suggested));
        form.addView(Ui.field(this,f==3?"Capacità serbatoio (kg)":"Capacità serbatoio (L)",tank,null),Ui.wide(this,12));
        form.addView(Ui.text(this,existing>0?"Valore già salvato.":suggested>0?"Suggerimento: "+TankCatalog.CREDIT+". Verifica sul manuale della tua variante.":"Capacità non verificata. Puoi lasciarla vuota o inserirla dal manuale.",12,Ui.MUTED),Ui.wide(this,4));
        final android.widget.ScrollView scroll=new android.widget.ScrollView(this); scroll.addView(form);
        final AlertDialog dialog=new AlertDialog.Builder(this).setTitle(car.name).setView(scroll).setNegativeButton("Annulla",null).setPositiveButton("Salva",null).create();
        form.setFocusableInTouchMode(true); form.requestFocus();
        dialog.setOnShowListener(new DialogInterface.OnShowListener(){public void onShow(DialogInterface d){dialog.getButton(-1).setOnClickListener(new View.OnClickListener(){public void onClick(View v){double value;try{value=Double.parseDouble(cons.getText().toString().replace(',','.'));}catch(Exception e){value=0;}if(!cons.getText().toString().trim().isEmpty()&&!(value>0&&value<=50)){cons.setError("Inserisci un consumo valido");return;} double capacity=0;String rawTank=tank.getText().toString().trim();if(!rawTank.isEmpty()){try{capacity=Double.parseDouble(rawTank.replace(',','.'));}catch(Exception e){capacity=0;}if(!(capacity>0&&capacity<=250)){tank.setError("Inserisci una capacità valida");return;}} double stored=value;String source=value>0?"Manuale · "+car.source:Garage.UNKNOWN_CONSUMPTION;if(savedRaw>0&&Math.abs(value-savedEffective)<.051){stored=savedRaw;source=savedSource;}else if(hasCatalog&&Math.abs(value-suggestedConsumption)<.051){stored=car.consumption;source=ConsumptionPlan.CATALOG;}if(!Prefs.saveVehicle(SettingsActivity.this,car.name,tankDetails,f,stored,source,addingVehicle)){cons.setError("Salvataggio non riuscito");return;}if(capacity>0)Prefs.setTankCapacity(SettingsActivity.this,capacity);dialog.dismiss();vehicleSaved();}});}});dialog.show();
    }

    private void vehicleManual(){vehicleManual("");}
    private void vehicleManual(String suggestion) {
        final LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(Ui.dp(this,20),0,Ui.dp(this,20),0);
        final android.widget.EditText model = new android.widget.EditText(this);
        model.setHint("Marca e modello (es. Fiat Panda)"); model.setText(suggestion.isEmpty()?(addingVehicle?"":Prefs.carModel(this)):suggestion.replaceAll("\\b(?:19|20)\\d{2}\\b","").trim()); form.addView(model);
        final android.widget.EditText cc = new android.widget.EditText(this);
        cc.setHint("Cilindrata in cm³"); cc.setInputType(2); form.addView(cc);
        final android.widget.EditText year = new android.widget.EditText(this);
        year.setHint("Anno"); year.setInputType(2); form.addView(year);
        String[] old = Prefs.carDetails(this).split(" / ");
        if (!addingVehicle&&old.length == 2) { cc.setText(old[0]); year.setText(old[1].split("[–·-]")[0].trim()); }
        java.util.regex.Matcher suggestedYear=VehicleCatalog.YEAR.matcher(suggestion);if(suggestedYear.find())year.setText(suggestedYear.group());
        final android.widget.Spinner fuel = new android.widget.Spinner(this);
        fuel.setAdapter(new android.widget.ArrayAdapter<String>(this, android.R.layout.simple_spinner_dropdown_item, Fuel.NAMES));
        fuel.setSelection(addingVehicle?0:Prefs.fuel(this)); form.addView(fuel);
        final AlertDialog dialog = new AlertDialog.Builder(this).setTitle("Profilo veicolo").setView(form)
            .setNegativeButton("Annulla", null).setPositiveButton("Salva auto", null).create();
        dialog.setOnShowListener(new DialogInterface.OnShowListener() { public void onShow(DialogInterface d) {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
                int c, y; try { c=Integer.parseInt(cc.getText().toString()); y=Integer.parseInt(year.getText().toString()); } catch(Exception e) { cc.setError("Inserisci cilindrata e anno validi"); return; }
                if(c<500 || c>10000 || y<1950 || y>java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)+1 || model.getText().toString().trim().isEmpty()) { model.setError("Controlla i dati del veicolo"); return; }
                final int f=fuel.getSelectedItemPosition(); if(f<0||f>=4)return;
                final String name=model.getText().toString().trim(), details=c+" / "+y;
                if(!(addingVehicle?Garage.createCatalog(SettingsActivity.this,name,details,f,0,Garage.UNKNOWN_CONSUMPTION):Prefs.saveVehicle(SettingsActivity.this,name,details,f,0,Garage.UNKNOWN_CONSUMPTION,false))){Toast.makeText(SettingsActivity.this,"Salvataggio non riuscito",Toast.LENGTH_LONG).show();return;}
                dialog.dismiss();vehicleSaved();
            }});
        }}); dialog.show();
    }

}
