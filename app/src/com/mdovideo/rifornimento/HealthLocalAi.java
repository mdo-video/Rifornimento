package com.mdovideo.rifornimento;

import android.content.Context;
import android.content.pm.*;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import java.security.MessageDigest;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

/** Local IPC to the independently signed MDO AI app. No network or model download here. */
final class HealthLocalAi {
    static final String PACKAGE="it.mdovideo.ai";
    private static final String AUTHORITY="it.mdovideo.ai.inference";
    private static final Uri URI=Uri.parse("content://"+AUTHORITY);
    private static final String SIGNER="8dc1b102bb425e2881db6792f0b2b9df32c133b9f1c80fdecd3445507859d1e6";
    enum State { CHECKING, MISSING, UNAUTHORIZED, MODEL_MISSING, READY, UNTRUSTED, UNAVAILABLE }
    enum CloudState { CHECKING, MISSING, UNAUTHORIZED, NEEDS_UPDATE, NOT_CONFIGURED, DISABLED, READY, UNTRUSTED, UNAVAILABLE }
    private static final ExecutorService WORK=Executors.newSingleThreadExecutor();
    private static State verify(Context c){
        try {
            PackageManager pm=c.getPackageManager();
            ProviderInfo p=pm.resolveContentProvider(AUTHORITY,0);
            if(p==null)return State.MISSING;
            if(!PACKAGE.equals(p.packageName)||!p.exported)return State.UNTRUSTED;
            PackageInfo app=pm.getPackageInfo(PACKAGE,Build.VERSION.SDK_INT>=28?PackageManager.GET_SIGNING_CERTIFICATES:PackageManager.GET_SIGNATURES);
            Signature[] sig=Build.VERSION.SDK_INT>=28?(app.signingInfo==null?null:app.signingInfo.getApkContentsSigners()):app.signatures;
            if(sig==null||sig.length!=1)return State.UNTRUSTED;
            byte[] hash=MessageDigest.getInstance("SHA-256").digest(sig[0].toByteArray());
            StringBuilder hex=new StringBuilder();for(byte b:hash)hex.append(String.format(Locale.ROOT,"%02x",b&255));
            return SIGNER.equals(hex.toString())?State.READY:State.UNTRUSTED;
        }catch(PackageManager.NameNotFoundException e){return State.MISSING;}
        catch(Exception e){return State.UNAVAILABLE;}
    }
    private static State inspect(Context c){
        State trust=verify(c);if(trust!=State.READY)return trust;
        try{
            Bundle b=c.getContentResolver().call(URI,"status",null,null);
            return b==null?State.UNAVAILABLE:b.getBoolean("ready")?State.READY:State.MODEL_MISSING;
        }catch(SecurityException e){return State.UNAUTHORIZED;}
        catch(Exception e){return State.UNAVAILABLE;}
    }
    static void status(Context c,Consumer<State> cb){
        Context ctx=c.getApplicationContext();WORK.execute(()->cb.accept(inspect(ctx)));
    }
    static String description(State s){
        switch(s){
            case READY:return "Gemma 3 · modello condiviso · offline. Nessun dato inviato a Internet.";
            case MISSING:return "Installa MDO AI dallo Store e scarica il modello condiviso una sola volta.";
            case UNAUTHORIZED:return "In MDO AI, apri Modello → App collegate e autorizza Rifornimento.";
            case MODEL_MISSING:return "Apri MDO AI e attiva il modello Gemma già scaricato, oppure scaricalo una sola volta.";
            case UNTRUSTED:return "Firma del motore AI non riconosciuta. Nessun dato inviato.";
            case UNAVAILABLE:return "MDO AI non raggiungibile. Riprova dopo aver aperto l'app MDO AI.";
            default:return "Controllo disponibilità di MDO AI…";
        }
    }
    static void ask(Context c,String report,HealthAiCallback cb){
        Context ctx=c.getApplicationContext();
        WORK.execute(()->{
            State status=inspect(ctx);
            if(status!=State.READY){cb.result(null,description(status));return;}
            try{
                Bundle args=new Bundle();args.putString("prompt",HealthAiPrompt.build(report));
                Bundle result=ctx.getContentResolver().call(URI,"generate",null,args);
                String answer=result==null?null:result.getString("text");
                if(answer==null||answer.trim().isEmpty())cb.result(null,"Analisi MDO AI non disponibile. Controlla che il modello sia pronto e non occupato.");
                else cb.result(answer.trim(),null);
            }catch(SecurityException e){cb.result(null,description(State.UNAUTHORIZED));}
            catch(Exception e){cb.result(null,"MDO AI non disponibile. Riprova dopo aver aperto l'app MDO AI.");}
        });
    }
    private static CloudState inspectCloud(Context c){
        State trust=verify(c);
        if(trust==State.MISSING)return CloudState.MISSING;
        if(trust==State.UNTRUSTED)return CloudState.UNTRUSTED;
        if(trust!=State.READY)return CloudState.UNAVAILABLE;
        try{
            Bundle b=c.getContentResolver().call(URI,"status",null,null);
            if(b==null)return CloudState.UNAVAILABLE;
            if(b.getInt("protocol",1)<3)return CloudState.NEEDS_UPDATE;
            if(b.getBoolean("online_ready"))return CloudState.READY;
            if(b.getBoolean("auto_ready"))return CloudState.READY;
            return CloudState.DISABLED;
        }catch(SecurityException e){return CloudState.UNAUTHORIZED;}
        catch(Exception e){return CloudState.UNAVAILABLE;}
    }
    static void cloudStatus(Context c,Consumer<CloudState> cb){
        Context ctx=c.getApplicationContext();WORK.execute(()->cb.accept(inspectCloud(ctx)));
    }
    static String cloudDescription(CloudState s){
        switch(s){
            case READY:return "MDO AI Auto · motori autorizzati. Dati online solo dopo conferma.";
            case MISSING:return "Installa MDO AI da MDO Store.";
            case NEEDS_UPDATE:return "Aggiorna MDO AI da MDO Store.";
            case NOT_CONFIGURED:return "Configura almeno un motore in MDO AI.";
            case DISABLED:return "Attiva un motore online o Gemma offline in MDO AI → Modello → App collegate.";
            case UNAUTHORIZED:return "In MDO AI → Modello → App collegate, autorizza Rifornimento e i motori desiderati.";
            case UNTRUSTED:return "Firma del motore AI non riconosciuta. Nessun dato inviato.";
            case UNAVAILABLE:return "MDO AI non raggiungibile. Riprova.";
            default:return "Controllo disponibilità di MDO AI…";
        }
    }
    static void askCloud(Context c,String report,HealthAiCallback cb){
        Context ctx=c.getApplicationContext();
        WORK.execute(()->{
            CloudState status=inspectCloud(ctx);
            if(status!=CloudState.READY){cb.result(null,cloudDescription(status));return;}
            try{
                Bundle args=new Bundle();args.putString("prompt",HealthAiPrompt.build(report));
                Bundle result=ctx.getContentResolver().call(URI,"generate_cloud",null,args);
                String answer=result==null?null:result.getString("text");
                if(answer==null||answer.trim().isEmpty())cb.result(null,result==null?"Gemini non raggiungibile.":result.getString("error","Analisi Gemini non disponibile."));
                else cb.result(answer.trim(),null);
            }catch(SecurityException e){cb.result(null,cloudDescription(CloudState.UNAUTHORIZED));}
            catch(Exception e){cb.result(null,"Gemini non disponibile. Riprova da MDO AI.");}
        });
    }
    interface AutoCallback { void result(String answer,String engine,String error); }
    static void askAuto(Context c,String report,AutoCallback cb){
        Context ctx=c.getApplicationContext();
        WORK.execute(()->{
            State trust=verify(ctx);
            if(trust!=State.READY){cb.result(null,null,description(trust));return;}
            try{
                Bundle args=new Bundle();args.putString("prompt",HealthAiPrompt.build(report));
                Bundle status=ctx.getContentResolver().call(URI,"status",null,null);
                boolean modern=status!=null&&status.getInt("protocol",1)>=3;
                if(!modern){cb.result(null,null,"Aggiorna MDO AI.");return;}
                args.putBoolean("online",true);
                Bundle result=ctx.getContentResolver().call(URI,"generate_auto_v3",null,args);
                String answer=result==null?null:result.getString("text");
                if(answer==null||answer.trim().isEmpty())cb.result(null,null,result==null?"MDO AI non disponibile.":result.getString("error","Analisi non disponibile."));
                else cb.result(answer.trim(),modern?result.getString("engine","Gemma"):"Gemma",null);
            }catch(SecurityException e){cb.result(null,null,description(State.UNAUTHORIZED));}
            catch(Exception e){cb.result(null,null,"MDO AI non raggiungibile. Riprova.");}
        });
    }
}
