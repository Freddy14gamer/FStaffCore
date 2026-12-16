package com.freddyold.fstaffcore.storage;

import org.junit.Test;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Level;
import java.util.logging.Logger;

import static org.junit.Assert.*;

public class DatabaseWorkerQueueTest {
    @Test(timeout = 10000)
    public void countsOnlyWaitingOperationsAndDrainsAfterFailureAndShutdown() throws Exception {
        var logger = Logger.getAnonymousLogger();
        logger.setLevel(Level.OFF);
        var worker = new DatabaseWorker(logger);
        var running = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        var atLastOperation = new AtomicInteger(-1);
        var atClose = new AtomicInteger(-1);
        try {
            assertEquals(0, worker.queuedOperations());
            worker.execute(() -> {
                running.countDown();
                try {
                    release.await();
                } catch (InterruptedException error) {
                    Thread.currentThread().interrupt();
                }
            });
            assertTrue(running.await(1, TimeUnit.SECONDS));
            assertEquals(0, worker.queuedOperations());
            worker.execute(() -> { throw new IllegalStateException("test-only failure"); });
            worker.execute(() -> atLastOperation.set(worker.queuedOperations()));
            assertEquals(2, worker.queuedOperations());
        } finally {
            release.countDown();
            worker.close(() -> atClose.set(worker.queuedOperations()));
        }
        assertEquals(0, atLastOperation.get());
        assertEquals(0, atClose.get());
        worker.execute(() -> fail("The closed worker must not accept new work."));
        assertEquals(0, worker.queuedOperations());
    }
}
