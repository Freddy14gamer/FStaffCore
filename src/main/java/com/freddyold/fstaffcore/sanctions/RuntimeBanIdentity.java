package com.freddyold.fstaffcore.sanctions;

import com.freddyold.fstaffcore.storage.HistoryEntry;
import org.bukkit.BanEntry;
import java.util.Objects;

/** La marca unica distingue incluso dos bans iguales aplicados en el mismo segundo. */
public final class RuntimeBanIdentity {
    private RuntimeBanIdentity() { }
    public static boolean matches(HistoryEntry record, BanEntry live) {
        return record.editable() && live != null && live.getCreated() != null
                && live.getCreated().getTime() / 1000 * 1000 == record.runtimeCreated()
                && Objects.equals(live.getSource(), record.runtimeSource())
                && Objects.equals(live.getReason(), record.liveReason())
                && (live.getExpiration() == null ? 0 : live.getExpiration().getTime()) == record.expiresAt();
    }
}
