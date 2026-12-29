package baritone;

import org.junit.Test;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class ShutdownCoordinatorTest {

    @Test
    public void shutdownAllVisitsEveryRetainedWorldEvenWhenOneFails() {
        AtomicInteger visited = new AtomicInteger();
        List<BooleanSupplier> worlds = List.of(
                () -> { visited.incrementAndGet(); return true; },
                () -> { visited.incrementAndGet(); return false; },
                () -> { visited.incrementAndGet(); return true; }
        );

        assertFalse(ShutdownCoordinator.shutdownAll(worlds));
        assertEquals(3, visited.get());
    }

    @Test
    public void shutdownExecutorUsesBoundedInterruptFallback() throws InterruptedException {
        ThreadPoolExecutor executor = (ThreadPoolExecutor) java.util.concurrent.Executors.newFixedThreadPool(1);
        CountDownLatch taskStarted = new CountDownLatch(1);
        executor.execute(() -> {
            taskStarted.countDown();
            try {
                new CountDownLatch(1).await();
            } catch (InterruptedException ignored) {
                // The fallback interruption releases this worker.
            }
        });

        try {
            assertTrue(taskStarted.await(5, TimeUnit.SECONDS));
            assertTrue(ShutdownCoordinator.shutdownExecutor(executor, 10, TimeUnit.MILLISECONDS));
            assertTrue(executor.isTerminated());
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    public void shutdownExecutorAllowsTasksToFinishGracefully() throws InterruptedException {
        ThreadPoolExecutor executor = (ThreadPoolExecutor) java.util.concurrent.Executors.newFixedThreadPool(1);
        CountDownLatch taskStarted = new CountDownLatch(1);
        CountDownLatch releaseTask = new CountDownLatch(1);
        AtomicBoolean interrupted = new AtomicBoolean();
        executor.execute(() -> {
            taskStarted.countDown();
            try {
                releaseTask.await();
            } catch (InterruptedException e) {
                interrupted.set(true);
            }
        });
        Thread releaser = new Thread(() -> {
            try {
                Thread.sleep(50);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            releaseTask.countDown();
        });
        releaser.start();
        try {
            assertTrue(taskStarted.await(5, TimeUnit.SECONDS));
            assertTrue(ShutdownCoordinator.shutdownExecutor(executor, 5, TimeUnit.SECONDS));
            releaser.join();
            assertFalse(interrupted.get());
            assertTrue(executor.isTerminated());
        } finally {
            releaseTask.countDown();
            executor.shutdownNow();
        }
    }
}
