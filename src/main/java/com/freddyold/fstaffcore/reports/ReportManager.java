package com.freddyold.fstaffcore.reports;

import com.freddyold.fstaffcore.FStaffCore;
import com.freddyold.fstaffcore.gui.GenericPlayerSelector;
import com.freddyold.fstaffcore.util.StaffAuthorization;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/** Comparte los límites entre el formulario y el comando. Solo se confirma tras guardar en SQLite. */
public final class ReportManager {
    private final FStaffCore plugin;
    private final Gate submissions = new Gate();

    public ReportManager(FStaffCore plugin) { this.plugin = plugin; }

    /** Se ejecuta en el hilo del servidor, igual que el callback de StorageManager. */
    static final class Gate {
        private final Set<UUID> pending = new HashSet<>();
        private final Map<UUID, Long> deadlines = new HashMap<>();
        private long nextSweep;

        long remaining(UUID id, long now) {
            if (nextSweep == 0 || now - nextSweep >= 0) {
                deadlines.values().removeIf(deadline -> deadline - now <= 0);
                nextSweep = now + TimeUnit.MINUTES.toNanos(1);
            }
            long nanos = deadlines.getOrDefault(id, now) - now;
            if (nanos <= 0) { deadlines.remove(id); return 0; }
            return 1 + TimeUnit.NANOSECONDS.toSeconds(nanos - 1);
        }

        boolean begin(UUID id, long now) {
            return remaining(id, now) == 0 && pending.add(id);
        }

        boolean finish(UUID id, long now, long cooldownSeconds, int savedId) {
            if (!pending.remove(id)) return false;
            if (savedId > 0 && cooldownSeconds > 0) {
                deadlines.put(id, now + TimeUnit.SECONDS.toNanos(cooldownSeconds));
            }
            return true;
        }
    }

    public static String normalize(String raw) {
        if (raw == null || raw.length() > 1024) return null;
        String reason = raw.replaceAll("[\\p{Cc}\\p{Z}]+", " ").strip();
        if (reason.isEmpty() || reason.length() > 256 || reason.indexOf('§') >= 0
                || reason.codePoints().anyMatch(c -> Character.getType(c) == Character.FORMAT)) return null;
        return reason;
    }

    public boolean ready(Player reporter) {
        if (!StaffAuthorization.sameSession(reporter)) return false;
        UUID id = reporter.getUniqueId();
        if (submissions.pending.contains(id)) {
            plugin.lang().send(reporter, "submit-report.pending");
            return false;
        }
        long seconds = submissions.remaining(id, System.nanoTime());
        if (seconds == 0) return true;
        plugin.lang().send(reporter, "reports.on-cooldown", "seconds", String.valueOf(seconds));
        return false;
    }

    public boolean available(Player reporter, Player target) {
        if (!StaffAuthorization.sameSession(reporter)) return false;
        if (target != null && reporter.getUniqueId().equals(target.getUniqueId())) {
            plugin.lang().send(reporter, "reports.cannot-report-self");
            return false;
        }
        if (target == null || !StaffAuthorization.sameSession(target)
                || !GenericPlayerSelector.publicCandidate(reporter, target)) {
            plugin.lang().send(reporter, "submit-report.gone");
            return false;
        }
        return true;
    }

    public void submit(Player reporter, Player target, String reason) {
        if (!ready(reporter) || !available(reporter, target)) return;
        String text = normalize(reason);
        if (text == null) {
            plugin.lang().send(reporter, "submit-report.invalid");
            return;
        }
        String actor = reporter.getName();
        UUID uuid = reporter.getUniqueId();
        String subject = target.getName();
        long seconds = plugin.getConfig().getLong("reports.cooldown-seconds", 60);
        if (!submissions.begin(uuid, System.nanoTime())) return;

        plugin.storage().logReport(uuid.toString(), actor, target.getUniqueId().toString(), subject, text, id -> {
            int savedId = id == null ? -1 : id;
            if (!submissions.finish(uuid, System.nanoTime(), seconds, savedId)) return;
            if (savedId <= 0) {
                if (StaffAuthorization.sameSession(reporter)) plugin.lang().send(reporter, switch (savedId) {
                    case -2 -> "submit-report.duplicate";
                    case -3 -> "submit-report.limit";
                    default -> "submit-report.failed";
                });
                return;
            }
            if (StaffAuthorization.sameSession(reporter)) {
                plugin.lang().send(reporter, "reports.submitted", "player", subject, "id", String.valueOf(savedId));
                plugin.lang().send(reporter, "submit-report.receipt", "id", String.valueOf(savedId));
            }
            notifyStaff(actor, subject, text, savedId);
        });
    }

    private void notifyStaff(String reporter, String target, String reason, int id) {
        for (UUID uuid : plugin.staffMode().getActiveSessions().keySet()) {
            Player staff = plugin.getServer().getPlayer(uuid);
            if (!StaffAuthorization.canView(staff, "fstaffmode.use")) continue;
            plugin.lang().send(staff, "reports.staff-alert", "reporter", reporter,
                    "player", target, "reason", reason, "id", String.valueOf(id));
            playAlertSound(staff);
        }
    }

    private void playAlertSound(Player staff) {
        String soundName = plugin.getConfig().getString("reports.notify-sound", "BLOCK_NOTE_BLOCK_BELL");
        if (soundName == null || soundName.isBlank()) return;
        try {
            staff.playSound(staff.getLocation(), com.freddyold.fstaffcore.util.PaperEffects.sound(soundName), 1f, 1f);
        } catch (IllegalArgumentException e) {
            plugin.getLogger().warning("Sonido inválido en reports.notify-sound: " + soundName);
        }
    }

    public void clearOnQuit(Player player) {
        // Conservar el límite hasta su vencimiento aunque el jugador vuelva a entrar.
        submissions.remaining(player.getUniqueId(), System.nanoTime());
    }
}
