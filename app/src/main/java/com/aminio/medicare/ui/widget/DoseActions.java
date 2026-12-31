package com.aminio.medicare.ui.widget;

import android.content.Context;
import android.text.InputType;
import android.widget.EditText;
import android.widget.FrameLayout;

import androidx.appcompat.app.AlertDialog;

import com.aminio.medicare.MedicareApp;
import com.aminio.medicare.R;
import com.aminio.medicare.data.DoseRepository;
import com.aminio.medicare.domain.AppException;
import com.aminio.medicare.model.DoseEvent;
import com.aminio.medicare.model.Enums.DoseStatus;
import com.aminio.medicare.model.User;

import java.math.BigDecimal;

/**
 * Shared dose action flows: mark taken (with constraint handling), skip, forget,
 * correct, and record an extra dose. Surfaces constraint conflicts as a confirm
 * dialog so the user can override deliberately (logged) or cancel.
 */
public final class DoseActions {
    private DoseActions() {}

    public interface Done { void onChanged(); }

    public static void taken(Context ctx, User user, DoseEvent dose, Done done) {
        DoseRepository repo = MedicareApp.get().services().doses();
        try {
            repo.markTaken(user, dose.id, null, null, null, false);
            toast(ctx, "Dose recorded as taken");
            done.onChanged();
        } catch (AppException.Conflict e) {
            confirmOverride(ctx, e.getMessage(), () -> {
                try {
                    repo.markTaken(user, dose.id, null, null, null, true);
                    toast(ctx, "Recorded (override logged)");
                    done.onChanged();
                } catch (RuntimeException ex2) { toast(ctx, ex2.getMessage()); }
            }, done);
        } catch (RuntimeException e) {
            toast(ctx, e.getMessage());
        }
    }

    public static void skip(Context ctx, User user, DoseEvent dose, Done done) {
        promptText(ctx, "Skip reason (optional)", false, reason -> {
            try {
                MedicareApp.get().services().doses().markSkipped(user, dose.id, reason, null);
                toast(ctx, "Dose skipped");
                done.onChanged();
            } catch (RuntimeException e) { toast(ctx, e.getMessage()); }
        });
    }

    public static void forget(Context ctx, User user, DoseEvent dose, Done done) {
        try {
            MedicareApp.get().services().doses().markForgotten(user, dose.id, null);
            toast(ctx, "Marked as forgotten");
            done.onChanged();
        } catch (RuntimeException e) { toast(ctx, e.getMessage()); }
    }

    public static void cancel(Context ctx, User user, DoseEvent dose, Done done) {
        try {
            MedicareApp.get().services().doses().cancel(user, dose.id);
            toast(ctx, "Dose cancelled");
            done.onChanged();
        } catch (RuntimeException e) { toast(ctx, e.getMessage()); }
    }

    public static void correct(Context ctx, User user, DoseEvent dose, Done done) {
        String[] options = {"Mark as Taken", "Mark as Forgotten", "Mark as Skipped"};
        new AlertDialog.Builder(ctx)
                .setTitle("Correct this dose")
                .setItems(options, (d, which) -> {
                    DoseStatus target = which == 0 ? DoseStatus.TAKEN
                            : which == 1 ? DoseStatus.FORGOTTEN : DoseStatus.SKIPPED;
                    DoseRepository repo = MedicareApp.get().services().doses();
                    try {
                        repo.correct(user, dose.id, target, null, null, null, null, false);
                        toast(ctx, "Dose corrected");
                        done.onChanged();
                    } catch (AppException.Conflict e) {
                        confirmOverride(ctx, e.getMessage(), () -> {
                            try {
                                repo.correct(user, dose.id, target, null, null, null, null, true);
                                toast(ctx, "Corrected (override logged)");
                                done.onChanged();
                            } catch (RuntimeException ex2) { toast(ctx, ex2.getMessage()); }
                        }, done);
                    } catch (RuntimeException e) { toast(ctx, e.getMessage()); }
                })
                .setNegativeButton(R.string.action_cancel, null)
                .show();
    }

    public static void recordExtra(Context ctx, User user, long medicineId, String medName, Done done) {
        promptText(ctx, "Quantity for " + medName + " (leave blank for default)", true, text -> {
            BigDecimal qty = null;
            if (text != null && !text.trim().isEmpty()) {
                try { qty = new BigDecimal(text.trim()); }
                catch (NumberFormatException e) { toast(ctx, "Quantity must be a number"); return; }
            }
            DoseRepository repo = MedicareApp.get().services().doses();
            final BigDecimal finalQty = qty;
            try {
                repo.recordManual(user, medicineId, finalQty, null, null, null, false);
                toast(ctx, "Extra dose recorded");
                done.onChanged();
            } catch (AppException.Conflict e) {
                confirmOverride(ctx, e.getMessage(), () -> {
                    try {
                        repo.recordManual(user, medicineId, finalQty, null, null, null, true);
                        toast(ctx, "Recorded (override logged)");
                        done.onChanged();
                    } catch (RuntimeException ex2) { toast(ctx, ex2.getMessage()); }
                }, done);
            } catch (RuntimeException e) { toast(ctx, e.getMessage()); }
        });
    }

    private static void confirmOverride(Context ctx, String message, Runnable onConfirm, Done done) {
        new AlertDialog.Builder(ctx)
                .setTitle("Safety limit")
                .setMessage(message + "\n\nMedicare is not a medical adviser. Override and record anyway?")
                .setPositiveButton("Record anyway", (d, w) -> onConfirm.run())
                .setNegativeButton(R.string.action_cancel, null)
                .show();
    }

    private interface TextCb { void onText(String text); }

    private static void promptText(Context ctx, String hint, boolean numeric, TextCb cb) {
        EditText input = new EditText(ctx);
        input.setHint(hint);
        if (numeric) input.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        FrameLayout wrap = new FrameLayout(ctx);
        int pad = (int) (20 * ctx.getResources().getDisplayMetrics().density);
        wrap.setPadding(pad, pad, pad, 0);
        wrap.addView(input);
        new AlertDialog.Builder(ctx)
                .setTitle(hint)
                .setView(wrap)
                .setPositiveButton(android.R.string.ok, (d, w) ->
                        cb.onText(input.getText() == null ? "" : input.getText().toString()))
                .setNegativeButton(R.string.action_cancel, null)
                .show();
    }

    private static void toast(Context ctx, String msg) {
        android.widget.Toast.makeText(ctx, msg == null ? "Done" : msg,
                android.widget.Toast.LENGTH_SHORT).show();
    }
}
