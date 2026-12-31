package com.aminio.medicare.domain;

import com.aminio.medicare.model.DoseEvent;
import com.aminio.medicare.model.Enums.DoseStatus;

import java.util.ArrayList;
import java.util.List;

/**
 * Dose state machine — pure functions, no DB. Mirrors Main5 doses/state_machine.py.
 *
 * Actions TAKEN/FORGOTTEN/SKIPPED/CANCEL are allowed only from UPCOMING.
 * CORRECT is allowed from TAKEN/FORGOTTEN/SKIPPED. CANCELLED is terminal.
 * "Overdue" is a derived UI overlay, never a stored status.
 */
public final class DoseStateMachine {
    private DoseStateMachine() {}

    public enum DoseAction { TAKEN, FORGOTTEN, SKIPPED, CORRECT, CANCEL }

    public static List<DoseAction> allowedActions(DoseStatus status) {
        List<DoseAction> out = new ArrayList<>();
        switch (status) {
            case UPCOMING:
                out.add(DoseAction.TAKEN);
                out.add(DoseAction.FORGOTTEN);
                out.add(DoseAction.SKIPPED);
                out.add(DoseAction.CANCEL);
                break;
            case TAKEN:
            case FORGOTTEN:
            case SKIPPED:
                out.add(DoseAction.CORRECT);
                break;
            case CANCELLED:
            default:
                break;
        }
        return out;
    }

    public static boolean canPerform(DoseStatus status, DoseAction action) {
        return allowedActions(status).contains(action);
    }

    public static boolean canCorrectTo(DoseStatus target) {
        return target == DoseStatus.TAKEN || target == DoseStatus.FORGOTTEN
                || target == DoseStatus.SKIPPED;
    }

    /** Derived overlay: an UPCOMING dose whose scheduled_at is in the past. */
    public static boolean isOverdue(DoseEvent dose, long nowMillis) {
        return dose.status == DoseStatus.UPCOMING && dose.scheduledAt < nowMillis;
    }

    public static void validateMark(DoseStatus status, DoseAction action) {
        if (!canPerform(status, action)) {
            throw new AppException.Validation(
                    "Cannot perform '" + action.name().toLowerCase() + "' on a dose with status '"
                            + status.code + "'");
        }
    }

    public static void validateCorrection(DoseStatus current, DoseStatus target) {
        if (current == DoseStatus.CANCELLED) {
            throw new AppException.Validation("Cannot correct a cancelled dose");
        }
        if (current == DoseStatus.UPCOMING) {
            throw new AppException.Validation(
                    "Cannot correct an UPCOMING dose — use taken, forgotten or skipped instead");
        }
        if (!canCorrectTo(target)) {
            throw new AppException.Validation("Invalid correction target status: " + target.code);
        }
    }
}
