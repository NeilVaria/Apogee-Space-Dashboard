package com.apogee.dashboard.core.platform;

import android.os.Handler;
import android.os.Looper;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;

/**
 * Single bounded background worker + main-thread Handler for off-UI work and UI dispatch.
 */
public final class AppExecutors {
    private final ExecutorService ioExecutor;
    private final Handler mainHandler;

    public AppExecutors() {
        this.ioExecutor = Executors.newSingleThreadExecutor(new ThreadFactory() {
            @Override
            public Thread newThread(Runnable runnable) {
                Thread thread = new Thread(runnable, "apogee-io");
                thread.setPriority(Thread.NORM_PRIORITY - 1);
                return thread;
            }
        });
        this.mainHandler = new Handler(Looper.getMainLooper());
    }

    public void runOnIo(Runnable task) {
        ioExecutor.execute(task);
    }

    public void runOnMain(Runnable task) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            task.run();
        } else {
            mainHandler.post(task);
        }
    }

    public void postMainDelayed(Runnable task, long delayMillis) {
        mainHandler.postDelayed(task, delayMillis);
    }

    public void removeMainCallbacks(Runnable task) {
        mainHandler.removeCallbacks(task);
    }
}
