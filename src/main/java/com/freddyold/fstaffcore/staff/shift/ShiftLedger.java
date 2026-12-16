package com.freddyold.fstaffcore.staff.shift;

import java.lang.ref.WeakReference;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.BiPredicate;
import java.util.function.Consumer;
import java.util.function.LongSupplier;

/** Personal and ephemeral state, scoped to one activation of staff mode. */
final class ShiftLedger {
    static final int MIN_MINUTES = 5;
    static final int MAX_MINUTES = 120;
    private final Map<UUID, Entry> states = new HashMap<>();
    private final LongSupplier now;

    ShiftLedger(LongSupplier now) {
        this.now = now;
    }

    Entry get(UUID player, Object session) {
        Entry entry = states.get(player);
        if (entry != null && entry.session.get() != session) {
            states.remove(player);
            return null;
        }
        return entry;
    }

    Entry getOrCreate(UUID player, Object session) {
        Entry entry = get(player, session);
        if (entry != null) return entry;
        entry = new Entry(session);
        states.put(player, entry);
        return entry;
    }

    void forget(UUID player) {
        states.remove(player);
    }

    void clear() {
        states.clear();
    }

    boolean isEmpty() {
        return states.isEmpty();
    }

    void pulse(BiPredicate<UUID, Object> stillAuthorized, Consumer<UUID> remind) {
        var iter = states.entrySet().iterator();
        while (iter.hasNext()) {
            var state = iter.next();
            Object session = state.getValue().session.get();
            if (session == null || !stillAuthorized.test(state.getKey(), session)) {
                iter.remove();
            } else if (state.getValue().takeDueReminder()) {
                remind.accept(state.getKey());
            }
        }
    }

    static boolean isValidMinutes(int minutes) {
        return minutes >= MIN_MINUTES && minutes <= MAX_MINUTES;
    }

    static String elapsed(long startedAtMillis, long nowMillis) {
        long seconds = TimeUnit.MILLISECONDS.toSeconds(Math.max(0L, nowMillis - startedAtMillis));
        return String.format(java.util.Locale.ROOT, "%d:%02d:%02d", seconds / 3600, seconds % 3600 / 60, seconds % 60);
    }

    final class Entry {
        private final WeakReference<Object> session;
        private final EnumSet<ShiftChecklist> completed = EnumSet.noneOf(ShiftChecklist.class);
        private boolean hasReminder;
        private boolean notified;
        private long dueAt;

        private Entry(Object session) {
            this.session = new WeakReference<>(session);
        }

        boolean hasReminder() {
            return hasReminder;
        }

        boolean schedule(int minutes) {
            if (!isValidMinutes(minutes)) return false;
            hasReminder = true;
            notified = false;
            dueAt = now.getAsLong() + TimeUnit.MINUTES.toNanos(minutes);
            return true;
        }

        void disableReminder() {
            hasReminder = false;
            notified = false;
            dueAt = 0L;
        }

        boolean snooze() {
            return hasReminder && notified && schedule(MIN_MINUTES);
        }

        long remainingMinutes() {
            if (!hasReminder) return 0;
            long nanos = dueAt - now.getAsLong();
            return nanos <= 0 ? 0 : 1 + TimeUnit.NANOSECONDS.toMinutes(nanos - 1);
        }

        private boolean takeDueReminder() {
            if (!hasReminder || notified || dueAt - now.getAsLong() > 0L) return false;
            notified = true;
            return true;
        }

        void setCompleted(ShiftChecklist item, boolean value) {
            if (value) completed.add(item);
            else completed.remove(item);
        }

        boolean isCompleted(ShiftChecklist item) {
            return completed.contains(item);
        }

        int completedCount() {
            return completed.size();
        }
    }
}
