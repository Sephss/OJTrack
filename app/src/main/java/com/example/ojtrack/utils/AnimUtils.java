package com.example.ojtrack.utils;

import android.animation.ObjectAnimator;
import android.annotation.SuppressLint;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;

public class AnimUtils {

    @SuppressLint("ClickableViewAccessibility")
    public static void addPressEffect(View view) {
        view.setOnTouchListener((v, event) -> {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    v.animate().scaleX(0.94f).scaleY(0.94f).setDuration(80).start();
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    v.animate().scaleX(1f).scaleY(1f).setDuration(150).start();
                    break;
            }
            return false; // clicks still work
        });
    }


    /** Card slowly "charges" down while held, springs back on release. */
    @SuppressLint("ClickableViewAccessibility")
    public static void addHoldEffect(View view, float pressedScale) {
        view.setOnTouchListener((v, event) -> {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    v.animate().scaleX(pressedScale).scaleY(pressedScale).alpha(0.88f)
                            .setDuration(ViewConfiguration.getLongPressTimeout())
                            .setInterpolator(new DecelerateInterpolator())
                            .start();
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    v.animate().scaleX(1f).scaleY(1f).alpha(1f)
                            .setDuration(250)
                            .setInterpolator(new OvershootInterpolator(2f))
                            .start();
                    break;
            }
            return false;
        });
    }

    public static void wiggle(View v) {
        ObjectAnimator.ofFloat(v, View.ROTATION, 0f, -2.5f, 2.5f, -2f, 2f, 0f)
                .setDuration(280)
                .start();
    }

    /** Quick bounce, used when a button changes meaning (Time In -> Time Out). */
    public static void pop(View v) {
        v.animate().cancel();
        v.setScaleX(0.85f);
        v.setScaleY(0.85f);
        v.animate().scaleX(1f).scaleY(1f)
                .setDuration(320)
                .setInterpolator(new OvershootInterpolator(3f))
                .start();
    }

    /** Horizontal shake for invalid input. */
    public static void shake(View v) {
        ObjectAnimator.ofFloat(v, View.TRANSLATION_X, 0f, -14f, 14f, -10f, 10f, -5f, 5f, 0f)
                .setDuration(380)
                .start();
    }
}