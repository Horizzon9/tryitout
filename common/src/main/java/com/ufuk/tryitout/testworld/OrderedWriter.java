package com.ufuk.tryitout.testworld;

import java.io.IOException;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * One background thread for file work, done in the order it was handed in: the server thread does not stand still
 * for the disk, and a read ({@link #call}) always sees every write before it. Pure Java; unit tested.
 */
final class OrderedWriter {
    private final ExecutorService thread;

    OrderedWriter(String name) {
        this.thread = Executors.newSingleThreadExecutor(runnable -> {
            Thread worker = new Thread(runnable, name);
            worker.setDaemon(true);
            return worker;
        });
    }

    /** Later, without waiting; {@code work} handles its own errors. */
    void later(Runnable work) {
        thread.execute(work);
    }

    /** After everything handed in before; returns when done. */
    <T> T call(Callable<T> work) throws IOException {
        try {
            return thread.submit(work).get();
        } catch (ExecutionException e) {
            throw e.getCause() instanceof IOException io ? io : new IOException(e.getCause());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException(e);
        }
    }

    /** Waits until everything handed in so far is done (server stop). */
    void drain() {
        try {
            call(() -> null);
        } catch (IOException e) {
            // interrupted: the thread goes on with its work
        }
    }
}
