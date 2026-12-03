package com.example.ojtrack.modules;

import android.animation.ObjectAnimator;
import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.view.animation.OvershootInterpolator;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;

import com.example.ojtrack.R;
import com.example.ojtrack.utils.AnimUtils;

public class GoalDialog {

    public interface OnGoalSet {
        void onGoalSet(double hours);
    }

    public static void show(Context context, String heading, String message,
                            double current, String confirmLabel, OnGoalSet callback) {
        Dialog dialog = new Dialog(context);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(R.layout.dialog_goal);

        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            window.setDimAmount(0.6f);
            window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE
                    | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }

        View card = dialog.findViewById(R.id.goalCard);
        ImageView icon = dialog.findViewById(R.id.ivGoalIcon);
        TextView title = dialog.findViewById(R.id.tvGoalTitle);
        TextView msg = dialog.findViewById(R.id.tvGoalMessage);
        EditText input = dialog.findViewById(R.id.etGoalHours);
        TextView btnCancel = dialog.findViewById(R.id.btnGoalCancel);
        TextView btnConfirm = dialog.findViewById(R.id.btnGoalConfirm);

        title.setText(heading);
        msg.setText(message);
        btnConfirm.setText(confirmLabel);
        input.setText(current == Math.floor(current)
                ? String.valueOf((long) current) : String.valueOf(current));
        input.selectAll();
        input.requestFocus();

        AnimUtils.addPressEffect(btnCancel);
        AnimUtils.addPressEffect(btnConfirm);

        btnCancel.setOnClickListener(v -> dismissAnimated(dialog, card, null));
        btnConfirm.setOnClickListener(v -> {
            double value = parse(input.getText().toString());
            if (value <= 0 || value > 10000) {
                input.setError("Enter hours between 1 and 10,000");
                AnimUtils.shake(input);
                return;
            }
            dismissAnimated(dialog, card, () -> callback.onGoalSet(value));
        });

        card.setScaleX(0.75f);
        card.setScaleY(0.75f);
        card.setAlpha(0f);
        icon.setScaleX(0f);
        icon.setScaleY(0f);

        dialog.show();

        card.animate().scaleX(1f).scaleY(1f).alpha(1f)
                .setDuration(280)
                .setInterpolator(new OvershootInterpolator(1.2f))
                .start();

        icon.animate().scaleX(1f).scaleY(1f)
                .setStartDelay(150).setDuration(350)
                .setInterpolator(new OvershootInterpolator(3f))
                .withEndAction(() -> ObjectAnimator.ofFloat(
                                icon, View.ROTATION, 0f, -10f, 10f, -6f, 6f, 0f)
                        .setDuration(400).start())
                .start();
    }

    private static double parse(String raw) {
        try {
            return Double.parseDouble(raw.trim().replace(',', '.'));
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private static void dismissAnimated(Dialog dialog, View card, Runnable after) {
        card.animate().scaleX(0.85f).scaleY(0.85f).alpha(0f)
                .setDuration(140)
                .withEndAction(() -> {
                    dialog.dismiss();
                    if (after != null) after.run();
                })
                .start();
    }
}