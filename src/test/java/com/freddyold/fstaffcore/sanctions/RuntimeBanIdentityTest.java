package com.freddyold.fstaffcore.sanctions;

import com.freddyold.fstaffcore.storage.HistoryEntry;
import org.bukkit.BanEntry;
import org.junit.Test;
import java.lang.reflect.Proxy;
import java.util.Date;
import static org.junit.Assert.*;

/** Un ban externo parecido no debe pasar por el que se selecciono en el historial. */
public class RuntimeBanIdentityTest {
    private final HistoryEntry record = new HistoryEntry(1, HistoryEntry.Kind.BAN, "target-uuid", "Target", "Staff",
            "Reason", "1h", 1000123, true, null, null, 0, "NAME", "target", 1000000, 4600000, "FStaffCore:original-token");
    private BanEntry live(String source, long created) {
        return (BanEntry) Proxy.newProxyInstance(BanEntry.class.getClassLoader(), new Class<?>[]{BanEntry.class}, (object, method, args) -> switch (method.getName()) {
            case "getCreated" -> new Date(created);
            case "getExpiration" -> new Date(record.expiresAt());
            case "getReason" -> record.reason();
            case "getSource" -> source;
            default -> throw new UnsupportedOperationException(method.getName());
        });
    }
    @Test public void privateNoteCannotReplacePublicReason() {
        var draft = new PendingSanction(java.util.UUID.randomUUID(), "Staff", java.util.UUID.randomUUID(), "Target");
        for (String visible : new String[]{null, "", " ", "Reason"}) {
            draft.reason("staff only", visible);
            assertEquals("Reason".equals(visible) ? "Reason" : "FStaffCore", SanctionManager.publicReason(draft));
        }
    }

    @Test public void editingANoteDoesNotBreakIdentityOfLiveBan() {
        var edited = new HistoryEntry(1, HistoryEntry.Kind.BAN, "target-uuid", "Target", "Staff",
                "staff only", "1h", 1000123, true, null, null, 0, "NAME", "target", 1000000,
                4600000, record.runtimeSource(), "Reason");
        assertTrue(RuntimeBanIdentity.matches(edited, live(record.runtimeSource(), 1000123)));
    }

    @Test public void externalReplacementInSameSecondWithSameReasonIsRejected() {
        assertFalse(RuntimeBanIdentity.matches(record, live("Staff", 1000456)));
        assertFalse(RuntimeBanIdentity.matches(record, live("FStaffCore:different-token", 1000456)));
    }
    @Test public void storedBanStillMatchesAfterTimestampSerialization() {
        assertTrue(RuntimeBanIdentity.matches(record, live(record.runtimeSource(), 1000123)));
        assertTrue(RuntimeBanIdentity.matches(record, live(record.runtimeSource(), 1000000)));
    }
}
