package com.mdovideo.rifornimento;
import android.app.*;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.*;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;

public class MaintenanceActivity extends ThemedActivity {
    private String id;
    private static final DateTimeFormatter DATE=DateTimeFormatter.ofPattern("dd/MM/yyyy");
    @Override protected void onCreate(Bundle b){super.onCreate(b);id=b==null?getIntent().getStringExtra("vehicle"):b.getString("vehicle");if(id==null)id=Garage.active(this);}
    @Override protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);b.putString("vehicle",id);}
    @Override protected void onResume(){super.onResume();if(!Garage.ids(this).contains(id)){finish();return;}build();}
    private String money(long cents){return Fuel.e2(cents/100.0)+" €";}
    private String date(String s){return LocalDate.parse(s).format(DATE);}
    private String km(int n){return String.format(Locale.ITALY,"%,d km",n);}
    private void error(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
    private void build(){
        Ui.Page page=Ui.page(this,"Manutenzione",true);
        LinearLayout[] panes=Ui.split(page.content,.48f);LinearLayout left=panes[0],right=panes[1];
        LocalDate now=LocalDate.now();List<Maintenance.Entry> entries=Maintenance.entries(this,id);
        int odo=VehicleCare.odometer(this,id);
        LinearLayout hero=Ui.hero(this);hero.setBackground(Ui.shape(this,Ui.PRIMARY_CONTAINER,16));
        hero.addView(Ui.text(this,Ui.shortVehicle(Garage.title(this,id)),14,Ui.MUTED));
        hero.addView(Ui.text(this,odo<0?"Contachilometri non registrato":km(odo),13,Ui.MUTED),Ui.wide(this,3));
        Ui.rule(hero,12);
        hero.addView(Ui.text(this,"Spesa annuale · "+now.getYear(),13,Ui.MUTED),Ui.wide(this,8));
        hero.addView(Ui.value(this,money(Maintenance.total(entries,now.withDayOfYear(1).toString(),now.toString())),true),Ui.wide(this,4));
        int known=0;for(Maintenance.Entry e:entries)if(e.date.startsWith(now.getYear()+"-")&&e.cents>=0)known++;
        hero.addView(Ui.text(this,known+" interventi con importo registrato",12,Ui.MUTED),Ui.wide(this,3));left.addView(hero);
        Button add=Ui.button(this,"Registra intervento",Ui.FILLED);Ui.icon(add,R.drawable.i_add);add.setOnClickListener(v->edit(-1,null));left.addView(add,Ui.wide(this,12));
        Ui.section(left,"Prossimi interventi");
        LinearLayout plans=Ui.card(this);
        ArrayList<Integer> kinds=new ArrayList<>();for(int k=0;k<Maintenance.LABELS.length;k++)kinds.add(k);
        kinds.sort((x,y)->Integer.compare(rank(Maintenance.status(Maintenance.plan(this,id,y),now,odo)),rank(Maintenance.status(Maintenance.plan(this,id,x),now,odo))));
        boolean any=false;
        for(int k:kinds){
            Maintenance.Plan p=Maintenance.plan(this,id,k);if(p.empty())continue;
            if(any)Ui.rule(plans,0);any=true;
            int state=Maintenance.status(p,now,odo);
            String detail=(p.date.isEmpty()?"":date(p.date))+(p.km<0?"":(p.date.isEmpty()?"":" · ")+km(p.km));
            String label=state==3?"Da eseguire":state==2?"In scadenza":state==4?"Aggiorna chilometraggio":"Programmato";
            TextView mark=Ui.text(this,label,12,state==3?Ui.DANGER:state==2?Ui.WARNING:Ui.MUTED);
            LinearLayout row=Ui.settingRow(this,R.drawable.i_history,Maintenance.LABELS[k],detail,0,mark,v->editPlan(k));Ui.plainRow(row);plans.addView(row);
        }
        if(!any)plans.addView(Ui.text(this,"Nessun intervento programmato.",14,Ui.MUTED));
        Button schedule=Ui.button(this,"Programma intervento",Ui.OUTLINED);schedule.setOnClickListener(v->Ui.choiceSheet(this,"Programma intervento","Inserisci la scadenza prevista dal piano della tua auto.",Maintenance.LABELS,null,null,-1,(d,n)->editPlan(n)));plans.addView(schedule,Ui.wide(this,8));
        plans.addView(Ui.text(this,"Avvisi in app: entro 30 giorni o 1.000 km. Nessuna notifica automatica.",12,Ui.MUTED),Ui.wide(this,6));left.addView(plans);
        Ui.section(right,"Registro interventi");
        LinearLayout log=Ui.card(this);
        if(entries.isEmpty())log.addView(Ui.text(this,"Non hai ancora registrato interventi.",14,Ui.MUTED));
        ArrayList<Integer> order=new ArrayList<>();for(int i=0;i<entries.size();i++)order.add(i);
        order.sort((x,y)->{int cmp=entries.get(y).date.compareTo(entries.get(x).date);return cmp!=0?cmp:Integer.compare(y,x);});
        LinearLayout older=null;
        for(int j=0;j<order.size();j++){
            final int index=order.get(j);Maintenance.Entry e=entries.get(index);
            if(j==10)older=Ui.disclosure(log,"Interventi precedenti",(order.size()-10)+" registrazioni",false);
            LinearLayout target=j<10?log:older;
            if(j>0&&j!=10)Ui.rule(target,0);
            TextView amount=Ui.heading(this,e.cents<0?"—":money(e.cents),16);
            LinearLayout row=Ui.settingRow(this,R.drawable.i_check,Maintenance.LABELS[e.kind],date(e.date)+(e.km<0?"":" · "+km(e.km)),0,amount,v->edit(index,e));Ui.plainRow(row);target.addView(row);
        }
        right.addView(log);
    }
    private int rank(int s){return s==3?5:s==2?4:s==4?3:s==1?2:0;}
    private EditText number(String initial,boolean decimal){
        EditText e=new EditText(this);e.setInputType(InputType.TYPE_CLASS_NUMBER|(decimal?InputType.TYPE_NUMBER_FLAG_DECIMAL:0));e.setText(initial);return e;
    }
    private EditText dateField(String initial){
        EditText e=new EditText(this);e.setInputType(InputType.TYPE_CLASS_DATETIME|InputType.TYPE_DATETIME_VARIATION_DATE);e.setHint("AAAA-MM-GG");e.setText(initial);return e;
    }
    private LinearLayout form(){LinearLayout f=Ui.column(this);f.setPadding(Ui.dp(this,20),Ui.dp(this,8),Ui.dp(this,20),Ui.dp(this,12));return f;}
    private ScrollView scroll(LinearLayout f){ScrollView s=new ScrollView(this);s.addView(f);return s;}
    private int parseKm(EditText e){String s=e.getText().toString().trim();return s.isEmpty()?-1:Integer.parseInt(s);}
    private long parseCents(EditText e){String s=e.getText().toString().trim().replace(',','.');if(s.isEmpty())return -1;return new java.math.BigDecimal(s).movePointRight(2).longValueExact();}
    private void edit(final int index,final Maintenance.Entry previous){
        LinearLayout f=form();Spinner kind=new Spinner(this);
        ArrayAdapter<String> adapter=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,Maintenance.LABELS);adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);kind.setAdapter(adapter);if(previous!=null)kind.setSelection(previous.kind);
        f.addView(Ui.text(this,"Tipo di intervento",13,Ui.MUTED));f.addView(kind);
        int odo=VehicleCare.odometer(this,id);
        EditText day=dateField(previous==null?LocalDate.now().toString():previous.date);
        EditText distance=number(previous!=null?(previous.km<0?"":Integer.toString(previous.km)):"",false);
        if(previous==null&&odo>=0)distance.setHint("Ultima lettura: "+odo);
        EditText cost=number(previous==null||previous.cents<0?"":Fuel.e2(previous.cents/100.0),true);
        f.addView(Ui.field(this,"Data (AAAA-MM-GG)",day,null),Ui.wide(this,8));
        f.addView(Ui.field(this,"Chilometraggio (facoltativo)",distance,null),Ui.wide(this,8));
        f.addView(Ui.field(this,"Importo € (facoltativo)",cost,null),Ui.wide(this,8));
        AlertDialog.Builder builder=new AlertDialog.Builder(this).setTitle(previous==null?"Registra intervento":"Modifica intervento").setView(scroll(f)).setNegativeButton("Annulla",null).setPositiveButton("Salva",null);
        if(previous!=null)builder.setNeutralButton("Elimina",(d,n)->new AlertDialog.Builder(this).setTitle("Eliminare l'intervento?").setNegativeButton("Annulla",null).setPositiveButton("Elimina",(dd,nn)->{if(Maintenance.remove(this,id,index,previous))build();else error("Intervento non eliminato");}).show());
        AlertDialog dialog=builder.create();dialog.show();
        dialog.getButton(-1).setOnClickListener(v->{try{
            Maintenance.Entry e=new Maintenance.Entry(kind.getSelectedItemPosition(),day.getText().toString().trim(),parseKm(distance),parseCents(cost));
            if(!Maintenance.save(this,id,index,e,previous)){error("Controlla data, chilometri e importo. Massimo 500 interventi per auto.");return;}
            dialog.dismiss();build();
        }catch(Exception ex){error("Controlla i valori inseriti");}});
    }
    private void editPlan(int kind){
        Maintenance.Plan previous=Maintenance.plan(this,id,kind);
        LinearLayout f=form();f.addView(Ui.text(this,"Scadenza per data, chilometri o entrambe. Non viene stimata automaticamente.",13,Ui.MUTED));
        EditText day=dateField(previous.date),distance=number(previous.km<0?"":Integer.toString(previous.km),false);
        f.addView(Ui.field(this,"Data (AAAA-MM-GG, facoltativa)",day,null),Ui.wide(this,8));f.addView(Ui.field(this,"Contachilometri alla scadenza",distance,null),Ui.wide(this,8));
        AlertDialog.Builder builder=new AlertDialog.Builder(this).setTitle(Maintenance.LABELS[kind]).setView(scroll(f)).setNegativeButton("Annulla",null).setPositiveButton("Salva",null);
        if(!previous.empty())builder.setNeutralButton("Rimuovi scadenza",(d,n)->{if(Maintenance.setPlan(this,id,kind,new Maintenance.Plan("",-1)))build();else error("Scadenza non rimossa");});
        AlertDialog dialog=builder.create();dialog.show();dialog.getButton(-1).setOnClickListener(v->{try{
            Maintenance.Plan p=new Maintenance.Plan(day.getText().toString().trim(),parseKm(distance));
            if(p.empty()||!Maintenance.setPlan(this,id,kind,p)){error("Inserisci una data o un chilometraggio valido");return;}
            dialog.dismiss();build();
        }catch(Exception e){error("Controlla i valori inseriti");}});
    }
}
