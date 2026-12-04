package com.mdovideo.rifornimento;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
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
        HttpURLConnection c = open("https://api.github.com/repos/" + REPO + "/releases/latest");
        try {
            c.setRequestProperty("Accept", "application/vnd.github+json");
            int code = c.getResponseCode();
            if (code == 404) return null;
            if (code != 200) throw new IOException("GitHub: errore " + code);
            String body = readAll(c.getInputStream());
            JSONObject j = new JSONObject(body);
            Info info = new Info();
            info.version = j.optString("tag_name", "");
            info.notes = j.optString("body", "");
            JSONArray assets = j.optJSONArray("assets");
            if (assets != null) {
                for (int i = 0; i < assets.length(); i++) {
                    JSONObject a = assets.getJSONObject(i);
                    if (a.optString("name", "").toLowerCase().endsWith(".apk")) {
                        info.url = a.optString("browser_download_url", "");
                        info.size = a.optLong("size", 0);
                        break;
                    }
                }
            }
            return info.url.length() == 0 || info.version.length() == 0 ? null : info;
        } catch (JSONException e) {
            throw new IOException("Risposta GitHub non valida");
        } finally {
            c.disconnect();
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

    /** Scarica l'APK dentro una sessione dell'installer e la conferma; poi Android chiede il consenso. */
    static void install(Context c, Info info) throws IOException {
        HttpURLConnection conn = open(info.url);
        try {
            if (conn.getResponseCode() != 200) throw new IOException("Download: errore " + conn.getResponseCode());
            PackageInstaller pi = c.getPackageManager().getPackageInstaller();
            PackageInstaller.SessionParams params =
                    new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
            int id = pi.createSession(params);
            PackageInstaller.Session s = pi.openSession(id);
            try {
                InputStream in = conn.getInputStream();
                OutputStream out = s.openWrite("update", 0, info.size > 0 ? info.size : -1);
                try {
                    byte[] buf = new byte[65536];
                    int n;
                    while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                    s.fsync(out);
                } finally {
                    out.close();
                    in.close();
                }
                Intent done = new Intent(c, InstallReceiver.class);
                // FLAG_UPDATE_CURRENT | FLAG_MUTABLE (l'installer deve poter aggiungere i dati).
                PendingIntent pending = PendingIntent.getBroadcast(c, id, done, 0x08000000 | 0x02000000);
                s.commit(pending.getIntentSender());
            } catch (IOException e) {
                s.abandon();
                throw e;
            } finally {
                s.close();
            }
        } finally {
            conn.disconnect();
        }
    }

    private static HttpURLConnection open(String url) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(60000);
        c.setRequestProperty("User-Agent", "Rifornimento-Android");
        return c;
    }

    private static String readAll(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        in.close();
        return out.toString("UTF-8");
    }
}
