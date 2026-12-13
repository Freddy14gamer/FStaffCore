package com.freddyold.fstaffcore.config;

import org.bukkit.configuration.file.YamlConfiguration;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** Guarda primero la copia anterior; un fallo nunca deja medio archivo escrito. */
public final class ConfigurationFiles {
    private ConfigurationFiles() { }

    public static YamlConfiguration read(Path path) throws IOException, org.bukkit.configuration.InvalidConfigurationException {
        if (Files.size(path) > 1_048_576) throw new IOException("Config.yml supera 1 MB.");
        var config = new YamlConfiguration();
        config.loadFromString(Files.readString(path, StandardCharsets.UTF_8));
        return config;
    }

    public static boolean mergeMissing(YamlConfiguration config, YamlConfiguration defaults) {
        for (String key : defaults.getKeys(true)) {
            if (defaults.isConfigurationSection(key) && config.contains(key, true) && !config.isConfigurationSection(key))
                throw new IllegalArgumentException("La seccion " + key + " debe ser un mapa YAML.");
        }
        boolean changed = false;
        for (String key : defaults.getKeys(true)) {
            if (defaults.isConfigurationSection(key)) continue;
            if (!config.contains(key, true)) {
                config.set(key, defaults.get(key));
                config.setComments(key, defaults.getComments(key));
                changed = true;
            }
        }
        return changed;
    }

    /** Solo corrige el nombre antiguo que nunca fue un sonido valido. */
    public static boolean migrateLegacy(YamlConfiguration config) {
        if (!"UI_TOTEM_USE".equals(config.getString("easter-egg.freddyold-sound"))) return false;
        config.set("easter-egg.freddyold-sound", "ITEM_TOTEM_USE");
        return true;
    }

    public static void save(Path path, YamlConfiguration config) throws IOException {
        String serialized = config.saveToString();
        if (serialized.getBytes(StandardCharsets.UTF_8).length > 1_048_576) throw new IOException("Config.yml supera 1 MB.");
        Files.createDirectories(path.getParent());
        Path temp = Files.createTempFile(path.getParent(), "config-", ".tmp");
        try {
            Files.writeString(temp, serialized, StandardCharsets.UTF_8);
            if (Files.exists(path)) {
                Path backupFolder = path.getParent().resolve("config-backups");
                Files.createDirectories(backupFolder);
                Path backup = Files.createTempFile(backupFolder, "config-", ".yml");
                Files.copy(path, backup, StandardCopyOption.REPLACE_EXISTING);
                // Diez copias bastan para volver atras sin llenar el disco con cada clic.
                try (var files = Files.list(backupFolder)) {
                    var backups = files.filter(p -> p.getFileName().toString().matches("config-[0-9]+\\.yml"))
                            .sorted((a, b) -> Long.compare(modified(b), modified(a))).toList();
                    for (int i = 10; i < backups.size(); i++) Files.delete(backups.get(i));
                }
            }
            try { Files.move(temp, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING); }
            catch (java.nio.file.AtomicMoveNotSupportedException error) {
                Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally { Files.deleteIfExists(temp); }
    }

    private static long modified(Path path) {
        try { return Files.getLastModifiedTime(path).toMillis(); }
        catch (IOException error) { return 0; }
    }
}
