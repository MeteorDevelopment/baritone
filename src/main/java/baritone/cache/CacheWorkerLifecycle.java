/*
 * This file is part of Baritone.
 *
 * Baritone is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Lesser General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package baritone.cache;

import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

/** Coordinates the packer and autosave workers owned by one cached world. */
final class CacheWorkerLifecycle<T> {

    private static final long AUTOSAVE_INITIAL_DELAY_MILLIS = 30_000L;
    private static final long AUTOSAVE_INTERVAL_MILLIS = 600_000L;
    private static final long PACKER_POLL_MILLIS = 100L;

    private final BlockingQueue<T> queue;
    private final Consumer<T> pack;
    private final Runnable save;
    private final CountDownLatch packerDone = new CountDownLatch(1);
    private final CountDownLatch autosaveDone = new CountDownLatch(1);
    private final AtomicBoolean closing = new AtomicBoolean();
    private final Object saveLock = new Object();
    private volatile Thread autosaveThread;
    private boolean finalSaveComplete;

    CacheWorkerLifecycle(BlockingQueue<T> queue, Consumer<T> pack, Runnable save, Executor executor) {
        this.queue = queue;
        this.pack = pack;
        this.save = save;
        executor.execute(this::runPacker);
        executor.execute(this::runAutosave);
    }

    synchronized boolean offer(T item) {
        if (closing.get()) {
            return false;
        }
        return queue.offer(item);
    }

    boolean isClosing() {
        return closing.get();
    }

    synchronized boolean shutdown(long timeout, TimeUnit unit) {
        closing.set(true);
        Thread autosave = autosaveThread;
        if (autosave != null) {
            autosave.interrupt();
        }

        long deadline = System.nanoTime() + unit.toNanos(timeout);
        if (!await(packerDone, deadline) || !await(autosaveDone, deadline)) {
            return false;
        }

        if (!finalSaveComplete) {
            synchronized (saveLock) {
                save.run();
            }
            finalSaveComplete = true;
        }
        return true;
    }

    private boolean await(CountDownLatch latch, long deadline) {
        long remaining = deadline - System.nanoTime();
        if (remaining <= 0) {
            return latch.getCount() == 0;
        }
        try {
            return latch.await(remaining, TimeUnit.NANOSECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    private void runPacker() {
        try {
            while (!closing.get() || !queue.isEmpty()) {
                T item;
                try {
                    item = queue.poll(PACKER_POLL_MILLIS, TimeUnit.MILLISECONDS);
                } catch (InterruptedException e) {
                    if (closing.get()) {
                        continue;
                    }
                    Thread.currentThread().interrupt();
                    break;
                }
                if (item != null) {
                    try {
                        pack.accept(item);
                    } catch (Throwable throwable) {
                        throwable.printStackTrace();
                    }
                }
            }
        } finally {
            packerDone.countDown();
        }
    }

    private void runAutosave() {
        autosaveThread = Thread.currentThread();
        try {
            if (closing.get()) {
                return;
            }
            Thread.sleep(AUTOSAVE_INITIAL_DELAY_MILLIS);
            while (!closing.get()) {
                synchronized (saveLock) {
                    if (!closing.get()) {
                        save.run();
                    }
                }
                Thread.sleep(AUTOSAVE_INTERVAL_MILLIS);
            }
        } catch (InterruptedException ignored) {
            // Shutdown interrupts the delay so the worker can finish promptly.
        } finally {
            autosaveDone.countDown();
        }
    }
}
