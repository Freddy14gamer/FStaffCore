package com.freddyold.fstaffcore;

import com.freddyold.fstaffcore.analyzer.AnalyzerClickListener;
import com.freddyold.fstaffcore.analyzer.AnalyzerCombatListener;
import com.freddyold.fstaffcore.analyzer.AnalyzerManager;
import com.freddyold.fstaffcore.api.FStaffAPI;
import com.freddyold.fstaffcore.api.FStaffAPIImpl;
import com.freddyold.fstaffcore.commands.CommandDirectSanctions;
import com.freddyold.fstaffcore.commands.CommandFS;
import com.freddyold.fstaffcore.commands.CommandFSC;
import com.freddyold.fstaffcore.communication.StaffChatListener;
import com.freddyold.fstaffcore.communication.StaffChatManager;
import com.freddyold.fstaffcore.easteregg.EasterEggManager;
import com.freddyold.fstaffcore.easteregg.FreddyoldEasterEggListener;
import com.freddyold.fstaffcore.esp.ESPManager;
import com.freddyold.fstaffcore.freeze.FreezeChatListener;
import com.freddyold.fstaffcore.freeze.FreezeListener;
import com.freddyold.fstaffcore.freeze.FreezeManager;
import com.freddyold.fstaffcore.freeze.FreezeScoreboardManager;
import com.freddyold.fstaffcore.gui.ConfigGUIListener;
import com.freddyold.fstaffcore.gui.DurationPickerListener;
import com.freddyold.fstaffcore.gui.GenericPlayerSelectorListener;
import com.freddyold.fstaffcore.gui.GuiInteractionGuard;
import com.freddyold.fstaffcore.gui.HistoryAutoRefresh;
import com.freddyold.fstaffcore.gui.PanelGUIListener;
import com.freddyold.fstaffcore.gui.RankGUIListener;
import com.freddyold.fstaffcore.gui.ReadOnlyContainerGUIListener;
import com.freddyold.fstaffcore.gui.SanctionsGUIListener;
import com.freddyold.fstaffcore.integrations.FStaffPlaceholders;
import com.freddyold.fstaffcore.investigation.InvestigationManager;
import com.freddyold.fstaffcore.lang.LangManager;
import com.freddyold.fstaffcore.listeners.ChatInputListener;
import com.freddyold.fstaffcore.listeners.InventoryLockListener;
import com.freddyold.fstaffcore.listeners.PlayerConnectionListener;
import com.freddyold.fstaffcore.listeners.StaffKitListener;
import com.freddyold.fstaffcore.ranks.RankManager;
import com.freddyold.fstaffcore.reports.CommandReport;
import com.freddyold.fstaffcore.reports.ReportManager;
import com.freddyold.fstaffcore.sanctions.MuteListener;
import com.freddyold.fstaffcore.sanctions.MuteManager;
import com.freddyold.fstaffcore.sanctions.SanctionManager;
import com.freddyold.fstaffcore.staff.BuildModeManager;
import com.freddyold.fstaffcore.staff.StaffIndicatorManager;
import com.freddyold.fstaffcore.staff.StaffModeManager;
import com.freddyold.fstaffcore.staff.StaffModeRestrictionListener;
import com.freddyold.fstaffcore.storage.StorageManager;
import com.freddyold.fstaffcore.supervision.SupervisionManager;
import com.freddyold.fstaffcore.supervision.WatchManager;
import com.freddyold.fstaffcore.util.ChatInputManager;
import com.freddyold.fstaffcore.util.StartupBanner;
import com.freddyold.fstaffcore.vanish.VanishContainerPeekListener;
import com.freddyold.fstaffcore.vanish.VanishManager;
import org.bstats.bukkit.Metrics;
import org.bstats.charts.SimplePie;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;

/**
 * FStaffCore - HCF-style Staff Mode plugin.
 * Author: Freddyold
 *
 * This class only wires managers together and registers commands/listeners.
 * All real logic lives in the dedicated packages (staff, freeze, vanish, etc.)
 * so each feature stays isolated and easy to extend.
 */
public class FStaffCore extends JavaPlugin {

    private static final int BSTATS_PLUGIN_ID = 33335;

    private static FStaffCore instance;

    private LangManager langManager;
    private StorageManager storageManager;
    private StaffModeManager staffModeManager;
    private com.freddyold.fstaffcore.staff.shift.StaffShiftCommand staffShiftCommand;
    private FreezeManager freezeManager;
    private VanishManager vanishManager;
    private AnalyzerManager analyzerManager;
    private SanctionManager sanctionManager;
    private MuteManager muteManager;
    private SupervisionManager supervisionManager;
    private InvestigationManager investigationManager;
    private ChatInputManager chatInputManager;
    private RankManager rankManager;
    private ESPManager espManager;
    private StaffChatManager staffChatManager;
    private WatchManager watchManager;
    private EasterEggManager easterEggManager;
    private StaffIndicatorManager staffIndicatorManager;
    private FreezeScoreboardManager freezeScoreboardManager;
    private ReportManager reportManager;
    private com.freddyold.fstaffcore.gui.MenuEffects menuEffects;
    public com.freddyold.fstaffcore.gui.MenuEffects menuEffects() { return menuEffects; }
    private BuildModeManager buildModeManager;
    private FStaffPlaceholders placeholders;
    private Metrics metrics;
    private com.freddyold.fstaffcore.config.ConfigurationManager configurationManager;
    private org.bukkit.scheduler.BukkitTask dailySummaryTask;
    private volatile org.bukkit.configuration.file.YamlConfiguration activeConfiguration;
    private volatile boolean shuttingDown;
    private long enabledAtNanos;
    private com.freddyold.fstaffcore.staff.StaffPreferences staffPreferences;

    @Override
    public void onEnable() {
        long startupStarted = System.nanoTime();
        enabledAtNanos = startupStarted;
        instance = this;
        shuttingDown = false;

        saveDefaultConfig();
        try {
            configurationManager = new com.freddyold.fstaffcore.config.ConfigurationManager(this);
        } catch (Exception error) {
            getLogger().severe("Config.yml invalido: " + error.getMessage() + ". Corrige el archivo antes de iniciar; no se ha sustituido.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        saveResourceIfMissing("lang/es.yml");
        saveResourceIfMissing("lang/en.yml");

        // Order matters: lang and storage first, everything else depends on them.
        this.langManager = new LangManager(this);
        this.staffPreferences = new com.freddyold.fstaffcore.staff.StaffPreferences(this);
        this.storageManager = new StorageManager(this);
        if (!storageManager.isReady()) {
            getLogger().severe("FStaffCore no puede iniciar sin su base de datos. Se desactiva para evitar sanciones sin registro; revisa el error anterior.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        this.staffModeManager = new StaffModeManager(this);
        this.freezeManager = new FreezeManager(this);
        this.vanishManager = new VanishManager(this);
        this.analyzerManager = new AnalyzerManager(this);
        this.sanctionManager = new SanctionManager(this);
        this.muteManager = new MuteManager();
        this.supervisionManager = new SupervisionManager(this);
        this.investigationManager = new InvestigationManager(this);
        this.chatInputManager = new ChatInputManager();
        this.rankManager = new RankManager(this);
        this.espManager = new ESPManager(this);
        this.staffChatManager = new StaffChatManager(this);
        this.watchManager = new WatchManager(this);
        this.easterEggManager = new EasterEggManager(this);
        this.staffIndicatorManager = new StaffIndicatorManager(this);
        this.freezeScoreboardManager = new FreezeScoreboardManager(this);
        this.reportManager = new ReportManager(this);
        this.buildModeManager = new BuildModeManager(this);

        restoreActiveMutes();
        registerListeners();
        registerCommands();
        staffPreferences.start();
        setupMetrics();
        setupPlaceholderApi();
        setupPublicApi();
        setupDailySummary();
        setupSanctionExpirySweep();

        investigationManager.startMarkerTask();
        espManager.startTask();
        freezeScoreboardManager.startTask();
        vanishManager.startRetargetTask();
        freezeManager.startDisconnectBanCleanup();
        analyzerManager.startCleanupTask();

        StartupBanner.show(this, (System.nanoTime() - startupStarted) / 1_000_000, placeholders != null);
    }

    @Override
    public void onDisable() {
        shuttingDown = true;
        if (staffPreferences != null) staffPreferences.stop();
        if (staffShiftCommand != null) staffShiftCommand.stop();
        if (metrics != null) {
            metrics.shutdown();
        }
        HistoryAutoRefresh.stopAll();
        if (menuEffects != null) {
            menuEffects.stop();
            for (var viewer : getServer().getOnlinePlayers()) {
                var top = viewer.getOpenInventory().getTopInventory();
                if (top != null && top.getHolder() instanceof com.freddyold.fstaffcore.gui.FStaffGuiHolder)
                    viewer.closeInventory();
            }
        }
        if (analyzerManager != null) {
            analyzerManager.stopCleanupTask();
        }
        if (staffModeManager != null) {
            staffModeManager.restoreAllOnShutdown();
        }
        if (investigationManager != null) {
            investigationManager.stopMarkerTask();
        }
        if (espManager != null) {
            espManager.stopTask();
        }
        if (vanishManager != null) {
            vanishManager.stopRetargetTask();
        }
        if (freezeScoreboardManager != null) {
            freezeScoreboardManager.stopTask();
        }
        if (freezeManager != null) {
            freezeManager.stopDisconnectBanCleanup();
        }
        if (placeholders != null) {
            placeholders.stopCacheRefresh();
            placeholders.unregister();
        }
        if (rankManager != null) {
            rankManager.shutdown();
        }
        if (storageManager != null) {
            storageManager.close();
        }
        if (instance == this) instance = null;
        getLogger().info("v" + getDescription().getVersion() + " | APAGADO | tareas detenidas y sesiones restauradas.");
    }

    private void registerListeners() {
        var pm = getServer().getPluginManager();
        pm.registerEvents(new FreezeListener(this), this);
        pm.registerEvents(new PlayerConnectionListener(this), this);
        pm.registerEvents(new StaffKitListener(this), this);
        pm.registerEvents(new InventoryLockListener(this), this);
        pm.registerEvents(new SanctionsGUIListener(this), this);
        pm.registerEvents(new PanelGUIListener(this), this);
        pm.registerEvents(new ConfigGUIListener(this), this);
        pm.registerEvents(new MuteListener(this), this);
        pm.registerEvents(new com.freddyold.fstaffcore.sanctions.SanctionLoginScreenListener(this), this);
        pm.registerEvents(new ChatInputListener(this), this);
        pm.registerEvents(new GenericPlayerSelectorListener(), this);
        pm.registerEvents(new GuiInteractionGuard(), this);
        menuEffects = new com.freddyold.fstaffcore.gui.MenuEffects(this);
        pm.registerEvents(menuEffects, this);
        pm.registerEvents(new com.freddyold.fstaffcore.gui.ReportGUI(this), this);
        pm.registerEvents(new com.freddyold.fstaffcore.gui.SubmitReportListener(this), this);
        pm.registerEvents(new DurationPickerListener(this), this);
        pm.registerEvents(new RankGUIListener(this), this);
        pm.registerEvents(new StaffChatListener(this), this);
        pm.registerEvents(new FreddyoldEasterEggListener(this), this);
        pm.registerEvents(new AnalyzerClickListener(this), this);
        pm.registerEvents(new AnalyzerCombatListener(this), this);
        pm.registerEvents(new StaffModeRestrictionListener(this), this);
        pm.registerEvents(new com.freddyold.fstaffcore.gui.InvseeGUIListener(), this);
        pm.registerEvents(new com.freddyold.fstaffcore.gui.PlayerHistoryGUIListener(this), this);
        pm.registerEvents(new com.freddyold.fstaffcore.gui.BanHistoryGUIListener(this), this);
        pm.registerEvents(new com.freddyold.fstaffcore.gui.MuteHistoryGUIListener(this), this);
        pm.registerEvents(new com.freddyold.fstaffcore.gui.KickHistoryGUIListener(this), this);
        pm.registerEvents(new com.freddyold.fstaffcore.gui.NotesHistoryGUIListener(this), this);
        pm.registerEvents(new VanishContainerPeekListener(this), this);
        pm.registerEvents(new ReadOnlyContainerGUIListener(), this);
        pm.registerEvents(new FreezeChatListener(this), this);
    }

    private void registerCommands() {
        var fshift = getCommand("fshift");
        if (fshift != null) {
            staffShiftCommand = new com.freddyold.fstaffcore.staff.shift.StaffShiftCommand(this);
            fshift.setExecutor(staffShiftCommand);
            fshift.setTabCompleter(staffShiftCommand);
            getServer().getPluginManager().registerEvents(staffShiftCommand, this);
        }
        var fsCommand = getCommand("fs");
        if (fsCommand != null) {
            CommandFS commandFS = new CommandFS(this);
            fsCommand.setExecutor(commandFS);
            fsCommand.setTabCompleter(commandFS);
        }

        var fscCommand = getCommand("fsc");
        if (fscCommand != null) {
            CommandFSC commandFSC = new CommandFSC(this);
            fscCommand.setExecutor(commandFSC);
            fscCommand.setTabCompleter(commandFSC);
        }

        CommandDirectSanctions directSanctions = new CommandDirectSanctions(this);
        for (String name : new String[]{"fban", "ftempban", "fbanip", "ftempbanip", "fmute", "ftempmute", "fkick", "funban", "funmute"}) {
            var cmd = getCommand(name);
            if (cmd != null) {
                cmd.setExecutor(directSanctions);
                cmd.setTabCompleter(directSanctions);
            }
        }

        var receipts = getCommand("myreports");
        if (receipts != null) {
            receipts.setExecutor(new com.freddyold.fstaffcore.reports.ReportStatus(this));
            receipts.setTabCompleter((sender, command, alias, args) -> java.util.List.of());
        }
        var reportCommand = getCommand("report");
        if (reportCommand != null) {
            CommandReport commandReport = new CommandReport(this);
            reportCommand.setExecutor(commandReport);
            reportCommand.setTabCompleter(commandReport);
        }

    }

    private void setupMetrics() {
        if (!getConfig().getBoolean("metrics.enabled", true)) return;
        metrics = new Metrics(this, BSTATS_PLUGIN_ID);

        metrics.addCustomChart(new SimplePie("storage_type",
                () -> getConfig().getString("integrations.storage-type", "sqlite")));

        metrics.addCustomChart(new SimplePie("double_confirm_permaban",
                () -> String.valueOf(getConfig().getBoolean("sanctions.double-confirm-permaban", true))));

        metrics.addCustomChart(new SimplePie("default_language",
                () -> getConfig().getString("general.default-language", "es")));

        metrics.addCustomChart(new SimplePie("rank_provider", () -> rankManager.provider().providerName()));
    }

    /**
     * Soft-depends on PlaceholderAPI: only registers if both the plugin is
     * present on the server AND the admin left the integration enabled in
     * config.yml. Never fails onEnable() if PlaceholderAPI is missing.
     */
    private void setupPlaceholderApi() {
        if (!getConfig().getBoolean("integrations.placeholderapi", true)) {
            return;
        }
        if (!getServer().getPluginManager().isPluginEnabled("PlaceholderAPI")) {
            return;
        }
        var expansion = new FStaffPlaceholders(this);
        if (!expansion.register()) {
            getLogger().warning("PlaceholderAPI no acepto la expansion fstaffcore. Comprueba si hay otra copia registrada.");
            return;
        }
        this.placeholders = expansion;
        expansion.startCacheRefresh();
        getLogger().fine("Integración con PlaceholderAPI activada.");
    }

    /** Registers FStaffAPI via Bukkit's ServicesManager so other plugins can query staff state. */
    private void setupPublicApi() {
        if (!getConfig().getBoolean("integrations.public-api", true)) {
            return;
        }
        getServer().getServicesManager().register(FStaffAPI.class, new FStaffAPIImpl(this), this, ServicePriority.Normal);
    }

    /** Schedules the daily summary to fire once every 24h starting at the next local midnight. */
    private void setupDailySummary() {
        if (dailySummaryTask != null) { dailySummaryTask.cancel(); dailySummaryTask = null; }
        if (!getConfig().getBoolean("supervision.daily-summary-enabled", true)) {
            return;
        }
        long ticksUntilMidnight = ChronoUnit.SECONDS.between(
                java.time.LocalDateTime.now(),
                LocalDate.now().plusDays(1).atTime(LocalTime.MIDNIGHT)
        ) * 20L;
        long dayInTicks = 24L * 60L * 60L * 20L;
        dailySummaryTask = getServer().getScheduler().runTaskTimer(this, () -> supervisionManager.sendDailySummary(), Math.max(1, ticksUntilMidnight), dayInTicks);
    }

    /** Reinicia solo las tareas afectadas, sin vaciar sesiones ni investigaciones. */
    public void applyConfiguration(String path) {
        boolean all = path.equals("all");
        if (all || path.equals("general.default-language")) langManager.reload();
        if (all || path.startsWith("investigation.")) {
            investigationManager.stopMarkerTask(); investigationManager.startMarkerTask();
        }
        if (all || path.startsWith("esp.")) espManager.reloadTask();
        if (all || path.startsWith("freeze-scoreboard.")) freezeScoreboardManager.reloadSettings();
        if (all || path.startsWith("general.staff-indicator")) staffIndicatorManager.refreshEveryone();
        if (menuEffects != null && (all || path.startsWith("gui.theme."))) menuEffects.reload();
        if (all || path.startsWith("gui.auto-refresh.")) HistoryAutoRefresh.restartOpen(this);
        if (all || path.equals("supervision.daily-summary-enabled")) setupDailySummary();
        if (all || path.equals("integrations.placeholderapi")) {
            if (placeholders != null) { placeholders.stopCacheRefresh(); placeholders.unregister(); placeholders = null; }
            setupPlaceholderApi();
        }
        if (all || path.equals("integrations.public-api")) {
            getServer().getServicesManager().unregisterAll(this);
            setupPublicApi();
        }
    }

    public com.freddyold.fstaffcore.config.ConfigurationManager configuration() { return configurationManager; }
    public boolean placeholderApiActive() { return placeholders != null; }

    @Override
    public org.bukkit.configuration.file.FileConfiguration getConfig() {
        return activeConfiguration == null ? super.getConfig() : activeConfiguration;
    }

    @Override
    public void reloadConfig() {
        if (configurationManager == null) super.reloadConfig();
        else configurationManager.reloadFromServerApi();
    }

    /** Publica exactamente el archivo validado, sin leer otra version entre medias. */
    public void installConfiguration(org.bukkit.configuration.file.YamlConfiguration validated) {
        activeConfiguration = validated;
    }

    /** Marca las sanciones temporales vencidas para conservar sus tres estados. */
    private void setupSanctionExpirySweep() {
        Runnable sweep = () -> {
            storageManager.queryExpiredActiveBans(rows -> rows.forEach(this::markExpiredBan));
            storageManager.queryExpiredActiveMutes(rows -> rows.forEach(this::markExpiredMute));
        };
        sweep.run();
        getServer().getScheduler().runTaskTimer(this, sweep, 20L * 60L, 20L * 60L);
    }

    private void markExpiredBan(String row) {
        String[] parts = row.split(java.util.regex.Pattern.quote("|"), 3);
        if (parts.length == 3 && hasExpired(parts[1], parts[2])) {
            storageManager.markBanExpiredNaturally(parts[0], parts[1], Long.parseLong(parts[2]));
        }
    }

    private void markExpiredMute(String row) {
        String[] parts = row.split(java.util.regex.Pattern.quote("|"), 3);
        if (parts.length == 3 && hasExpired(parts[1], parts[2])) {
            storageManager.markMuteExpiredNaturally(parts[0], parts[1], Long.parseLong(parts[2]));
        }
    }

    private boolean hasExpired(String durationLabel, String startedAt) {
        try {
            return System.currentTimeMillis() >= Long.parseLong(startedAt) + sanctionManager.parseDurationMillis(durationLabel);
        } catch (IllegalArgumentException e) {
            getLogger().warning("No se pudo interpretar una duración de sanción almacenada: " + durationLabel);
            return false;
        }
    }

    /** Restaura los mutes activos; sin esto se perderian al reiniciar el servidor. */
    private void restoreActiveMutes() {
        storageManager.queryActiveMutes(rows -> rows.forEach(mute -> {
            if (mute.durationLabel() == null) {
                muteManager.restore(java.util.UUID.fromString(mute.targetUuid()), null, mute.runtimeCreated());
                return;
            }
            try {
                long expiry = mute.expiresAt() > 0 ? mute.expiresAt()
                        : mute.mutedAt() + sanctionManager.parseDurationMillis(mute.durationLabel());
                if (System.currentTimeMillis() < expiry) {
                    muteManager.restore(java.util.UUID.fromString(mute.targetUuid()), expiry, mute.runtimeCreated());
                } else {
                    storageManager.markMuteExpiredNaturally(mute.targetUuid(), mute.durationLabel(), mute.mutedAt());
                }
            } catch (IllegalArgumentException e) {
                getLogger().warning("No se pudo restaurar un mute con duración inválida: " + mute.durationLabel());
            }
        }));
    }

    private void saveResourceIfMissing(String path) {
        if (getDataFolder().toPath().resolve(path).toFile().exists()) {
            return;
        }
        saveResource(path, false);
    }

    public static FStaffCore getInstance() {
        return instance;
    }

    public LangManager lang() {
        return langManager;
    }

    public StorageManager storage() {
        return storageManager;
    }

    public com.freddyold.fstaffcore.staff.StaffPreferences staffPreferences() {
        return staffPreferences;
    }

    public StaffModeManager staffMode() {
        return staffModeManager;
    }

    public FreezeManager freeze() {
        return freezeManager;
    }

    public VanishManager vanish() {
        return vanishManager;
    }

    public AnalyzerManager analyzer() {
        return analyzerManager;
    }

    public SanctionManager sanctions() {
        return sanctionManager;
    }

    public MuteManager mute() {
        return muteManager;
    }

    public SupervisionManager supervision() {
        return supervisionManager;
    }

    public InvestigationManager investigation() {
        return investigationManager;
    }

    public ChatInputManager chatInput() {
        return chatInputManager;
    }

    public RankManager ranks() {
        return rankManager;
    }

    public ESPManager esp() {
        return espManager;
    }

    public StaffChatManager staffChat() {
        return staffChatManager;
    }

    public WatchManager watch() {
        return watchManager;
    }

    public EasterEggManager easterEggs() {
        return easterEggManager;
    }

    public StaffIndicatorManager staffIndicator() {
        return staffIndicatorManager;
    }

    public FreezeScoreboardManager freezeScoreboard() {
        return freezeScoreboardManager;
    }

    public ReportManager reports() {
        return reportManager;
    }

    public BuildModeManager buildMode() {
        return buildModeManager;
    }

    public long uptimeMillis() {
        return java.util.concurrent.TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - enabledAtNanos);
    }

    public boolean isShuttingDown() {
        return shuttingDown;
    }
}
