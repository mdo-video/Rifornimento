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
public class SettingsActivity extends Activity {

    static final String EXTRA_VEHICLE = "open_vehicle";
    private boolean quickVehicle;

    private final Handler ui = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        quickVehicle = getIntent().getBooleanExtra(EXTRA_VEHICLE, false);
        build();
        if (quickVehicle) vehicle();
    }

    private void vehicleSaved() {
        if (quickVehicle) finish();
        else build();
    }

    private void build() {
        final Activity a = this;
        Ui.Page page = Ui.page(this, "Impostazioni", true);
        LinearLayout col = page.content;
        col.setPadding(Ui.dp(this, 12), Ui.dp(this, 0), Ui.dp(this, 12), Ui.dp(this, 24));

        // ---- Rifornimento ----
        Ui.section(col, "Rifornimento");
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

        // ---- Auto ----
        Ui.section(col, "Auto");
        col.addView(Ui.settingRow(this, R.drawable.i_car, "Profilo veicolo",
                Prefs.carModel(this).isEmpty() ? "Inserisci marca, modello, cilindrata e anno" : Prefs.carModel(this) + " · " + Prefs.carDetails(this), 0, null,
                new View.OnClickListener() { public void onClick(View v) { vehicle(); } }), Ui.wide(this, 4));
        col.addView(Ui.settingRow(this, R.drawable.i_car, "Consumo",
                Fuel.n1(Prefs.consumption(this)) + (Prefs.fuel(this) == 3 ? " kg/100 km · " : " L/100 km · ") + Prefs.carSource(this), 0, null,
                new View.OnClickListener() {
                    public void onClick(View v) {
                        Ui.askNumber(a, "Consumo dell'auto", "Litri ogni 100 km, o kg se vai a metano.",
                                "L/100 km", Fuel.n1(Prefs.consumption(a)), 50, new Ui.NumberCallback() {
                                    public void onNumber(double value) {
                                        Prefs.setConsumption(a, value);
                                        Prefs.setCarSource(a, "Manuale");
                                        build();
                                    }
                                });
                    }
                }), Ui.wide(this, 4));

        // ---- Convenienza ----
        Ui.section(col, "Convenienza");
        col.addView(Ui.settingRow(this, R.drawable.i_trend, "Convenienza automatica",
                "Automatico confronta Self e Servito a parità di litri; tiene conto della deviazione stimata.",
                0, null, null), Ui.wide(this, 0));

        col.addView(Ui.settingRow(this,R.drawable.i_euro,"Risparmio minimo per una deviazione",Fuel.e2(Prefs.minSaving(this))+" € · tocca per modificare",0,null,new View.OnClickListener(){public void onClick(View v){
            final double[] values={0,.25,.50,1,2,5};
            String[] labels={"Nessuna soglia","0,25 €","0,50 €","1,00 €","2,00 €","5,00 €"};
            int selected=-1;for(int i=0;i<values.length;i++)if(Math.abs(values[i]-Prefs.minSaving(a))<.001)selected=i;
            new AlertDialog.Builder(a).setTitle("Quando vale la pena deviare?").setSingleChoiceItems(labels,selected,new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int w){Prefs.setMinSaving(a,values[w]);d.dismiss();build();}}).setNegativeButton("Annulla",null).show();
        }}),Ui.wide(this,4));
        // ---- App ----
        Ui.section(col, "App");
        col.addView(Ui.settingRow(this,R.drawable.i_update,"Notifiche aggiornamenti",UpdateJob.allowed(this)?"Download automatico · tocca per gestire":"Attiva le notifiche per gli APK pronti",0,null,new View.OnClickListener(){public void onClick(View v){Intent i=new Intent("android.settings.APP_NOTIFICATION_SETTINGS");i.putExtra("android.provider.extra.APP_PACKAGE",getPackageName());try{startActivity(i);}catch(Exception e){startActivity(new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,android.net.Uri.parse("package:"+getPackageName())));}}}),Ui.wide(this,4));
        col.addView(Ui.settingRow(this, R.drawable.i_update, "Cerca aggiornamenti",
                "Versione " + Updater.installed(this), 0, null, new View.OnClickListener() {
                    public void onClick(View v) {
                        checkUpdate();
                    }
                }), Ui.wide(this, 4));
        col.addView(Ui.settingRow(this,R.drawable.i_history,"Diagnostica locale",CrashLog.hasReport(this)?"Ultimo errore disponibile":"Nessun errore registrato",0,null,new View.OnClickListener(){public void onClick(View v){CrashLog.show(SettingsActivity.this);}}),Ui.wide(this,4));
        if(!quickVehicle){
            LinearLayout nav=Ui.column(this);
            Ui.navigation(this,nav,2);
            page.bottom.setVisibility(View.VISIBLE);
            page.bottom.addView(nav,new LinearLayout.LayoutParams(-1,-2));
        }
    }

    private void vehicle() {
        final LinearLayout form=new LinearLayout(this); form.setOrientation(LinearLayout.VERTICAL); form.setPadding(Ui.dp(this,24),Ui.dp(this,12),Ui.dp(this,24),Ui.dp(this,8));
        final android.widget.EditText query=new android.widget.EditText(this); query.setHint("Es. Fiat Panda 2014"); query.setSingleLine(true); query.setPadding(Ui.dp(this,12),Ui.dp(this,12),Ui.dp(this,12),Ui.dp(this,12)); form.addView(Ui.field(this,"Marca, modello e anno",query,null),Ui.wide(this,0));
        final android.widget.TextView status=new android.widget.TextView(this); status.setText("Digita marca, modello e anno"); status.setPadding(0,Ui.dp(this,12),0,Ui.dp(this,8)); form.addView(status);
        final android.widget.ListView list=new android.widget.ListView(this); form.addView(list,new LinearLayout.LayoutParams(-1,Ui.dp(this,220)));
        final AlertDialog dialog=new AlertDialog.Builder(this).setTitle("La tua automobile").setView(form).setNegativeButton("Chiudi",null).setNeutralButton("Manuale",new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int w){vehicleManual();}}).create();
        final int[] generation={0}; final Runnable[] pending={null}; final java.util.concurrent.Future<?>[] active={null};
        final java.util.concurrent.ExecutorService worker=java.util.concurrent.Executors.newSingleThreadExecutor();
        query.addTextChangedListener(new android.text.TextWatcher(){
            public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            public void onTextChanged(CharSequence s,int start,int before,int count){
                final String term=s.toString().trim(); final int token=++generation[0];
                if(pending[0]!=null)ui.removeCallbacks(pending[0]); if(active[0]!=null)active[0].cancel(true); list.setAdapter(null);
                if(term.length()<3){status.setText("Digita almeno 3 caratteri");return;}
                status.setText("Ricerca…");
                pending[0]=new Runnable(){public void run(){if(!dialog.isShowing()||worker.isShutdown()||isFinishing()||isDestroyed())return; active[0]=worker.submit(new Runnable(){public void run(){
                    if(Thread.currentThread().isInterrupted())return;
                    java.util.List<VehicleCatalog.Car> result=null;try{result=VehicleCatalog.search(SettingsActivity.this,term);}catch(Exception e){android.util.Log.e("VehicleCatalog","Ricerca offline fallita",e);}
                    final java.util.List<VehicleCatalog.Car> cars=result;
                    ui.post(new Runnable(){public void run(){if(!dialog.isShowing()||isDestroyed()||token!=generation[0])return;
                        if(cars==null||cars.isEmpty()){status.setText(cars==null?"Catalogo non disponibile. Modifica la ricerca o usa Manuale.":"Veicolo non trovato nel catalogo offline. Usa Inserisci manualmente.");return;}
                        status.setText(cars.size()>=200?"Primi 200 risultati: precisa la ricerca":"Seleziona la motorizzazione ("+cars.size()+")");
                        list.setAdapter(new android.widget.ArrayAdapter<VehicleCatalog.Car>(SettingsActivity.this,android.R.layout.simple_list_item_1,cars));
                        list.setOnItemClickListener(new android.widget.AdapterView.OnItemClickListener(){public void onItemClick(android.widget.AdapterView<?> parent,View view,int position,long id){if(position<0||position>=cars.size()||isFinishing()||isDestroyed())return;final VehicleCatalog.Car selected=cars.get(position);dialog.dismiss();ui.post(new Runnable(){public void run(){if(!isFinishing()&&!isDestroyed())try{confirmCar(selected);}catch(RuntimeException e){android.util.Log.e("VehicleProfile","Conferma veicolo",e);Toast.makeText(SettingsActivity.this,"Errore apertura profilo: "+e.getClass().getSimpleName(),Toast.LENGTH_LONG).show();}}});}});
                    }});
                }});}}; ui.postDelayed(pending[0],200);
            }
            public void afterTextChanged(android.text.Editable e){}
        });
        dialog.setOnDismissListener(new DialogInterface.OnDismissListener(){public void onDismiss(DialogInterface d){generation[0]++;if(pending[0]!=null)ui.removeCallbacks(pending[0]);if(active[0]!=null)active[0].cancel(true);worker.shutdownNow();}});dialog.show();
    }
    private void confirmCar(final VehicleCatalog.Car car){
        final LinearLayout form=Ui.column(this);
        form.setPadding(Ui.dp(this,24),Ui.dp(this,8),Ui.dp(this,24),Ui.dp(this,12));
        final android.widget.TextView specs=Ui.text(this,car.year+" · "+car.fuel+" · "+car.power+" CV · "+car.cc+" cm³",14,Ui.MUTED);
        form.addView(specs,Ui.wide(this,0));
        final int f=car.fuelIndex();
        if(f<0||f>=Fuel.NAMES.length){new AlertDialog.Builder(this).setTitle("Carburante non supportato").setMessage("Seleziona un veicolo compatibile oppure inseriscilo manualmente.").setPositiveButton("Manuale",new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int w){vehicleManual();}}).setNegativeButton("Chiudi",null).show();return;}
        final android.widget.EditText cons=new android.widget.EditText(this);
        cons.setInputType(8194); cons.setHint("Es. 6,0");
        final boolean hasCatalog=car.consumption>0;
        final double initial=hasCatalog?car.consumption:Prefs.consumption(this);
        if(initial>0 && (hasCatalog || f==Prefs.fuel(this))) cons.setText(Fuel.n1(initial));
        final android.widget.TextView note=Ui.text(this,hasCatalog?"Consumo misto da catalogo. Puoi correggerlo.":"Consumo non presente nel catalogo. Verifica il valore prima di salvare.",14,Ui.MUTED);
        form.addView(note,Ui.wide(this,16));
        form.addView(Ui.field(this,f==3?"Consumo (kg/100 km)":"Consumo (L/100 km)",cons,null),Ui.wide(this,12));
        final android.widget.ScrollView scroll=new android.widget.ScrollView(this); scroll.addView(form);
        final AlertDialog dialog=new AlertDialog.Builder(this).setTitle(car.name).setView(scroll).setNegativeButton("Annulla",null).setPositiveButton("Salva",null).create();
        form.setFocusableInTouchMode(true); form.requestFocus();
        dialog.setOnShowListener(new DialogInterface.OnShowListener(){public void onShow(DialogInterface d){dialog.getButton(-1).setOnClickListener(new View.OnClickListener(){public void onClick(View v){double value;try{value=Double.parseDouble(cons.getText().toString().replace(',','.'));}catch(Exception e){value=0;}if(!(value>0&&value<=50)){cons.setError("Inserisci un consumo valido");return;} if(!Prefs.saveVehicle(SettingsActivity.this,car.name,car.cc+" / "+car.year+" · "+car.power+" CV",f,value,hasCatalog && Math.abs(value-car.consumption)<0.051?"Catalogo · consumo misto":"Manuale · veicolo da catalogo offline")){cons.setError("Salvataggio non riuscito");return;}dialog.dismiss();vehicleSaved();}});}});dialog.show();
    }

    private void vehicleManual() {
        final LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(Ui.dp(this,20),0,Ui.dp(this,20),0);
        final android.widget.EditText model = new android.widget.EditText(this);
        model.setHint("Marca e modello (es. Fiat Panda)"); model.setText(Prefs.carModel(this)); form.addView(model);
        final android.widget.EditText cc = new android.widget.EditText(this);
        cc.setHint("Cilindrata in cm³"); cc.setInputType(2); form.addView(cc);
        final android.widget.EditText year = new android.widget.EditText(this);
        year.setHint("Anno"); year.setInputType(2); form.addView(year);
        String[] old = Prefs.carDetails(this).split(" / ");
        if (old.length == 2) { cc.setText(old[0]); year.setText(old[1]); }
        final android.widget.Spinner fuel = new android.widget.Spinner(this);
        fuel.setAdapter(new android.widget.ArrayAdapter<String>(this, android.R.layout.simple_spinner_dropdown_item, Fuel.NAMES));
        fuel.setSelection(Prefs.fuel(this)); form.addView(fuel);
        final AlertDialog dialog = new AlertDialog.Builder(this).setTitle("Profilo veicolo").setView(form)
            .setNegativeButton("Annulla", null).setPositiveButton("Stima consumo", null).create();
        dialog.setOnShowListener(new DialogInterface.OnShowListener() { public void onShow(DialogInterface d) {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
                int c, y; try { c=Integer.parseInt(cc.getText().toString()); y=Integer.parseInt(year.getText().toString()); } catch(Exception e) { cc.setError("Inserisci cilindrata e anno validi"); return; }
                if(c<500 || c>10000 || y<1950 || y>java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)+1 || model.getText().toString().trim().isEmpty()) { model.setError("Controlla i dati del veicolo"); return; }
                final int f=fuel.getSelectedItemPosition(); if(f<0||f>=4)return;
                final String name=model.getText().toString().trim(), details=c+" / "+y;
                double base = new double[]{6.2,5.2,8.0,4.2}[f];
                final double estimate=Math.round((base + (c-1200)*0.0015 + Math.max(0,2015-y)*0.035)*10)/10.0;
                new AlertDialog.Builder(SettingsActivity.this).setTitle("Stima indicativa: "+Fuel.n1(estimate)+(f==3?" kg/100 km":" L/100 km"))
                    .setMessage("Stima generica da cilindrata, anno e carburante. Non è un dato omologato del modello; correggila con il consumo reale nelle impostazioni.")
                    .setNegativeButton("Annulla",null).setPositiveButton("Usa stima",new DialogInterface.OnClickListener(){ public void onClick(DialogInterface d,int w){
                        if(!Prefs.saveVehicle(SettingsActivity.this,name,details,f,estimate,"Stima indicativa")){Toast.makeText(SettingsActivity.this,"Salvataggio non riuscito",Toast.LENGTH_LONG).show();return;} dialog.dismiss(); vehicleSaved();
                    }}).show();
            }});
        }}); dialog.show();
    }

    private void checkUpdate() {
        Toast.makeText(this, "Controllo…", Toast.LENGTH_SHORT).show();
        new Thread(new Runnable() {
            public void run() {
                Updater.Info found = null;
                String error = null;
                try {
                    found = UpdateJob.check(getApplicationContext());
                } catch (Exception e) {
                    error = e.getMessage() == null ? e.toString() : e.getMessage();
                }
                final Updater.Info info = found;
                final String err = error;
                ui.post(new Runnable() {
                    public void run() {
                        if (isDestroyed()) return;
                        if (err != null) {
                            Toast.makeText(SettingsActivity.this, "Controllo non riuscito: " + err,
                                    Toast.LENGTH_LONG).show();
                            return;
                        }
                        Prefs.setLastCheck(SettingsActivity.this, System.currentTimeMillis());
                        if (info != null && Updater.newer(info.version, Updater.installed(SettingsActivity.this))) {
                            offer(info);
                        } else {
                            Toast.makeText(SettingsActivity.this, "Hai già la versione più recente",
                                    Toast.LENGTH_LONG).show();
                        }
                    }
                });
            }
        }).start();
    }

    private void offer(final Updater.Info info) {
        new AlertDialog.Builder(this)
                .setTitle("Versione " + info.version + " pronta")
                .setNegativeButton("Più tardi", null)
                .setPositiveButton("Installa", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) {
                        Toast.makeText(SettingsActivity.this, "Apro l’installazione…", Toast.LENGTH_SHORT).show();
                        new Thread(new Runnable() {
                            public void run() {
                                String error = null;
                                try {
                                    Updater.installReady(SettingsActivity.this);
                                } catch (Exception e) {
                                    error = e.getMessage() == null ? e.toString() : e.getMessage();
                                }
                                final String err = error;
                                ui.post(new Runnable() {
                                    public void run() {
                                        if (err != null && !isDestroyed()) {
                                            Toast.makeText(SettingsActivity.this, "Aggiornamento non riuscito: " + err,
                                                    Toast.LENGTH_LONG).show();
                                        }
                                    }
                                });
                            }
                        }).start();
                    }
                })
                .show();
    }
}
