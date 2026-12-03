package com.example.ojtrack.modules;

import android.app.Activity;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.Context;
import android.graphics.Color;
import android.text.Editable;
import android.text.TextWatcher;
import android.text.format.DateFormat;
import android.view.LayoutInflater;
import android.view.View;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import com.example.ojtrack.DatabaseHelpers.OjtDbHelper;
import com.example.ojtrack.R;
import com.example.ojtrack.models.OjtSessionModel;
import com.example.ojtrack.utils.AnimUtils;
import com.example.ojtrack.utils.DeleteNoteDialog;
import com.example.ojtrack.utils.OjtTimeUtils;
import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

public class EditSessionSheet {

    private interface OnPicked {
        void onPicked(long millis);
    }

    private static final SimpleDateFormat FIELD =
            new SimpleDateFormat("EEE, MMM d, yyyy \u00B7 h:mm a", Locale.getDefault());

    public static void show(Activity activity, OjtDbHelper db, OjtSessionModel session,
                            Runnable onChanged) {
        BottomSheetDialog dialog = new BottomSheetDialog(activity);
        View view = LayoutInflater.from(activity).inflate(R.layout.sheet_edit_session, null);
        dialog.setContentView(view);
        // Let our own rounded background show instead of the default sheet surface
        ((View) view.getParent()).setBackgroundColor(Color.TRANSPARENT);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }

        TextView fieldIn = view.findViewById(R.id.fieldIn);
        TextView fieldOut = view.findViewById(R.id.fieldOut);
        EditText etBreak = view.findViewById(R.id.etBreak);
        TextView tvTotal = view.findViewById(R.id.tvTotal);
        View btnDelete = view.findViewById(R.id.btnSheetDelete);
        View btnCancel = view.findViewById(R.id.btnSheetCancel);
        View btnSave = view.findViewById(R.id.btnSheetSave);

        final long[] inMs = {session.timeIn};
        final long[] outMs = {session.timeOut};
        etBreak.setText(String.valueOf(session.breakMs / 60000));

        Runnable refresh = () -> {
            fieldIn.setText(FIELD.format(new Date(inMs[0])));
            fieldOut.setText(FIELD.format(new Date(outMs[0])));
            long net = outMs[0] - inMs[0] - parseBreakMinutes(etBreak) * 60000L;
            tvTotal.setText(outMs[0] > inMs[0] && net > 0 ? OjtTimeUtils.duration(net) : "\u2014");
        };
        refresh.run();

        etBreak.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { refresh.run(); }
            @Override public void afterTextChanged(Editable s) { }
        });

        for (View v : new View[]{fieldIn, fieldOut, btnDelete, btnCancel, btnSave}) {
            AnimUtils.addPressEffect(v);
        }

        fieldIn.setOnClickListener(v -> pickDateTime(activity, inMs[0], ms -> {
            inMs[0] = ms;
            refresh.run();
        }));
        fieldOut.setOnClickListener(v -> pickDateTime(activity, outMs[0], ms -> {
            outMs[0] = ms;
            refresh.run();
        }));

        btnCancel.setOnClickListener(v -> dialog.dismiss());

        btnSave.setOnClickListener(v -> {
            long breakMs = parseBreakMinutes(etBreak) * 60000L;

            if (outMs[0] <= inMs[0]) {
                Toast.makeText(activity, "Time out must be after time in", Toast.LENGTH_SHORT).show();
                AnimUtils.shake(fieldOut);
                return;
            }
            if (breakMs > outMs[0] - inMs[0]) {
                Toast.makeText(activity, "Break is longer than the session", Toast.LENGTH_SHORT).show();
                AnimUtils.shake(etBreak);
                return;
            }

            db.updateSession(session.sessionId, inMs[0], outMs[0], breakMs);
            dialog.dismiss();
            onChanged.run();
        });

        btnDelete.setOnClickListener(v -> {
            AnimUtils.shake(btnDelete);
            DeleteNoteDialog.show(activity, "Delete this session?",
                    "This session (" + OjtTimeUtils.duration(session.netMs(session.timeOut))
                            + " rendered) will be permanently deleted. This can\u2019t be undone.",
                    () -> {
                        db.deleteSession(session.sessionId);
                        dialog.dismiss();
                        onChanged.run();
                    });
        });

        // Slide up, then the rows stagger in
        View[] rows = {
                view.findViewById(R.id.rowIn), view.findViewById(R.id.rowOut),
                view.findViewById(R.id.rowBreak), view.findViewById(R.id.cardTotal),
                view.findViewById(R.id.rowButtons)
        };
        dialog.setOnShowListener(d -> {
            dialog.getBehavior().setSkipCollapsed(true);
            dialog.getBehavior().setState(BottomSheetBehavior.STATE_EXPANDED);

            float shift = 16 * activity.getResources().getDisplayMetrics().density;
            for (int i = 0; i < rows.length; i++) {
                rows[i].setAlpha(0f);
                rows[i].setTranslationY(shift);
                rows[i].animate().alpha(1f).translationY(0f)
                        .setStartDelay(120 + i * 50L)
                        .setDuration(280)
                        .setInterpolator(new DecelerateInterpolator())
                        .start();
            }
        });

        dialog.show();
    }

    private static long parseBreakMinutes(EditText et) {
        try {
            return Long.parseLong(et.getText().toString().trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /** Date picker, then time picker. Future times are clamped to now. */
    private static void pickDateTime(Context ctx, long initial, OnPicked callback) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(initial);

        DatePickerDialog datePicker = new DatePickerDialog(ctx, (v, y, m, d) ->
                new TimePickerDialog(ctx, (tv, h, min) -> {
                    Calendar r = Calendar.getInstance();
                    r.set(y, m, d, h, min, 0);
                    r.set(Calendar.MILLISECOND, 0);

                    long now = System.currentTimeMillis();
                    if (r.getTimeInMillis() > now) {
                        Toast.makeText(ctx, "Can\u2019t be in the future", Toast.LENGTH_SHORT).show();
                    }
                    callback.onPicked(Math.min(r.getTimeInMillis(), now));
                }, c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE),
                        DateFormat.is24HourFormat(ctx)).show(),
                c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH));

        datePicker.getDatePicker().setMaxDate(System.currentTimeMillis());
        datePicker.show();
    }
}