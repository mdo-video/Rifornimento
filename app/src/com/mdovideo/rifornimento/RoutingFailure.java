package com.mdovideo.rifornimento;
import java.io.IOException;
import java.util.Locale;
import java.util.regex.*;

final class RoutingFailure extends IOException {
    static final int UNKNOWN=0,MISSING=1,START=2,END=3,MEMORY=4,TIMEOUT=5,DAMAGED=6,NO_TRACK=7;
    final int kind; final String tile,detail;
    private static final Pattern TILE=Pattern.compile("(?i)\\b[EW][0-9]{1,3}_[NS][0-9]{1,2}\\.rd5\\b");
    RoutingFailure(int kind,String tile,String detail,String message){super("BRouter: "+message);this.kind=kind;this.tile=tile;this.detail=detail;}
    static RoutingFailure missing(String tile){return new RoutingFailure(MISSING,tile,"","manca la mappa "+tile+".");}
    static RoutingFailure classify(String raw){
        String detail=raw==null?"nessun percorso restituito":raw.replaceAll("[\\p{Cntrl}]+"," ").trim();
        if(detail.length()>300)detail=detail.substring(0,300);
        String s=detail.toLowerCase(Locale.ROOT);
        Matcher m=TILE.matcher(detail);String tile=m.find()?m.group().toUpperCase(Locale.ROOT).replace(".RD5",".rd5"):"";
        if(s.contains("datafile")&&s.contains("not found")&&!tile.isEmpty())return new RoutingFailure(MISSING,tile,detail,"manca la mappa "+tile+".");
        if(s.contains("error reading datafile")||s.contains("checksum")||s.contains("version mismatch"))return new RoutingFailure(DAMAGED,tile,detail,"errore di lettura della mappa"+(tile.isEmpty()?"":" "+tile)+". Verifica il file, senza riscaricare tutte le zone.");
        if(s.contains("memory limit")||s.contains("outofmemory"))return new RoutingFailure(MEMORY,"",detail,"memoria insufficiente per questo percorso. Chiudi altre app o prova un viaggio più breve.");
        if(s.contains("timeout")||s.contains("watchdog"))return new RoutingFailure(TIMEOUT,"",detail,"tempo massimo di calcolo raggiunto. Riprova o imposta una tappa intermedia.");
        if(s.contains("start island")||s.contains("from-position")||s.contains("start-position"))return new RoutingFailure(START,"",detail,"partenza non collegata alla rete stradale utilizzabile. Prova un indirizzo stradale vicino.");
        if(s.contains("target island")||s.contains("to-position")||s.contains("target-position"))return new RoutingFailure(END,"",detail,"destinazione non collegata alla rete stradale utilizzabile. Prova un indirizzo stradale vicino.");
        if(s.contains("not mapped")||s.contains("no track found")||raw==null)return new RoutingFailure(NO_TRACK,"",detail,"nessun percorso trovato con il profilo selezionato. Prova indirizzi stradali precisi o un altro stile di viaggio.");
        return new RoutingFailure(UNKNOWN,"",detail,"errore del motore offline. Dettagli disponibili.");
    }
    RoutingFailure reversed(){
        if(kind==START)return new RoutingFailure(END,tile,detail,"destinazione non collegata alla rete stradale utilizzabile nel ritorno.");
        if(kind==END)return new RoutingFailure(START,tile,detail,"partenza non collegata alla rete stradale utilizzabile nel ritorno.");
        return this;
    }
    boolean endpointFailure(){return kind==START||kind==END;}
    static int retryMemory(int current,long heapBytes,long availableBytes){
        long budget=Math.min(heapBytes/2,availableBytes/2);
        int next=(int)Math.min(144,budget/1048576);
        return next>=current+16?next:current;
    }
}
