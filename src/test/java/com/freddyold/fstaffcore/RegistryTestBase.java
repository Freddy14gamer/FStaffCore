package com.freddyold.fstaffcore;

import be.seeseemelk.mockbukkit.MockBukkit;
import org.junit.BeforeClass;
import org.junit.AfterClass;

/** Paper consulta los registros al inicializar tipos devueltos por los proxies de Server. */
public abstract class RegistryTestBase {
    @BeforeClass public static void startServer() { MockBukkit.mock(); }
    @AfterClass public static void stopServer() { MockBukkit.unmock(); }
}
