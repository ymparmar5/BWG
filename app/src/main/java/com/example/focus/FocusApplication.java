package com.example.focus;

import android.app.Application;
import android.content.Context;

import com.example.focus.util.AppLogger;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Application entry point that records the most recent uncaught crash stack trace locally
 * (never swallowing crashes) so exact root causes can be inspected in Settings -> Advanced.
 */
public class FocusApplication extends Application {

    private static final String CRASH_FILE = "last_crash.txt";

    @Override
    public void onCreate() {
        super.onCreate();
        final Thread.UncaughtExceptionHandler previous = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((thread, throwable) -> {
            recordCrash(this, thread, throwable);
            if (previous != null) {
                previous.uncaughtException(thread, throwable);
            }
        });
    }

    private static void recordCrash(Context context, Thread thread, Throwable throwable) {
        try {
            StringWriter sw = new StringWriter();
            PrintWriter pw = new PrintWriter(sw);
            String ts = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date());
            pw.println("Time: " + ts);
            pw.println("Thread: " + (thread != null ? thread.getName() : "unknown"));
            if (throwable != null) {
                throwable.printStackTrace(pw);
            }
            pw.flush();
            String trace = sw.toString();
            if (trace.length() > 8192) {
                trace = trace.substring(0, 8192);
            }
            File out = new File(context.getFilesDir(), CRASH_FILE);
            try (FileOutputStream fos = new FileOutputStream(out)) {
                fos.write(trace.getBytes(StandardCharsets.UTF_8));
                fos.flush();
            }
            AppLogger.warn("FocusCrash", "Recorded uncaught exception", throwable);
        } catch (Throwable ignored) {
        }
    }

    public static String readLastCrash(Context context) {
        if (context == null) return "";
        File file = new File(context.getFilesDir(), CRASH_FILE);
        if (!file.exists() || file.length() == 0) return "";
        StringBuilder sb = new StringBuilder();
        try (BufferedReader br = new BufferedReader(
                new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8))) {
            String line;
            while ((line = br.readLine()) != null) {
                sb.append(line).append('\n');
            }
        } catch (Exception ignored) {
            return "";
        }
        return sb.toString().trim();
    }

    public static void clearLastCrash(Context context) {
        if (context == null) return;
        File file = new File(context.getFilesDir(), CRASH_FILE);
        if (file.exists()) {
            //noinspection ResultOfMethodCallIgnored
            file.delete();
        }
    }
}
