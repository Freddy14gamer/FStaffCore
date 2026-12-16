package com.freddyold.fstaffcore.staff;

import org.bukkit.GameMode;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;
import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.UUID;

/** Recovery data is recorded before any in-game inventory changes. */
final class StaffSessionStore {
    private final Path dir;
    StaffSessionStore(Path dir) { this.dir = dir; }
    Path file(UUID id) { return dir.resolve(id + ".yml"); }
    boolean exists(UUID id) { return Files.exists(file(id)); }

    void save(StaffSession session) throws IOException {
        Files.createDirectories(dir);
        var yaml = new YamlConfiguration();
        yaml.set("format", 1);
        writeItems(yaml, "inventory", session.savedInventory());
        writeItems(yaml, "armor", session.savedArmor());
        yaml.set("gamemode", session.savedGameMode().name());
        yaml.set("entered-at", session.enteredAtMillis());
        Path tmp = Files.createTempFile(dir, "staff-session-", ".tmp");
        try {
            Files.writeString(tmp, yaml.saveToString(), StandardCharsets.UTF_8);
            try (var file = FileChannel.open(tmp, StandardOpenOption.WRITE)) { file.force(true); }
            Files.move(tmp, file(session.playerId()), StandardCopyOption.ATOMIC_MOVE);
        } finally {
            Files.deleteIfExists(tmp);
        }
    }

    StaffSession read(UUID player) throws IOException {
        var yaml = new YamlConfiguration();
        try {
            yaml.load(file(player).toFile());
            if (yaml.getInt("format") != 1) throw new IOException("Unsupported staff inventory format");
            ItemStack[] inventory = items(yaml, "inventory", 9, 64);
            ItemStack[] armor = items(yaml, "armor", 4, 4);
            return new StaffSession(player, inventory, armor, GameMode.valueOf(yaml.getString("gamemode", "")),
                    null, yaml.getLong("entered-at"));
        } catch (InvalidConfigurationException | IllegalArgumentException ex) {
            throw new IOException("Invalid saved staff inventory", ex);
        }
    }

    void remove(UUID player) throws IOException { Files.deleteIfExists(file(player)); }

    private static void writeItems(YamlConfiguration yaml, String path, ItemStack[] items) throws IOException {
        yaml.set(path + ".size", items.length);
        int count = 0;
        for (int i = 0; i < items.length; i++) {
            if (items[i] != null && !items[i].getType().isAir()) {
                try {
                    yaml.set(path + ".slots." + i, java.util.Base64.getEncoder().encodeToString(items[i].serializeAsBytes()));
                } catch (RuntimeException ex) {
                    throw new IOException("Could not encode a saved item", ex);
                }
                count++;
            }
        }
        yaml.set(path + ".count", count);
    }

    private static ItemStack[] items(YamlConfiguration yaml, String path, int min, int max) throws IOException {
        int size = yaml.getInt(path + ".size", -1);
        if (size < min || size > max) throw new IOException("Invalid saved inventory size");
        var result = new ItemStack[size];
        var slots = yaml.getConfigurationSection(path + ".slots");
        int expectedCount = yaml.getInt(path + ".count", -1);
        if (expectedCount < 0 || expectedCount != (slots == null ? 0 : slots.getKeys(false).size()))
            throw new IOException("Saved item data is incomplete");
        if (slots == null) return result;
        for (String key : slots.getKeys(false)) {
            int index = Integer.parseInt(key);
            Object item = slots.get(key);
            if (index < 0 || index >= size || !(item instanceof String encoded) || encoded.isBlank())
                throw new IOException("Invalid saved item");
            try {
                result[index] = ItemStack.deserializeBytes(java.util.Base64.getDecoder().decode(encoded));
            } catch (RuntimeException ex) {
                throw new IOException("Could not decode a saved item", ex);
            }
            if (result[index] == null || result[index].getType().isAir()) throw new IOException("Saved item is missing");
        }
        return result;
    }
}
