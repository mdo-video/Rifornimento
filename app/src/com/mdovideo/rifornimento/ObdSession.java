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
    private static final Set<String> ALLOWED=new HashSet<>(Arrays.asList("ATZ","ATE0","ATL0","ATS0","ATH0","ATSP0","0100","0120","0140","010C","010D","0105","0110","012F","0142","015E"));
    private final BluetoothSocket socket;
    private final ScheduledExecutorService timer=Executors.newSingleThreadScheduledExecutor();
    private volatile boolean closed=false;
    ObdSession(BluetoothDevice d)throws IOException{socket=d.createRfcommSocketToServiceRecord(SPP);}
    static final class Result {
        final Map<Integer,Double> values=new LinkedHashMap<>();
        final Set<Integer> supported=new LinkedHashSet<>();
    }
    interface Progress { void stage(ObdStatus.Stage stage); }
    Result read(Progress progress)throws IOException {
        ScheduledFuture<?> deadline=timer.schedule(()->close(),45,TimeUnit.SECONDS);
        try{
            progress.stage(ObdStatus.Stage.CONNECTING);
            socket.connect();
            progress.stage(ObdStatus.Stage.ADAPTER);
            for(String cmd:new String[]{"ATZ","ATE0","ATL0","ATS0","ATH0","ATSP0"}){
                String response=command(cmd);
                if(!cmd.equals("ATZ")&&!response.toUpperCase(Locale.ROOT).contains("OK"))
                    throw new IOException("Inizializzazione ELM327 non riuscita: "+cmd);
            }
            progress.stage(ObdStatus.Stage.WAIT_ECU);
            byte[] b0=ObdData.payload(command("0100"),0,4);
            if(b0==null)throw new IOException("Centralina senza risposta OBD valida. Verifica quadro acceso e adattatore.");
            progress.stage(ObdStatus.Stage.ECU);
            byte[] b20=ObdData.supports(b0,0,0x20)?ObdData.payload(command("0120"),0x20,4):null;
            byte[] b40=ObdData.supports(b20,0x20,0x40)?ObdData.payload(command("0140"),0x40,4):null;
            Result result=new Result();
            for(int pid:new int[]{0x2F,0x5E,0x0D,0x0C,0x05,0x42,0x10}){
                int base=pid<=0x20?0:pid<=0x40?0x20:0x40;
                byte[] map=base==0?b0:base==0x20?b20:b40;
                if(!ObdData.supports(map,base,pid))continue;
                result.supported.add(pid);
                Double v=ObdData.decode(pid,command(String.format(Locale.ROOT,"01%02X",pid)));
                if(v!=null)result.values.put(pid,v);
            }
            return result;
        }finally{deadline.cancel(false);close();}
    }
    private String command(String cmd)throws IOException{
        if(closed||!ALLOWED.contains(cmd))throw new IOException("Sessione chiusa o comando non consentito");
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
