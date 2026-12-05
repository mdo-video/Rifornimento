package com.mdovideo.rifornimento;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import java.util.HashSet;
import java.util.Arrays;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * Aggiornamento dall'app: cerca l'ultima release pubblica del repository GitHub,
 * scarica l'APK e lo passa all'installer di Android (che chiede conferma).
 * L'APK deve essere firmato con lo stesso debug.keystore, altrimenti Android lo rifiuta.
 */
final class Updater {

    /** Repository GitHub con le release (pubblico). Allegare alla release il file .apk. */
    static final String REPO = "mdo-video/Rifornimento";

    private Updater() { }

    static final class Info {
        String version = "";
        String notes = "";
        String url = "";
        long size;
        String digest="";
    }

    static String installed(Context c) {
        try {
            String v = c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName;
            return v == null ? "0" : v;
        } catch (Exception e) {
            return "0";
        }
    }

    /** Ultima release con un APK, oppure null se non ce ne sono. */
    static Info latest() throws IOException {
        // Public release asset: independent of the REST API request quota.
        try {
            HttpURLConnection metadata=openDownload("https://github.com/"+REPO+"/releases/latest/download/update.json");
            try{return parseLatest(readAll(metadata.getInputStream()));}
            finally{metadata.disconnect();}
        }catch(IOException unavailable){
            android.util.Log.w("Rifornimento","Manifest aggiornamenti non disponibile; fallback API",unavailable);
        }
        HttpURLConnection c = open("https://api.github.com/repos/" + REPO + "/releases/latest");
        try {
            c.setRequestProperty("Accept", "application/vnd.github+json");
            int code = c.getResponseCode();
            if(code==403||code==429){
                if("0".equals(c.getHeaderField("X-RateLimit-Remaining"))||code==429)throw new IOException("Limite temporaneo delle richieste GitHub. Riprova più tardi.");
                throw new IOException("GitHub: accesso temporaneamente non disponibile (HTTP "+code+").");
            }
            if(code==404)throw new IOException("Nessuna release pubblica trovata su GitHub.");
            if (code != 200) throw new IOException("GitHub: errore HTTP " + code);
            return parseLatest(readAll(c.getInputStream()));
        } finally { c.disconnect(); }
    }

    private static Info parseLatest(String body)throws IOException{
        try{
            JSONObject j = new JSONObject(body);
            Info info = new Info();
            info.version = j.optString("tag_name", "");
            if(!ReleaseIntegrity.tag(info.version)||j.optBoolean("draft")||j.optBoolean("prerelease"))throw new IOException("Versione GitHub non valida");
            info.notes = j.optString("body", "");
            JSONArray assets = j.optJSONArray("assets");
            if (assets != null) {
                for (int i = 0; i < assets.length(); i++) {
                    JSONObject a = assets.getJSONObject(i);
                    if ("Rifornimento.apk".equals(a.optString("name", ""))) {
                        info.url = a.optString("browser_download_url", "");
                        info.size = a.optLong("size", 0);
                        info.digest = a.optString("digest", "");
                        if(!ReleaseIntegrity.asset(info.url,info.version)||!ReleaseIntegrity.digest(info.digest)||info.size<=0||info.size>150L*1024*1024)throw new IOException("Metadati APK non validi");
                        break;
                    }
                }
            }
            if(info.url.isEmpty())throw new IOException("Release pubblicata, ma APK non ancora disponibile.");
            return info;
        } catch (JSONException e) {
            throw new IOException("Risposta GitHub non valida");
        }
    }

    /** Confronto per numeri: 1.10 > 1.9, "v1.1" = "1.1". */
    static boolean newer(String remote, String local) {
        int[] r = parts(remote);
        int[] l = parts(local);
        int n = Math.max(r.length, l.length);
        for (int i = 0; i < n; i++) {
            int a = i < r.length ? r[i] : 0;
            int b = i < l.length ? l[i] : 0;
            if (a != b) return a > b;
        }
        return false;
    }

    private static int[] parts(String v) {
        String s = v.trim().replaceAll("[^0-9.]", "");
        if (s.length() == 0) return new int[]{0};
        String[] p = s.split("\\.");
        int[] out = new int[p.length];
        for (int i = 0; i < p.length; i++) {
            try {
                out[i] = Integer.parseInt(p[i]);
            } catch (NumberFormatException e) {
                out[i] = 0;
            }
        }
        return out;
    }

    private static File cached(Context c) { return new File(c.getFilesDir(), "ready-update.apk"); }

    static String cachedVersion(Context c){
        try{
            File file=cached(c);
            if(!file.isFile())return "";
            if(!verifiedCache(c,file,null))return "";
            validate(c,file,null);
            PackageInfo p=c.getPackageManager().getPackageArchiveInfo(file.getAbsolutePath(),0);
            return p==null||p.versionName==null?"":p.versionName;
        }catch(Exception e){return "";}
    }

    static volatile long downloadedBytes=0, expectedBytes=0;
    static volatile boolean downloading=false;


    private static void validate(Context c, File file, String expected) throws IOException {
        PackageManager pm = c.getPackageManager();
        try {
            PackageInfo incoming = pm.getPackageArchiveInfo(file.getAbsolutePath(), PackageManager.GET_SIGNATURES);
            PackageInfo current = pm.getPackageInfo(c.getPackageName(), PackageManager.GET_SIGNATURES);
            if (incoming == null || !c.getPackageName().equals(incoming.packageName)
                    || incoming.versionCode <= current.versionCode
                    || !newer(incoming.versionName, current.versionName)
                    || (expected != null && (newer(expected, incoming.versionName) || newer(incoming.versionName, expected)))
                    || incoming.signatures == null || current.signatures == null
                    || !new HashSet<Signature>(Arrays.asList(incoming.signatures)).equals(new HashSet<Signature>(Arrays.asList(current.signatures))))
                throw new IOException("APK non compatibile o firma non valida");
        } catch (PackageManager.NameNotFoundException e) { throw new IOException(e); }
    }

    private static boolean verifiedCache(Context c,File file,Info info)throws IOException{
        android.content.SharedPreferences p=c.getSharedPreferences("verified_update",Context.MODE_PRIVATE);
        String version=p.getString("version",""),digest=p.getString("digest","");long size=p.getLong("size",0);
        if(info!=null&&(!version.equals(info.version)||!digest.equals(info.digest)||size!=info.size))return false;
        if(!ReleaseIntegrity.tag(version)||!ReleaseIntegrity.matches(file,digest,size))return false;
        validate(c,file,version);return true;
    }
    static synchronized boolean ready(Context c, Info info) {
        File file = cached(c);
        if (!file.isFile()) return false;
        try { return verifiedCache(c,file,info); }
        catch (IOException e) { return false; }
    }

    static synchronized void prepare(Context c, Info info) throws IOException {
        if(info==null||!ReleaseIntegrity.asset(info.url,info.version)||!ReleaseIntegrity.digest(info.digest)||info.size<=0||info.size>150L*1024*1024)throw new IOException("Metadati APK non validi");
        if (ready(c,info)) return;
        File tmp = new File(c.getFilesDir(),"update-download.tmp");
        HttpURLConnection conn = openDownload(info.url);
        long total=0;
        downloadedBytes=0;expectedBytes=info.size;downloading=true;
        try {
            if (conn.getResponseCode()!=200) throw new IOException("Download: errore "+conn.getResponseCode());
            try(InputStream in=conn.getInputStream();FileOutputStream out=new FileOutputStream(tmp)){
                byte[] buf=new byte[65536];int n;
                while((n=in.read(buf))!=-1){
                    if(Thread.currentThread().isInterrupted())throw new IOException("Download sospeso");
                    total+=n;downloadedBytes=total;
                    if(total>150L*1024*1024)throw new IOException("APK troppo grande");
                    out.write(buf,0,n);
                }
                out.getFD().sync();
            }
            if(info.size>0 && total!=info.size)throw new IOException("Download incompleto");
            if(!ReleaseIntegrity.matches(tmp,info.digest,info.size))throw new IOException("SHA-256 APK non corrispondente");
            validate(c,tmp,info.version);
            if(!tmp.renameTo(cached(c)))throw new IOException("Salvataggio APK non riuscito");
            if(!c.getSharedPreferences("verified_update",Context.MODE_PRIVATE).edit().putString("version",info.version).putString("digest",info.digest).putLong("size",info.size).commit()){cached(c).delete();throw new IOException("Verifica APK non salvata");}
        } finally {downloading=false;conn.disconnect();tmp.delete();}
    }

    static void install(Context c, Info info) throws IOException {
        prepare(c,info);
        installReady(c);
    }

    static synchronized void installReady(Context c) throws IOException {
        File file=cached(c);
        if(!verifiedCache(c,file,null))throw new IOException("APK non verificato: cerca nuovamente aggiornamenti");
        validate(c,file,null);
        PackageInstaller pi=c.getPackageManager().getPackageInstaller();
        PackageInstaller.SessionParams params=new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
        int id=pi.createSession(params);
        PackageInstaller.Session session=pi.openSession(id);
        boolean committed=false;
        try {
            try(InputStream in=new FileInputStream(file);OutputStream out=session.openWrite("base.apk",0,file.length())){
                byte[] buf=new byte[65536];int n;
                while((n=in.read(buf))!=-1)out.write(buf,0,n);
                session.fsync(out);
            }
            Intent done=new Intent(c,InstallReceiver.class);
            PendingIntent pending=PendingIntent.getBroadcast(c,id,done,0x08000000|0x02000000);
            session.commit(pending.getIntentSender());
            committed=true;
        } finally {
            if(!committed)try{session.abandon();}catch(Exception ignored){}
            session.close();
        }
    }

    private static HttpURLConnection openDownload(String initial)throws IOException{
        URL url=new URL(initial);
        for(int i=0;i<5;i++){
            if(!ReleaseIntegrity.downloadHost(url))throw new IOException("Origine download non autorizzata");
            HttpURLConnection c=open(url.toExternalForm());int status=c.getResponseCode();
            if(status==200)return c;
            String next=c.getHeaderField("Location");c.disconnect();
            if((status!=301&&status!=302&&status!=303&&status!=307&&status!=308)||next==null)throw new IOException("Download: errore "+status);
            url=new URL(url,next);
        }
        throw new IOException("Troppi reindirizzamenti");
    }
    private static HttpURLConnection open(String url) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(60000);
        c.setRequestProperty("User-Agent", "Rifornimento-Android");
        c.setUseCaches(false);
        c.setInstanceFollowRedirects(false);
        return c;
    }

    private static String readAll(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        try{while ((n = in.read(buf)) > 0){if(out.size()+n>2*1024*1024)throw new IOException("Risposta GitHub troppo grande");out.write(buf, 0, n);}}finally{in.close();}
        return out.toString("UTF-8");
    }
}
