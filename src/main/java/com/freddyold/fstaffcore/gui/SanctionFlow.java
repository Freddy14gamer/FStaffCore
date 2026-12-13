package com.freddyold.fstaffcore.gui;

import com.freddyold.fstaffcore.sanctions.PendingSanction;
import com.freddyold.fstaffcore.sanctions.SanctionType;

import java.util.List;
import java.util.Objects;
import java.util.UUID;
import com.freddyold.fstaffcore.gui.SanctionGUIHolder.Stage;
import static com.freddyold.fstaffcore.gui.SanctionGUIHolder.Stage.*;

/** Reglas del asistente que no dependen de una conexión a Paper. */
final class SanctionFlow {
    static final int CONTINUE = 40;
    // Un segundo clic sobre «Revisar» no puede confirmar la operación.
    static final int SUBMIT = 42;
    private static final List<Stage> STANDARD = List.of(TYPE, DURATION, REASON, ANNOUNCE, CONFIRM);
    private static final List<Stage> KICK = List.of(TYPE, REASON, ANNOUNCE, CONFIRM);

    private SanctionFlow() {}

    static List<Stage> steps(PendingSanction draft) {
        return draft.type() == SanctionType.KICK ? KICK : STANDARD;
    }

    static int slot(Stage stage) {
        return switch (stage) {
            case TYPE -> 1;
            case DURATION -> 2;
            case REASON -> 3;
            case ANNOUNCE -> 5;
            case CONFIRM -> 6;
        };
    }

    static void type(PendingSanction draft, SanctionType type, String address) {
        if (type != draft.type() || !Objects.equals(address, draft.ipAddress())) {
            // Una expulsión nunca hereda la duración ni el anuncio de un ban previo.
            draft.duration(null, 0);
            draft.permanent(false);
            draft.announce(false);
            draft.reason(null, null);
        }
        draft.type(type);
        draft.ipAddress(address);
    }

    static boolean validReason(Object internal, Object visible) {
        return internal instanceof String detail && !detail.isBlank() && detail.length() <= 256
                && visible instanceof String announcement && !announcement.isBlank() && announcement.length() <= 256;
    }

    /** La confirmación no debe autorizar un borrador distinto al que se mostró. */
    record Review(UUID target, SanctionType type, String address, boolean permanent,
                  long durationMillis, String durationLabel, String detail, String publicReason,
                  boolean announce, boolean needsApproval) {
        static Review of(PendingSanction draft, boolean needsApproval) {
            return new Review(draft.targetUuid(), draft.type(), draft.ipAddress(), draft.permanent(),
                    draft.durationMillis(), draft.durationLabel(), draft.reasonInternal(),
                    draft.reasonPublic(), draft.announce(), needsApproval);
        }
    }
}
