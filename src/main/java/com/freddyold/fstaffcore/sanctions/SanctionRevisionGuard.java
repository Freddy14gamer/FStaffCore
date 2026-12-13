package com.freddyold.fstaffcore.sanctions;

import java.util.HashMap;
import java.util.Map;

/** Detecta cambios mientras se consulta la base, sin guardar un cache permanente. */
public final class SanctionRevisionGuard {
    private static final class State { long revision; int viewers; }
    private final Map<String, State> states = new HashMap<>();

    public Watch watch(String key) {
        State state = states.computeIfAbsent(key, ignored -> new State());
        state.viewers++;
        return new Watch(key, state);
    }

    public void changed(String key) {
        State state = states.get(key);
        if (state != null) state.revision++;
    }

    public final class Watch implements AutoCloseable {
        private final String key;
        private final State state;
        private long expected;
        private boolean closed;
        private Watch(String key, State state) { this.key = key; this.state = state; expected = state.revision; }
        public boolean unchanged() { return !closed && expected == state.revision; }
        public void checkpoint() { expected = state.revision; }
        @Override public void close() {
            if (!closed) { closed = true; if (--state.viewers == 0) states.remove(key, state); }
        }
    }
}
