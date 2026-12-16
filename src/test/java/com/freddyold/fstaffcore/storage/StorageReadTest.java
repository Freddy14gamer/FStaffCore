package com.freddyold.fstaffcore.storage;

import org.junit.Test;

import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

import static org.junit.Assert.*;

public class StorageReadTest {
    @Test public void repositoryFailuresReturnFallbackAndKeepTheDiagnostic() throws Exception {
        var logger = Logger.getAnonymousLogger();
        logger.setUseParentHandlers(false);
        var errors = new ArrayList<Throwable>();
        logger.addHandler(new Handler() {
            @Override public void publish(LogRecord record) { errors.add(record.getThrown()); }
            @Override public void flush() { }
            @Override public void close() { }
        });

        var invalid = new IllegalArgumentException("invalid row");
        var sql = new SQLException("unable to read");
        try (var db = DriverManager.getConnection("jdbc:sqlite::memory:")) {
            assertEquals("loaded", StorageManager.runOrFallback(db, ignored -> "loaded", "fallback", logger, "test"));
            assertEquals("fallback", StorageManager.runOrFallback(db, ignored -> { throw invalid; },
                    "fallback", logger, "test"));
            assertNull(StorageManager.runOrFallback(db, ignored -> { throw sql; }, null, logger, "test"));
        }
        assertEquals(2, errors.size());
        assertSame(invalid, errors.get(0));
        assertSame(sql, errors.get(1));
    }

    @Test public void unavailableConnectionDoesNotInvokeTheRepository() {
        assertEquals("offline", StorageManager.runOrFallback(null, ignored -> {
            fail("No se debe consultar una conexion ausente.");
            return "loaded";
        }, "offline", Logger.getAnonymousLogger(), "test"));
    }
}
