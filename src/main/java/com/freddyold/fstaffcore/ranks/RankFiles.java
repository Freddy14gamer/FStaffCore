package com.freddyold.fstaffcore.ranks;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashMap;
import java.util.Map;

/** Los nodos con puntos se guardan como datos, no como rutas del yml. */
public final class RankFiles {
    private RankFiles() { }
    public static void writePermissions(YamlConfiguration yaml, String path, Map<String, Long> permissions) {
        yaml.set(path, permissions.entrySet().stream().sorted(Map.Entry.comparingByKey())
                .map(entry -> Map.of("node", entry.getKey(), "expires-at", entry.getValue())).toList());
    }
    public static Map<String, Long> readPermissions(YamlConfiguration yaml, String path) {
        var result = new LinkedHashMap<String, Long>();
        if (yaml.isList(path)) {
            for (Object value : yaml.getList(path)) {
                if (!(value instanceof Map<?, ?> row) || !(row.get("node") instanceof String node)
                        || !(row.get("expires-at") instanceof Number expiry)) throw new IllegalArgumentException("Permiso individual invalido.");
                result.put(node, expiry.longValue());
            }
        } else {
            var section = yaml.getConfigurationSection(path);
            if (section == null) throw new IllegalArgumentException("Lista de permisos individuales invalida.");
            // Recupera tambien los nodos que una version anterior separo por los puntos.
            section.getValues(true).forEach((node, value) -> {
                if (value instanceof Number expiry) result.put(node, expiry.longValue());
                else if (!(value instanceof ConfigurationSection)) throw new IllegalArgumentException("Duracion de permiso invalida.");
            });
        }
        return result;
    }
    public static void save(Path path, YamlConfiguration yaml) throws IOException {
        Files.createDirectories(path.getParent());
        Path temp = Files.createTempFile(path.getParent(), "ranks-", ".tmp");
        try {
            Files.writeString(temp, yaml.saveToString(), StandardCharsets.UTF_8);
            // Una copia anterior basta para recuperar un guardado de rangos sin llenar el disco.
            if (Files.exists(path)) Files.copy(path, path.resolveSibling("ranks.yml.bak"), StandardCopyOption.REPLACE_EXISTING);
            try { Files.move(temp, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING); }
            catch (java.nio.file.AtomicMoveNotSupportedException error) { Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING); }
        } finally { Files.deleteIfExists(temp); }
    }
}
