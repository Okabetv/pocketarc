package com.mkxpz;

import android.app.ActivityManager;
import android.app.ApplicationExitInfo;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Process;
import android.util.Log;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/**
 * Retrodex: error reports kept on the phone until the app sends them
 * (see src/lib/error-report.ts). Each report is one JSON file in
 * filesDir/retrodex/reports. Nothing here touches the network.
 *
 * Sources: the engine's error dialogs (Ruby exceptions shown by mkxp-z),
 * abnormal process exits read from ApplicationExitInfo at the next start
 * (native crashes, ANRs, signals), and JS errors saved by the app.
 */
public final class ErrorReports {
    private static final String TAG = "RetrodexReports";
    private static final int MAX_FILES = 30;
    private static final int MAX_LOG_CHARS = 60000;
    private static final String PREFS = "retrodex_reports";
    private static final String PREF_LAST_EXIT = "last_exit_ts";
    private static final String GAME_FILE = ".engine-game";

    private ErrorReports() {}

    public static File dir(Context ctx) {
        File d = new File(new File(ctx.getFilesDir(), "retrodex"), "reports");
        if (!d.isDirectory())
            d.mkdirs();
        return d;
    }

    /** Saves one report (adds id and occurred_at when missing). Never throws. */
    public static void save(Context ctx, JSONObject report) {
        try {
            File d = dir(ctx);
            if (!report.has("occurred_at"))
                report.put("occurred_at", iso(System.currentTimeMillis()));
            String id = System.currentTimeMillis() + "-" + UUID.randomUUID().toString().substring(0, 8);
            File part = new File(d, id + ".part");
            try (FileOutputStream os = new FileOutputStream(part)) {
                os.write(report.toString().getBytes(StandardCharsets.UTF_8));
            }
            if (!part.renameTo(new File(d, id + ".json")))
                part.delete();
            trim(d);
        } catch (Exception e) {
            Log.w(TAG, "cannot save report", e);
        }
    }

    /** Keeps only the newest MAX_FILES reports. */
    private static void trim(File d) {
        File[] files = d.listFiles((f, name) -> name.endsWith(".json"));
        if (files == null || files.length <= MAX_FILES)
            return;
        Arrays.sort(files, (a, b) -> a.getName().compareTo(b.getName()));
        for (int i = 0; i < files.length - MAX_FILES; i++)
            files[i].delete();
    }

    /** Remembers which game the engine process is running (read for crash reports). */
    public static void markGame(Context ctx, String gamePath) {
        try {
            File f = new File(dir(ctx), GAME_FILE);
            if (gamePath == null) {
                f.delete();
                return;
            }
            try (FileOutputStream os = new FileOutputStream(f)) {
                os.write(gamePath.getBytes(StandardCharsets.UTF_8));
            }
        } catch (Exception e) {
            Log.w(TAG, "cannot mark game", e);
        }
    }

    private static String lastGame(Context ctx) {
        try {
            File f = new File(dir(ctx), GAME_FILE);
            if (f.isFile())
                return new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
        } catch (Exception ignored) {
        }
        return null;
    }

    /** The last lines this process wrote to logcat (apps can read their own). */
    public static String logTail() {
        StringBuilder sb = new StringBuilder();
        java.lang.Process p = null;
        try {
            // The engine and app tags at any level; other tags (Android UI,
            // vendor services) only from warnings up, so the tail keeps what
            // matters for a game problem instead of system noise.
            p = new ProcessBuilder("logcat", "-d", "-t", "400", "-v", "time",
                    "--pid=" + Process.myPid(),
                    "mkxp:V", "SDL:V", "SDL/APP:V", "SDL/AUDIO:V", "openal:V",
                    "RetrodexReports:V", "mkxp-z[Activity]:V", "ReactNativeJS:V",
                    "AndroidRuntime:V", "libc:V", "DEBUG:V", "*:W")
                    .redirectErrorStream(true).start();
            try (BufferedReader r = new BufferedReader(
                    new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = r.readLine()) != null) {
                    sb.append(line).append('\n');
                    if (sb.length() > MAX_LOG_CHARS * 2)
                        sb.delete(0, sb.length() - MAX_LOG_CHARS);
                }
            }
        } catch (Exception e) {
            sb.append("(logcat not available: ").append(e).append(")");
        } finally {
            if (p != null)
                p.destroy();
        }
        if (sb.length() > MAX_LOG_CHARS)
            sb.delete(0, sb.length() - MAX_LOG_CHARS);
        return sb.toString();
    }

    /**
     * The phone's graphics driver (GL_RENDERER, vendor and version), read
     * from a tiny offscreen OpenGL ES context of our own. The engine's own
     * log lines about it are long gone from logcat by the time a player
     * reports a problem. The display is never terminated: the game uses it.
     */
    private static String glInfo() {
        android.opengl.EGLDisplay dpy = null;
        android.opengl.EGLContext ctx = null;
        android.opengl.EGLSurface surf = null;
        try {
            dpy = android.opengl.EGL14.eglGetDisplay(android.opengl.EGL14.EGL_DEFAULT_DISPLAY);
            int[] ver = new int[2];
            if (!android.opengl.EGL14.eglInitialize(dpy, ver, 0, ver, 1))
                return null;
            int[] attrs = {
                android.opengl.EGL14.EGL_RENDERABLE_TYPE, android.opengl.EGL14.EGL_OPENGL_ES2_BIT,
                android.opengl.EGL14.EGL_SURFACE_TYPE, android.opengl.EGL14.EGL_PBUFFER_BIT,
                android.opengl.EGL14.EGL_NONE };
            android.opengl.EGLConfig[] configs = new android.opengl.EGLConfig[1];
            int[] count = new int[1];
            if (!android.opengl.EGL14.eglChooseConfig(dpy, attrs, 0, configs, 0, 1, count, 0) || count[0] == 0)
                return null;
            ctx = android.opengl.EGL14.eglCreateContext(dpy, configs[0], android.opengl.EGL14.EGL_NO_CONTEXT,
                    new int[] { android.opengl.EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, android.opengl.EGL14.EGL_NONE }, 0);
            surf = android.opengl.EGL14.eglCreatePbufferSurface(dpy, configs[0],
                    new int[] { android.opengl.EGL14.EGL_WIDTH, 1, android.opengl.EGL14.EGL_HEIGHT, 1, android.opengl.EGL14.EGL_NONE }, 0);
            if (ctx == null || ctx == android.opengl.EGL14.EGL_NO_CONTEXT || surf == null
                    || !android.opengl.EGL14.eglMakeCurrent(dpy, surf, surf, ctx))
                return null;
            int[] maxTex = new int[1];
            android.opengl.GLES20.glGetIntegerv(android.opengl.GLES20.GL_MAX_TEXTURE_SIZE, maxTex, 0);
            return "Renderer: " + android.opengl.GLES20.glGetString(android.opengl.GLES20.GL_RENDERER)
                    + "\nVendor: " + android.opengl.GLES20.glGetString(android.opengl.GLES20.GL_VENDOR)
                    + "\nVersion: " + android.opengl.GLES20.glGetString(android.opengl.GLES20.GL_VERSION)
                    + "\nMax texture size: " + maxTex[0];
        } catch (Throwable e) {
            return null;
        } finally {
            if (dpy != null) {
                android.opengl.EGL14.eglMakeCurrent(dpy, android.opengl.EGL14.EGL_NO_SURFACE,
                        android.opengl.EGL14.EGL_NO_SURFACE, android.opengl.EGL14.EGL_NO_CONTEXT);
                if (surf != null && surf != android.opengl.EGL14.EGL_NO_SURFACE)
                    android.opengl.EGL14.eglDestroySurface(dpy, surf);
                if (ctx != null && ctx != android.opengl.EGL14.EGL_NO_CONTEXT)
                    android.opengl.EGL14.eglDestroyContext(dpy, ctx);
            }
        }
    }

    /**
     * A problem the player reports from the in-game menu (something wrong
     * that is not a crash, e.g. a black map): engine log, graphics driver and
     * game, sent like the other reports.
     */
    public static void saveUserReport(Context ctx, String gamePath) {
        try {
            JSONObject r = new JSONObject();
            r.put("kind", "user_report");
            r.put("message", "Problem reported by the player");
            r.put("game_path", gamePath);
            r.put("log_tail", logTail());
            JSONObject extra = new JSONObject();
            String gl = glInfo();
            if (gl != null)
                extra.put("gl", gl);
            extra.put("hardware", Build.HARDWARE);
            extra.put("soc", Build.VERSION.SDK_INT >= 31 ? Build.SOC_MANUFACTURER + " " + Build.SOC_MODEL : Build.BOARD);
            r.put("extra", extra);
            save(ctx, r);
        } catch (Exception e) {
            Log.w(TAG, "cannot save user report", e);
        }
    }

    /** An error dialog of the engine (mkxp-z shows Ruby exceptions this way). */
    public static void saveEngineMessage(Context ctx, String gamePath, int flags, String title, String message) {
        try {
            JSONObject r = new JSONObject();
            // SDL_MESSAGEBOX_ERROR = 0x10; other dialogs come from the game's own print.
            r.put("kind", (flags & 0x10) != 0 ? "ruby" : "engine_message");
            r.put("message", (title != null && !title.isEmpty() ? title + "\n" : "") + message);
            r.put("game_path", gamePath);
            r.put("log_tail", logTail());
            save(ctx, r);
        } catch (Exception e) {
            Log.w(TAG, "cannot save engine message", e);
        }
    }

    /**
     * Turns abnormal exits of any Retrodex process (app or engine) since the
     * last call into reports. Android 11+ only.
     */
    public static void collectExits(Context ctx) {
        if (Build.VERSION.SDK_INT < 30)
            return;
        try {
            SharedPreferences prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
            long last = prefs.getLong(PREF_LAST_EXIT, -1);
            ActivityManager am = (ActivityManager) ctx.getSystemService(Context.ACTIVITY_SERVICE);
            List<ApplicationExitInfo> exits = am.getHistoricalProcessExitReasons(null, 0, 16);
            long newest = last;
            for (ApplicationExitInfo e : exits) {
                newest = Math.max(newest, e.getTimestamp());
                // First run: only remember where we are, report nothing old.
                if (last < 0 || e.getTimestamp() <= last)
                    continue;
                if (!isAbnormal(e))
                    continue;
                JSONObject r = new JSONObject();
                r.put("kind", "native");
                r.put("occurred_at", iso(e.getTimestamp()));
                r.put("message", reasonName(e.getReason()) + " in " + e.getProcessName()
                        + " (status " + e.getStatus() + ")"
                        + (e.getDescription() != null ? ": " + e.getDescription() : ""));
                if (e.getProcessName() != null && e.getProcessName().endsWith(":engine"))
                    r.put("game_path", lastGame(ctx));
                JSONObject extra = new JSONObject();
                extra.put("process", e.getProcessName());
                extra.put("reason", reasonName(e.getReason()));
                extra.put("status", e.getStatus());
                extra.put("pss_kb", e.getPss());
                extra.put("rss_kb", e.getRss());
                extra.put("importance", e.getImportance());
                r.put("extra", extra);
                if (e.getReason() == ApplicationExitInfo.REASON_ANR)
                    r.put("backtrace", readTrace(e));
                save(ctx, r);
            }
            prefs.edit().putLong(PREF_LAST_EXIT, Math.max(newest, 0)).apply();
        } catch (Exception e) {
            Log.w(TAG, "cannot read exit reasons", e);
        }
    }

    private static boolean isAbnormal(ApplicationExitInfo e) {
        switch (e.getReason()) {
            case ApplicationExitInfo.REASON_CRASH:
            case ApplicationExitInfo.REASON_CRASH_NATIVE:
            case ApplicationExitInfo.REASON_ANR:
            case ApplicationExitInfo.REASON_INITIALIZATION_FAILURE:
                return true;
            case ApplicationExitInfo.REASON_EXIT_SELF:
                // The engine closing itself with an error code (a normal
                // exit, e.g. back to the Library, is status 0).
                return e.getStatus() != 0 && e.getProcessName() != null
                        && e.getProcessName().endsWith(":engine");
            case ApplicationExitInfo.REASON_SIGNALED:
                // SIGKILL (9) is how Android ends processes it no longer needs.
                return e.getStatus() != 9;
            default:
                return false;
        }
    }

    private static String readTrace(ApplicationExitInfo e) {
        try (InputStream in = e.getTraceInputStream()) {
            if (in == null)
                return null;
            byte[] buf = new byte[20000];
            int n = 0, k;
            while (n < buf.length && (k = in.read(buf, n, buf.length - n)) > 0)
                n += k;
            return new String(buf, 0, n, StandardCharsets.UTF_8);
        } catch (Exception ex) {
            return null;
        }
    }

    private static String reasonName(int reason) {
        switch (reason) {
            case ApplicationExitInfo.REASON_CRASH: return "CRASH";
            case ApplicationExitInfo.REASON_CRASH_NATIVE: return "CRASH_NATIVE";
            case ApplicationExitInfo.REASON_ANR: return "ANR";
            case ApplicationExitInfo.REASON_SIGNALED: return "SIGNALED";
            case ApplicationExitInfo.REASON_INITIALIZATION_FAILURE: return "INITIALIZATION_FAILURE";
            case ApplicationExitInfo.REASON_EXIT_SELF: return "EXIT_SELF";
            default: return "REASON_" + reason;
        }
    }

    private static String iso(long ms) {
        java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSXXX", java.util.Locale.ROOT);
        return f.format(new java.util.Date(ms));
    }
}
