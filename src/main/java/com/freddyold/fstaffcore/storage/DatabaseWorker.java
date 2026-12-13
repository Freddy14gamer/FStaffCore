package com.freddyold.fstaffcore.storage;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

/** Mantiene las operaciones de SQLite en orden y fuera del hilo del servidor. */
final class DatabaseWorker {

    private final Logger logger;
    private final ExecutorService executor;
    private boolean closing;

    DatabaseWorker(Logger logger) {
        this.logger = logger;
        executor = Executors.newSingleThreadExecutor(task -> {
            Thread thread = new Thread(task, "FStaffCore-storage");
            thread.setDaemon(true);
            return thread;
        });
    }

    synchronized void execute(Runnable operation) {
        if (closing) {
            return;
        }
        executor.execute(() -> {
            try {
                operation.run();
            } catch (RuntimeException error) {
                logger.log(Level.SEVERE, "Fallo en una tarea de almacenamiento.", error);
            }
        });
    }

    void close(Runnable closeConnection) {
        synchronized (this) {
            if (closing) {
                return;
            }
            closing = true;
            // El cierre va al final para que los registros pendientes se guarden primero.
            executor.execute(closeConnection);
            executor.shutdown();
        }
        try {
            if (!executor.awaitTermination(5, TimeUnit.SECONDS)) {
                logger.warning("El almacenamiento sigue terminando registros pendientes tras 5 segundos.");
            }
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            logger.warning("Se interrumpio la espera del cierre de almacenamiento.");
        }
    }
}
