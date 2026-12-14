package com.mdovideo.rifornimento;
import java.util.Locale;
/** Explicit connection phases: an SPP socket is not proof of ECU communication. */
final class ObdStatus {
    enum Stage{IDLE,CONNECTING,ADAPTER,WAIT_ECU,ECU,READ_OK,ERROR}
    enum Dashboard{
        CONNECTED("Collegato"),DISCONNECTED("Scollegato"),UNCONFIGURED("Non configurato"),CONNECTING("Connessione in corso");
        final String label;
        Dashboard(String label){this.label=label;}
    }
    static Dashboard dashboard(boolean configured,boolean permitted,Stage stage,boolean monitor,boolean scanning){
        if(!configured)return Dashboard.UNCONFIGURED;
        if(!permitted||!monitor)return Dashboard.DISCONNECTED;
        if(stage==Stage.READ_OK)return Dashboard.CONNECTED;
        if(scanning||stage==Stage.CONNECTING||stage==Stage.ADAPTER||stage==Stage.WAIT_ECU||stage==Stage.ECU)
            return Dashboard.CONNECTING;
        return Dashboard.DISCONNECTED;
    }
    static String label(Stage s){
        switch(s){
            case CONNECTING:return "Connessione Bluetooth…";
            case ADAPTER:return "Bluetooth collegato";
            case WAIT_ECU:return "Bluetooth collegato · ricerca centralina";
            case ECU:return "Centralina collegata";
            case READ_OK:return "Lettura OBD riuscita";
            case ERROR:return "Collegamento non riuscito";
            default:return "Non collegato";
        }
    }
    static String failure(Stage s){
        switch(s){
            case ADAPTER:return "Bluetooth collegato, adattatore ELM327 non risponde correttamente";
            case WAIT_ECU:return "Bluetooth collegato, centralina non risponde: verifica il quadro";
            case ECU:return "Centralina raggiunta, nessun dato valido letto";
            default:return "Connessione Bluetooth non riuscita: verifica modulo acceso e altre app OBD chiuse";
        }
    }
    static boolean likelyAdapter(String name){
        if(name==null)return false;
        String n=name.toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]","");
        return n.startsWith("OBD")||n.contains("ELM327")||n.startsWith("VLINKER")||n.startsWith("ICARPRO")||n.startsWith("VGATE");
    }
}
