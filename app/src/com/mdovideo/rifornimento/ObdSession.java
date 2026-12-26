package com.mdovideo.rifornimento;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothSocket;
import android.os.SystemClock;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
/** One bounded, explicitly requested read-only snapshot. No background polling. */
final class ObdSession implements Closeable {
    private static final UUID SPP=UUID.fromString("00001101-0000-1000-8000-00805F9B34FB");
    private static final Set<String> ALLOWED=new HashSet<>(Arrays.asList("ATZ","ATE0","ATL0","ATS0","ATH0","ATSP0","0100","0120","0140","0160","0180","01A0","01C0","01E0","01A6","ATDPN","ATSH7E0","ATSH7DF","ATSHDA10F1","ATSHDB33F1","222001"));
    static{for(ObdMetrics.Metric m:ObdMetrics.ALL)ALLOWED.add(String.format(Locale.ROOT,"01%02X",m.pid));}
    private final Set<Integer> supported=new LinkedHashSet<>();
    private final Map<Integer,Double> values=new LinkedHashMap<>();
    private final Map<Integer,Long> sampled=new LinkedHashMap<>();
    private boolean ready;
    private long slowAt;
    private int rawCursor;
    private final Map<Integer,String> raw=new LinkedHashMap<>();
    private final BluetoothSocket socket;
    private final ScheduledExecutorService timer=Executors.newSingleThreadScheduledExecutor();
    private volatile boolean closed=false;
    ObdSession(BluetoothDevice d)throws IOException{socket=d.createRfcommSocketToServiceRecord(SPP);}
    static final class Result {
        final Map<Integer,Double> values=new LinkedHashMap<>();
        final Set<Integer> supported=new LinkedHashSet<>();
        final Map<Integer,Long> sampled=new LinkedHashMap<>();
        final Map<Integer,String> raw=new LinkedHashMap<>();
    }
    interface Progress { void stage(ObdStatus.Stage stage); }
    boolean isOpen(){return !closed&&ready;}
    Result read(Progress progress)throws IOException {
        ScheduledFuture<?> deadline=timer.schedule(()->close(),60,TimeUnit.SECONDS);
        try{
            if(!ready){
                progress.stage(ObdStatus.Stage.CONNECTING);
                ScheduledFuture<?> connectLimit=timer.schedule(()->close(),12,TimeUnit.SECONDS);
                try{socket.connect();}finally{connectLimit.cancel(false);}
                progress.stage(ObdStatus.Stage.ADAPTER);
                for(String cmd:new String[]{"ATZ","ATE0","ATL0","ATS0","ATH0","ATSP0"}){
                    String response=command(cmd);
                    if(!cmd.equals("ATZ")&&!response.toUpperCase(Locale.ROOT).contains("OK"))throw new IOException("ELM327 init: "+cmd);
                }
                progress.stage(ObdStatus.Stage.WAIT_ECU);
                for(int base=0;base<=0xE0;base+=0x20){
                    byte[] map=ObdData.payload(command(String.format(Locale.ROOT,"01%02X",base)),base,4);
                    if(map==null){if(base==0)throw new IOException("Centralina senza risposta");break;}
                    for(int pid=base+1;pid<=base+32&&pid<=255;pid++)if((pid%32)!=0&&ObdData.supports(map,base,pid))supported.add(pid);
                    if(!ObdData.supports(map,base,base+32))break;
                }
                ready=true;progress.stage(ObdStatus.Stage.ECU);
            }
            long now=SystemClock.elapsedRealtime();
            boolean hasFast=false;for(int pid:supported)if(ObdMetrics.fast(pid))hasFast=true;
            boolean slow=!hasFast||slowAt==0||now-slowAt>=15000L;
            int received=0;
            for(ObdMetrics.Metric m:ObdMetrics.ALL){
                if(!supported.contains(m.pid)||(!slow&&!ObdMetrics.fast(m.pid)&&!(m.pid==0x10&&!supported.contains(0x5E))))continue;
                Double v=ObdData.decode(m.pid,command(String.format(Locale.ROOT,"01%02X",m.pid)));
                if(v!=null){values.put(m.pid,v);sampled.put(m.pid,SystemClock.elapsedRealtime());received++;}
                else{values.remove(m.pid);sampled.remove(m.pid);}
            }
            if(slow)slowAt=SystemClock.elapsedRealtime();
            List<Integer> unknown=new ArrayList<>();for(int pid:supported)if(ObdMetrics.get(pid)==null)unknown.add(pid);
            if(!unknown.isEmpty()){
                int pid=unknown.get(rawCursor++%unknown.size());
                String value=ObdData.rawPayload(command(String.format(Locale.ROOT,"01%02X",pid)),pid);
                if(value!=null){raw.put(pid,value);sampled.put(pid,SystemClock.elapsedRealtime());received++;}else{raw.remove(pid);sampled.remove(pid);}
            }
            if(received==0)throw new IOException("Nessuna risposta nuova valida al campione");
            Result r=new Result();r.supported.addAll(supported);r.values.putAll(values);r.sampled.putAll(sampled);r.raw.putAll(raw);return r;
        }catch(IOException|RuntimeException e){close();throw e;}
        finally{deadline.cancel(false);}
    }
    String testFiatOdometer()throws IOException {
        // Only called by the existing socket owner after a fresh stationary sample.
        String standard=command("01A6");
        Double standardKm=ObdData.decode(0xA6,standard);
        if(standardKm!=null&&standardKm>0&&standardKm<=3000000)return "STANDARD|"+standardKm+"|01 A6";
        String protocolRaw=command("ATDPN");
        int protocol=FiatOdometer.protocol(protocolRaw);
        if(protocol<0)return "NO|0|Protocollo CAN non identificato: "+FiatOdometer.response(protocolRaw);
        boolean extended=protocol==7||protocol==9;
        String physical=extended?"ATSHDA10F1":"ATSH7E0";
        String restore=extended?"ATSHDB33F1":"ATSH7DF";
        try{
            String ack=command(physical);
            if(!ack.trim().equalsIgnoreCase("OK"))return "NO|0|Header rifiutato dal modulo: "+FiatOdometer.response(ack);
            String raw=command("222001");
            Double km=FiatOdometer.decode(raw);
            String path=extended?"CAN 29 bit":"CAN 11 bit (variante sperimentale)";
            return km==null?"NO|0|"+path+" · "+FiatOdometer.response(raw):"FIAT|"+km+"|"+path+" · "+FiatOdometer.response(raw);
        }finally{
            // Restore the standard functional address, otherwise discard socket.
            if(!closed){try{if(!command(restore).trim().equalsIgnoreCase("OK"))close();}catch(IOException|RuntimeException e){close();}}
        }
    }
    private boolean allowedDeclared(String cmd){return cmd.matches("01[0-9A-F]{2}")&&supported.contains(Integer.parseInt(cmd.substring(2),16));}
    private String command(String cmd)throws IOException{
        if(closed||!ALLOWED.contains(cmd)&&!allowedDeclared(cmd))throw new IOException("Sessione chiusa o comando non consentito");
        ScheduledFuture<?> limit=timer.schedule(()->close(),9,TimeUnit.SECONDS);
        try{
            OutputStream out=socket.getOutputStream();out.write((cmd+"\r").getBytes(java.nio.charset.StandardCharsets.US_ASCII));out.flush();
            InputStream in=socket.getInputStream();StringBuilder b=new StringBuilder();int ch;
            while((ch=in.read())!=-1){if(ch=='>')return b.toString();if(b.length()>=8192)throw new IOException("Risposta OBD troppo lunga");b.append((char)ch);}
            throw new IOException("Connessione OBD interrotta");
        }finally{limit.cancel(false);}
    }
    public synchronized void close(){if(closed)return;closed=true;try{socket.close();}catch(IOException ignored){}timer.shutdownNow();}
}

