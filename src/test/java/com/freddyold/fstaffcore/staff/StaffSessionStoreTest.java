package com.freddyold.fstaffcore.staff;

import java.io.IOException;
import java.nio.file.Files;
import java.util.UUID;
import org.bukkit.GameMode;
import org.bukkit.inventory.ItemStack;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import static org.junit.Assert.*;

public class StaffSessionStoreTest {
    @Rule public TemporaryFolder temp = new TemporaryFolder();

    @Test public void inventoryRecoverySurvivesASecondManagerAndUsesExactPlayer() throws Exception {
        var dir = temp.newFolder().toPath();
        UUID id = UUID.randomUUID();
        var saved = new StaffSession(id, new ItemStack[41], new ItemStack[4], GameMode.ADVENTURE, null, 1234L);
        new StaffSessionStore(dir).save(saved);
        var afterRestart = new StaffSessionStore(dir);
        assertFalse(afterRestart.exists(UUID.randomUUID()));
        var restored = afterRestart.read(id);
        assertEquals(id, restored.playerId());
        assertEquals(GameMode.ADVENTURE, restored.savedGameMode());
        assertEquals(1234, restored.enteredAtMillis());
        assertEquals(41, restored.savedInventory().length);
        assertEquals(4, restored.savedArmor().length);
        afterRestart.remove(id);
        assertFalse(afterRestart.exists(id));
    }

    @Test public void ordinaryItemsKeepAmountsAndTheirOriginalSlots() throws Exception {
        be.seeseemelk.mockbukkit.MockBukkit.mock(new be.seeseemelk.mockbukkit.ServerMock() {
            private final be.seeseemelk.mockbukkit.MockUnsafeValues unsafe =
                    new be.seeseemelk.mockbukkit.MockUnsafeValues() {
                        @Override public byte[] serializeItem(ItemStack item) {
                            return (item.getType().name() + ":" + item.getAmount()).getBytes(java.nio.charset.StandardCharsets.UTF_8);
                        }
                        @Override public ItemStack deserializeItem(byte[] bytes) {
                            var parts = new String(bytes, java.nio.charset.StandardCharsets.UTF_8).split(":");
                            return new ItemStack(org.bukkit.Material.valueOf(parts[0]), Integer.parseInt(parts[1]));
                        }
                    };
            @Override public be.seeseemelk.mockbukkit.MockUnsafeValues getUnsafe() { return unsafe; }
        });
        try {
            var inventory = new ItemStack[41];
            inventory[2] = new ItemStack(org.bukkit.Material.STONE, 7);
            inventory[40] = new ItemStack(org.bukkit.Material.TORCH, 2);
            var armor = new ItemStack[4];
            armor[3] = new ItemStack(org.bukkit.Material.IRON_HELMET);
            UUID id = UUID.randomUUID();
            var depot = new StaffSessionStore(temp.newFolder().toPath());
            depot.save(new StaffSession(id, inventory, armor, GameMode.SURVIVAL, null, 5));
            var restored = depot.read(id);
            assertArrayEquals(inventory, restored.savedInventory());
            assertArrayEquals(armor, restored.savedArmor());
        } finally {
            be.seeseemelk.mockbukkit.MockBukkit.unmock();
        }
    }

    @Test public void invalidSnapshotIsNeverDeletedByReadingIt() throws Exception {
        var store = new StaffSessionStore(temp.newFolder().toPath());
        UUID id = UUID.randomUUID();
        Files.writeString(store.file(id), "format: 1\ninventory: []\n");
        try {
            store.read(id);
            fail("accepted invalid snapshot");
        } catch (IOException expected) {
            assertTrue(store.exists(id));
        }
    }

    @Test public void failedWriteDoesNotLookLikeSuccessfulSnapshot() throws Exception {
        var unavailable = temp.newFile().toPath();
        var store = new StaffSessionStore(unavailable);
        UUID id = UUID.randomUUID();
        try {
            store.save(new StaffSession(id, new ItemStack[41], new ItemStack[4], GameMode.SURVIVAL, null, 1));
            fail("save succeeded with no directory");
        } catch (IOException expected) {
            assertFalse(store.exists(id));
        }
    }
}
