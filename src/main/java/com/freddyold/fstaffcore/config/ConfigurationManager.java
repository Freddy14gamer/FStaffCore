package com.freddyold.fstaffcore.config;

import com.freddyold.fstaffcore.FStaffCore;
import com.freddyold.fstaffcore.util.StaffAuthorization;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;

/** Valida antes de tocar el archivo o la configuracion que usa el servidor. */
public final class ConfigurationManager {
    public record Result(boolean success, String message, List<ConfigurationSchema.Issue> issues) { }
    private final FStaffCore plugin;
    private final YamlConfiguration defaults;
    private final ConfigurationSchema schema;
    private String lastError = "";
    private boolean restartRequired;

    public ConfigurationManager(FStaffCore plugin) throws Exception {
        this.plugin = plugin;
        try (var stream = plugin.getResource("config.yml")) {
            if (stream == null) throw new IllegalStateException("Falta config.yml dentro del JAR.");
            try (var reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
                defaults = YamlConfiguration.loadConfiguration(reader);
            }
        }
        schema = new ConfigurationSchema(defaults);
        Result result = load(false);
        if (!result.success()) throw new IllegalStateException(lastError);
    }

    public ConfigurationSchema schema() { return schema; }
    public String lastError() { return lastError; }
    public boolean restartRequired() { return restartRequired; }

    public Result reload(Player actor) {
        if (!StaffAuthorization.canExecute(actor, "fstaffmode.config")) return failure("permission", List.of());
        return load(true);
    }

    /** La API de Bukkit es para plugins de confianza, no para saltarse el permiso del menu. */
    public Result reloadFromServerApi() {
        if (!org.bukkit.Bukkit.isPrimaryThread()) {
            plugin.getServer().getScheduler().runTask(plugin, () -> load(plugin.lang() != null && plugin.storage() != null));
            return new Result(false, "pending", List.of());
        }
        return load(plugin.lang() != null && plugin.storage() != null);
    }

    private Result load(boolean apply) {
        try {
            var candidate = ConfigurationFiles.read(plugin.getDataFolder().toPath().resolve("config.yml"));
            boolean missing = ConfigurationFiles.mergeMissing(candidate, defaults);
            missing |= ConfigurationFiles.migrateLegacy(candidate);
            var issues = schema.validate(candidate);
            if (!issues.isEmpty()) return failure("invalid", issues);
            if (!languageExists(candidate.getString("general.default-language")))
                return failure("invalid", List.of(new ConfigurationSchema.Issue("general.default-language", "language-file")));
            if (missing) ConfigurationFiles.save(plugin.getDataFolder().toPath().resolve("config.yml"), candidate);
            plugin.installConfiguration(candidate);
            lastError = "";
            if (apply && !applySafely("all")) return new Result(true, "restart-required", List.of());
            return new Result(true, "saved", List.of());
        } catch (Exception error) {
            plugin.getLogger().warning("No se pudo cargar config.yml: " + error.getClass().getSimpleName()
                    + ". Se conserva la configuracion que ya estaba funcionando.");
            return failure("file", List.of());
        }
    }

    public Result change(Player actor, ConfigSetting setting, Object expected, Object value) {
        if (!StaffAuthorization.canExecute(actor, "fstaffmode.config") || setting == null || !setting.editable())
            return failure("permission", List.of());
        if (!Objects.equals(plugin.getConfig().get(setting.path()), expected)) return failure("conflict", List.of());
        try {
            var candidate = new YamlConfiguration();
            candidate.loadFromString(plugin.getConfig().saveToString());
            candidate.set(setting.path(), value);
            var issues = schema.validate(candidate);
            if (!issues.isEmpty()) return failure("invalid", issues);
            if (!languageExists(candidate.getString("general.default-language")))
                return failure("invalid", List.of(new ConfigurationSchema.Issue("general.default-language", "language-file")));
            var disk = ConfigurationFiles.read(plugin.getDataFolder().toPath().resolve("config.yml"));
            ConfigurationFiles.mergeMissing(disk, defaults);
            ConfigurationFiles.migrateLegacy(disk);
            // Si alguien edito el yml a mano, primero debe recargarlo para no perder sus cambios.
            var live = new YamlConfiguration(); live.loadFromString(plugin.getConfig().saveToString());
            if (!sameValues(disk, live)) return failure("conflict", List.of());
            if (!StaffAuthorization.canExecute(actor, "fstaffmode.config")) return failure("permission", List.of());
            ConfigurationFiles.save(plugin.getDataFolder().toPath().resolve("config.yml"), candidate);
            plugin.installConfiguration(candidate);
            boolean applied = applySafely(setting.path());
            plugin.storage().logAction(actor.getUniqueId().toString(), null, "CONFIG_EDIT", setting.path());
            if (applied) lastError = "";
            return new Result(true, applied ? "saved" : "restart-required", List.of());
        } catch (Exception error) {
            plugin.getLogger().warning("No se pudo guardar el ajuste " + setting.path() + ": " + error.getClass().getSimpleName());
            return failure("file", List.of());
        }
    }

    public static boolean sameValues(YamlConfiguration a, YamlConfiguration b) {
        var av = new java.util.HashMap<>(a.getValues(true)); av.entrySet().removeIf(e -> e.getValue() instanceof org.bukkit.configuration.ConfigurationSection);
        var bv = new java.util.HashMap<>(b.getValues(true)); bv.entrySet().removeIf(e -> e.getValue() instanceof org.bukkit.configuration.ConfigurationSection);
        return av.equals(bv);
    }

    private Result failure(String reason, List<ConfigurationSchema.Issue> issues) {
        lastError = reason + (issues.isEmpty() ? "" : ": " + issues.get(0).path() + " (" + issues.get(0).rule() + ")");
        return new Result(false, reason, issues);
    }

    private boolean languageExists(String code) throws java.io.IOException {
        if (java.nio.file.Files.isRegularFile(plugin.getDataFolder().toPath().resolve("lang/" + code + ".yml"))) return true;
        try (var resource = plugin.getResource("lang/" + code + ".yml")) { return resource != null; }
    }

    private boolean applySafely(String path) {
        try { plugin.applyConfiguration(path); if (path.equals("all")) restartRequired = false; return true; }
        catch (RuntimeException error) {
            restartRequired = true;
            lastError = "restart-required: " + path;
            plugin.getLogger().warning("La configuracion se guardo, pero un componente no pudo actualizarse ("
                    + error.getClass().getSimpleName() + "). Reinicia el servidor antes de continuar.");
            return false;
        }
    }
}
