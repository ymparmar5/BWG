package com.example.focus.util;

import android.os.Handler;
import android.os.Looper;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Shared bounded daemon executors to avoid spawning and leaking
 * ad-hoc Executors.newSingleThreadExecutor() instances across Activities.
 */
public final class AppExecutors {

    private static final AtomicInteger THREAD_COUNTER = new AtomicInteger(1);

    private static final ExecutorService IO_EXECUTOR = Executors.newFixedThreadPool(
            2,
            new ThreadFactory() {
                @Override
                public Thread newThread(Runnable r) {
                    Thread t = new Thread(r, "focus-io-" + THREAD_COUNTER.getAndIncrement());
                    t.setDaemon(true);
                    t.setPriority(Thread.NORM_PRIORITY - 1);
                    return t;
                }
            }
    );

    private static final Handler MAIN_HANDLER = new Handler(Looper.getMainLooper());

    private AppExecutors() {}

    public static void io(Runnable task) {
        if (task != null) {
            IO_EXECUTOR.execute(task);
        }
    }

    public static void main(Runnable task) {
        if (task == null) return;
        if (Looper.myLooper() == Looper.getMainLooper()) {
            task.run();
        } else {
            MAIN_HANDLER.post(task);
        }
    }
}
