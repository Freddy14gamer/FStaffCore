package com.freddyold.fstaffcore.gui;

import com.freddyold.fstaffcore.storage.ReportRepository;

import java.time.Duration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Personal, in-memory bookmarks; accessed only from the server thread. */
final class ReportInboxPreferences {
    enum Recency {
        ANY("recency-any",Duration.ZERO), DAY("recency-day",Duration.ofDays(1)),
        WEEK("recency-week",Duration.ofDays(7));

        final String textKey;
        private final long windowMs;
        Recency(String textKey, Duration window) { this.textKey=textKey; this.windowMs=window.toMillis(); }
        Recency next() { return values()[(ordinal()+1)%values().length]; }
        long cutoff(long now) { return windowMs==0 ? 0 : Math.max(0,now-windowMs); }
    }

    /** Zero-based internal page, or -1 for invalid input. */
    static int pageIndex(String text, int pages) {
        try {
            int page=Integer.parseInt(text.strip());
            return page>=1 && page<=pages ? page-1 : -1;
        } catch (NumberFormatException error) {
            return -1;
        }
    }

    enum BookmarkChange { ADDED, REMOVED, FULL }

    private final Map<UUID,Set<Integer>> saved=new HashMap<>();

    Set<Integer> bookmarks(UUID moderator) {
        var ids=saved.get(moderator);
        return ids==null ? Set.of() : Set.copyOf(ids);
    }

    int count(UUID moderator) {
        var ids=saved.get(moderator);
        return ids==null ? 0 : ids.size();
    }

    boolean contains(UUID moderator, int report) {
        var ids=saved.get(moderator);
        return ids!=null && ids.contains(report);
    }

    BookmarkChange toggle(UUID moderator, int report) {
        var ids=saved.computeIfAbsent(moderator,ignored -> new HashSet<>());
        if (ids.remove(report)) {
            if (ids.isEmpty()) saved.remove(moderator);
            return BookmarkChange.REMOVED;
        }
        if (ids.size()>=ReportRepository.BOOKMARK_LIMIT) return BookmarkChange.FULL;
        ids.add(report);
        return BookmarkChange.ADDED;
    }

    void forget(UUID moderator) { saved.remove(moderator); }
}
