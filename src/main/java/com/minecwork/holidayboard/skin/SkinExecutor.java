package com.minecwork.holidayboard.skin;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;

/**
 * The thread pool every skin lookup runs on.
 *
 * <p>Two threads is enough for a join storm and keeps a slow HTTP call from queueing behind a
 * second one. Threads are daemons so a stuck lookup can never keep the server process alive.
 */
public final class SkinExecutor {

    private static final ExecutorService POOL = Executors.newFixedThreadPool(2, new ThreadFactory() {
        private int counter;

        @Override
        public Thread newThread(Runnable task) {
            Thread thread = new Thread(task, "HolidayBoard-Skin-" + ++counter);
            thread.setDaemon(true);
            thread.setPriority(Thread.MIN_PRIORITY);
            return thread;
        }
    });

    private SkinExecutor() {
    }

    public static ExecutorService executor() {
        return POOL;
    }

    /** Stops accepting work; called on disable. */
    public static void shutdown() {
        POOL.shutdownNow();
    }
}
