/*
 * This file is part of Baritone.
 *
 * Baritone is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Lesser General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package baritone.cache;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class CachedWorldShutdownTest {

    @Test
    public void shutdownDrainsQueuedChunksBeforeFinalSave() {
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            LinkedBlockingQueue<Integer> queue = new LinkedBlockingQueue<>();
            queue.add(10);
            queue.add(20);
            queue.add(30);
            List<Integer> packed = new ArrayList<>();
            AtomicInteger finalSaves = new AtomicInteger();
            CacheWorkerLifecycle<Integer> lifecycle = new CacheWorkerLifecycle<>(queue, packed::add, () -> {
                assertEquals(List.of(10, 20, 30), packed);
                finalSaves.incrementAndGet();
            }, executor);

            assertTrue(lifecycle.shutdown(5, TimeUnit.SECONDS));
            assertEquals(List.of(10, 20, 30), packed);
            assertEquals(1, finalSaves.get());
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    public void shutdownWakesPackerWaitingOnEmptyQueue() {
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            CacheWorkerLifecycle<Integer> lifecycle = new CacheWorkerLifecycle<>(
                    new LinkedBlockingQueue<>(), ignored -> {}, () -> {}, executor);

            assertTrue(lifecycle.shutdown(5, TimeUnit.SECONDS));
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    public void shutdownRejectsNewChunksAndRunsFinalSaveOnlyOnce() {
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            AtomicInteger finalSaves = new AtomicInteger();
            CacheWorkerLifecycle<Integer> lifecycle = new CacheWorkerLifecycle<>(
                    new LinkedBlockingQueue<>(), ignored -> {}, finalSaves::incrementAndGet, executor);

            assertTrue(lifecycle.shutdown(5, TimeUnit.SECONDS));
            assertFalse(lifecycle.offer(42));
            assertTrue(lifecycle.shutdown(5, TimeUnit.SECONDS));
            assertEquals(1, finalSaves.get());
        } finally {
            executor.shutdownNow();
        }
    }
    @Test
    public void shutdownWaitsForAnOfferAlreadyInProgress() throws InterruptedException {
        CountDownLatch offerEntered = new CountDownLatch(1);
        CountDownLatch releaseOffer = new CountDownLatch(1);
        LinkedBlockingQueue<Integer> queue = new LinkedBlockingQueue<>() {
            @Override
            public boolean offer(Integer item) {
                offerEntered.countDown();
                try {
                    releaseOffer.await();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return false;
                }
                return super.offer(item);
            }
        };
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            List<Integer> packed = new ArrayList<>();
            CacheWorkerLifecycle<Integer> lifecycle = new CacheWorkerLifecycle<>(queue, packed::add, () -> {}, executor);
            AtomicBoolean accepted = new AtomicBoolean();
            Thread offerer = new Thread(() -> accepted.set(lifecycle.offer(99)));
            offerer.start();
            assertTrue(offerEntered.await(5, TimeUnit.SECONDS));

            AtomicBoolean shutdownComplete = new AtomicBoolean();
            Thread shutdown = new Thread(() -> shutdownComplete.set(lifecycle.shutdown(5, TimeUnit.SECONDS)));
            shutdown.start();
            Thread.sleep(100);
            assertFalse(lifecycle.isClosing());
            releaseOffer.countDown();
            offerer.join();
            shutdown.join();

            assertTrue(accepted.get());
            assertTrue(shutdownComplete.get());
            assertTrue(queue.isEmpty());
            assertEquals(List.of(99), packed);
        } finally {
            releaseOffer.countDown();
            executor.shutdownNow();
        }
    }

    @Test
    public void shutdownBeforeWorkersStartStillStopsBothWorkers() throws InterruptedException {
        ExecutorService executor = Executors.newSingleThreadExecutor();
        CountDownLatch blockerStarted = new CountDownLatch(1);
        CountDownLatch releaseBlocker = new CountDownLatch(1);
        AtomicInteger finalSaves = new AtomicInteger();
        Thread shutdown = null;
        try {
            executor.execute(() -> {
                blockerStarted.countDown();
                try {
                    releaseBlocker.await();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            });
            assertTrue(blockerStarted.await(5, TimeUnit.SECONDS));

            CacheWorkerLifecycle<Integer> lifecycle = new CacheWorkerLifecycle<>(
                    new LinkedBlockingQueue<>(), ignored -> {}, finalSaves::incrementAndGet, executor);
            AtomicBoolean shutdownComplete = new AtomicBoolean();
            shutdown = new Thread(() -> shutdownComplete.set(lifecycle.shutdown(5, TimeUnit.SECONDS)));
            shutdown.start();

            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
            while (!lifecycle.isClosing() && System.nanoTime() < deadline) {
                Thread.yield();
            }
            assertTrue(lifecycle.isClosing());
            releaseBlocker.countDown();
            shutdown.join(5_000);

            assertFalse(shutdown.isAlive());
            assertTrue(shutdownComplete.get());
            assertEquals(1, finalSaves.get());
        } finally {
            releaseBlocker.countDown();
            executor.shutdownNow();
            if (shutdown != null) {
                shutdown.join(5_000);
            }
        }
    }

}
