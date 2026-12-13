package com.freddyold.fstaffcore.storage;

import org.junit.Test;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.logging.Level;
import java.util.logging.Logger;

import static org.junit.Assert.*;

public class DatabaseWorkerTest {

    private Logger quietLogger() {
        Logger logger = Logger.getAnonymousLogger();
        logger.setLevel(Level.OFF);
        return logger;
    }

    @Test(timeout = 10000)
    public void concurrentWritesAreFlushedBeforeClosing() throws Exception {
        Connection connection = DriverManager.getConnection("jdbc:sqlite::memory:");
        try (var statement = connection.createStatement()) {
            statement.execute("CREATE TABLE actions (id INTEGER PRIMARY KEY, detail TEXT)");
        }
        DatabaseWorker worker = new DatabaseWorker(quietLogger());
        AtomicReference<Throwable> failure = new AtomicReference<>();
        AtomicInteger concurrent = new AtomicInteger();
        AtomicInteger maxConcurrent = new AtomicInteger();
        CountDownLatch start = new CountDownLatch(1);
        Thread[] producers = new Thread[4];
        for (int threadIndex = 0; threadIndex < producers.length; threadIndex++) {
            final int producerId = threadIndex;
            producers[threadIndex] = new Thread(() -> {
                try {
                    start.await();
                    for (int index = 0; index < 100; index++) {
                        int id = producerId * 100 + index;
                        worker.execute(() -> {
                            maxConcurrent.accumulateAndGet(concurrent.incrementAndGet(), Math::max);
                            try (var insert = connection.prepareStatement("INSERT INTO actions VALUES (?, ?)")) {
                                insert.setInt(1, id);
                                insert.setString(2, "accion-" + id);
                                insert.executeUpdate();
                            } catch (SQLException error) {
                                failure.compareAndSet(null, error);
                            } finally {
                                concurrent.decrementAndGet();
                            }
                        });
                    }
                } catch (InterruptedException error) {
                    Thread.currentThread().interrupt();
                    failure.compareAndSet(null, error);
                }
            });
            producers[threadIndex].start();
        }
        start.countDown();
        for (Thread producer : producers) producer.join();
        AtomicInteger savedRows = new AtomicInteger();
        worker.close(() -> {
            try (connection; var statement = connection.createStatement();
                 var rows = statement.executeQuery("SELECT COUNT(*) FROM actions")) {
                if (rows.next()) savedRows.set(rows.getInt(1));
            } catch (SQLException error) {
                failure.compareAndSet(null, error);
            }
        });
        assertNull(failure.get());
        assertEquals(1, maxConcurrent.get());
        assertEquals(400, savedRows.get());
        assertTrue(connection.isClosed());
    }

    @Test(timeout = 10000)
    public void banThenRevokeKeepsOrderAndSurvivesFailedTask() throws Exception {
        Connection connection = DriverManager.getConnection("jdbc:sqlite::memory:");
        try (var statement = connection.createStatement()) {
            statement.execute("CREATE TABLE bans (active INTEGER)");
        }
        DatabaseWorker worker = new DatabaseWorker(quietLogger());
        worker.execute(() -> executeSql(connection, "INSERT INTO bans VALUES (1)"));
        worker.execute(() -> { throw new IllegalStateException("Fallo simulado"); });
        worker.execute(() -> executeSql(connection, "UPDATE bans SET active = 0"));
        AtomicInteger active = new AtomicInteger(-1);
        worker.close(() -> {
            try (connection; var statement = connection.createStatement();
                 var rows = statement.executeQuery("SELECT active FROM bans")) {
                if (rows.next()) active.set(rows.getInt(1));
            } catch (SQLException error) {
                throw new IllegalStateException(error);
            }
        });
        assertEquals(0, active.get());
        AtomicInteger afterClose = new AtomicInteger();
        worker.execute(afterClose::incrementAndGet);
        worker.close(afterClose::incrementAndGet);
        assertEquals(0, afterClose.get());
    }

    private void executeSql(Connection connection, String sql) {
        try (var statement = connection.createStatement()) {
            statement.execute(sql);
        } catch (SQLException error) {
            throw new IllegalStateException(error);
        }
    }
}
