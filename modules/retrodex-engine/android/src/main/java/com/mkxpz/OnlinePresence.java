package com.mkxpz;

import android.content.Context;
import android.util.Log;

import java.io.File;
import java.io.FileInputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

import org.json.JSONObject;

/**
 * Retrodex "players online" counter: while a game is on screen, the engine
 * process tells the server "this session is in a game" once a minute (the app
 * is paused meanwhile). When the game is closed or left in the background the
 * signals stop and the server drops the session within 150 s.
 *
 * The app writes filesDir/retrodex/online.json (session id, server URL and
 * public key) only while the counter is on; without that file nothing is sent.
 */
public final class OnlinePresence {
    private static final String TAG = "RetrodexOnline";
    public static final String FILE_NAME = "online.json";
    private static final long PERIOD_S = 60;

    private static ScheduledExecutorService timer;

    private OnlinePresence() {}

    /** Called when the game activity becomes visible. */
    public static synchronized void start(Context context) {
        if (timer != null) return;
        final JSONObject cfg = read(context);
        if (cfg == null) return;
        timer = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "retrodex-online");
            t.setDaemon(true);
            return t;
        });
        timer.scheduleAtFixedRate(() -> beat(cfg), 0, PERIOD_S, TimeUnit.SECONDS);
    }

    /** Called when the game activity is hidden or closed. */
    public static synchronized void stop() {
        if (timer == null) return;
        timer.shutdownNow();
        timer = null;
    }

    private static JSONObject read(Context context) {
        File f = new File(new File(context.getFilesDir(), "retrodex"), FILE_NAME);
        if (!f.isFile() || f.length() > 4096) return null;
        try (FileInputStream in = new FileInputStream(f)) {
            byte[] bytes = new byte[(int) f.length()];
            int n = 0;
            while (n < bytes.length) {
                int r = in.read(bytes, n, bytes.length - n);
                if (r < 0) break;
                n += r;
            }
            JSONObject cfg = new JSONObject(new String(bytes, 0, n, StandardCharsets.UTF_8));
            if (cfg.optString("id").isEmpty() || !cfg.optString("url").startsWith("https://")
                    || cfg.optString("key").isEmpty()) return null;
            return cfg;
        } catch (Exception e) {
            Log.w(TAG, "Cannot read " + f, e);
            return null;
        }
    }

    private static void beat(JSONObject cfg) {
        HttpURLConnection conn = null;
        try {
            JSONObject body = new JSONObject()
                .put("session_id", cfg.getString("id"))
                .put("in_game", true)
                .put("live", true);
            conn = (HttpURLConnection) new URL(cfg.getString("url") + "/rest/v1/rpc/retrodex_heartbeat").openConnection();
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(10000);
            conn.setRequestMethod("POST");
            conn.setDoOutput(true);
            conn.setRequestProperty("apikey", cfg.getString("key"));
            conn.setRequestProperty("Authorization", "Bearer " + cfg.getString("key"));
            conn.setRequestProperty("Content-Type", "application/json");
            try (OutputStream out = conn.getOutputStream()) {
                out.write(body.toString().getBytes(StandardCharsets.UTF_8));
            }
            conn.getResponseCode();
        } catch (Exception e) {
            // Offline or server down: the next minute tries again.
        } finally {
            if (conn != null) conn.disconnect();
        }
    }
}
