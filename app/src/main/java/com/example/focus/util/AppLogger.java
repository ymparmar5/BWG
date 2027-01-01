package com.example.focus.util;

import android.util.Log;

/**
 * Centralized lightweight logger with a pluggable ErrorReporter hook
 * so Crashlytics / Sentry can be attached in one line without rewriting call sites.
 */
public final class AppLogger {

    public interface ErrorReporter {
        void record(String tag, String message, Throwable error);
    }

    private static volatile ErrorReporter reporter;

    private AppLogger() {}

    public static void setErrorReporter(ErrorReporter errorReporter) {
        reporter = errorReporter;
    }

    public static void warn(String tag, String message, Throwable error) {
        try {
            if (error != null) {
                Log.w(tag, message, error);
            } else {
                Log.w(tag, message);
            }
        } catch (Throwable ignored) {
            // Safe when invoked from plain JVM unit tests
        }
        ErrorReporter r = reporter;
        if (r != null && error != null) {
            try {
                r.record(tag, message, error);
            } catch (Throwable ignored) {}
        }
    }

    public static void error(String tag, String message, Throwable error) {
        try {
            if (error != null) {
                Log.e(tag, message, error);
            } else {
                Log.e(tag, message);
            }
        } catch (Throwable ignored) {}
        ErrorReporter r = reporter;
        if (r != null && error != null) {
            try {
                r.record(tag, message, error);
            } catch (Throwable ignored) {}
        }
    }
}
