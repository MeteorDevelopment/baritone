/*
 * This file is part of Baritone.
 *
 * Baritone is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Lesser General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package baritone;

import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;

/** Shared, bounded shutdown operations for Baritone's retained caches and worker pool. */
public final class ShutdownCoordinator {

    private ShutdownCoordinator() {}

    public static boolean shutdownAll(Iterable<? extends BooleanSupplier> shutdownOperations) {
        boolean complete = true;
        for (BooleanSupplier shutdown : shutdownOperations) {
            try {
                if (!shutdown.getAsBoolean()) {
                    complete = false;
                }
            } catch (Throwable throwable) {
                complete = false;
                throwable.printStackTrace();
            }
        }
        return complete;
    }

    public static boolean shutdownExecutor(ThreadPoolExecutor executor, long timeout, TimeUnit unit) {
        executor.shutdown();
        try {
            if (executor.awaitTermination(timeout, unit)) {
                return true;
            }
            executor.shutdownNow();
            return executor.awaitTermination(timeout, unit);
        } catch (InterruptedException e) {
            executor.shutdownNow();
            Thread.currentThread().interrupt();
            return false;
        }
    }
}
