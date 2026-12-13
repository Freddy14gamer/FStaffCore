package com.freddyold.fstaffcore.storage;

import org.junit.Assume;
import org.junit.Test;

import java.net.URLClassLoader;
import java.nio.file.Path;
import java.sql.Driver;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Supplier;

import static org.junit.Assert.*;

/** Comprueba las librerias del JAR final sin usar las copias del entorno de compilacion. */
public class PackagedJarTest {

    private URLClassLoader artifactLoader() throws Exception {
        String artifact = System.getProperty("fstaffcore.artifact");
        Assume.assumeTrue(artifact != null);
        return new URLClassLoader(new java.net.URL[]{
                Path.of(artifact).toUri().toURL(),
                org.slf4j.Logger.class.getProtectionDomain().getCodeSource().getLocation()
        }, ClassLoader.getPlatformClassLoader());
    }

    @Test
    public void bundledSqliteCanOpenAndQueryDatabase() throws Exception {
        try (URLClassLoader loader = artifactLoader()) {
            Driver driver = (Driver) loader.loadClass("org.sqlite.JDBC").getConstructor().newInstance();
            try (var connection = driver.connect("jdbc:sqlite::memory:", new java.util.Properties());
                 var statement = connection.createStatement()) {
                statement.execute("CREATE TABLE verification (value INTEGER)");
                statement.execute("INSERT INTO verification VALUES (42)");
                try (var results = statement.executeQuery("SELECT value FROM verification")) {
                    assertTrue(results.next());
                    assertEquals(42, results.getInt(1));
                }
            }
        }
    }

    @Test
    public void bundledMetricsIsCompleteAndRelocated() throws Exception {
        try (URLClassLoader loader = artifactLoader()) {
            String prefix = "com.freddyold.fstaffcore.libs.bstats.";
            Class<?> metricsClass = loader.loadClass(prefix + "MetricsBase");
            assertNotNull(loader.getResource(prefix.replace('.', '/') + "bukkit/Metrics.class"));
            assertNotNull(loader.getResource(prefix.replace('.', '/') + "charts/SimplePie.class"));
            Object metrics = metricsClass.getConstructor(String.class, String.class, int.class, boolean.class,
                    Consumer.class, Consumer.class, Consumer.class, Supplier.class, BiConsumer.class,
                    Consumer.class, boolean.class, boolean.class, boolean.class, boolean.class)
                    .newInstance("bukkit", "test", 0, false, null, null, null,
                            (Supplier<Boolean>) () -> false, null, null, false, false, false, false);
            metricsClass.getMethod("shutdown").invoke(metrics);
        }
    }
}
