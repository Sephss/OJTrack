package com.example.ojtrack.modules;

import android.annotation.SuppressLint;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.SystemBarStyle;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.ojtrack.R;
import com.example.ojtrack.utils.AnimUtils;
import com.example.ojtrack.utils.ImageStorage;
import com.squareup.picasso.Callback;
import com.squareup.picasso.Picasso;

import java.io.File;

public class ImageViewerPage extends AppCompatActivity {

    private static final String TRANSITION_IMAGE = "journal_image";
    private static final float MAX_SCALE = 5f;

    private ImageView ivFull;
    private float scale = 1f, tx = 0f, ty = 0f;

    @SuppressLint("ClickableViewAccessibility")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // Black background, so keep the system bar icons light
        EdgeToEdge.enable(this,
                SystemBarStyle.dark(Color.TRANSPARENT),
                SystemBarStyle.dark(Color.TRANSPARENT));
        setContentView(R.layout.activity_image_viewer_page);

        View btnClose = findViewById(R.id.btnClose);
        ivFull = findViewById(R.id.ivFull);

        // Keep the close button below the status bar
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) btnClose.getLayoutParams();
            lp.topMargin = bars.top + dp(12);
            lp.rightMargin = bars.right + dp(16);
            btnClose.setLayoutParams(lp);
            return insets;
        });

        AnimUtils.addPressEffect(btnClose);
        btnClose.setOnClickListener(v -> finishAfterTransition());

        String path = getIntent().getStringExtra("image_path");
        if (!ImageStorage.exists(path)) {
            Toast.makeText(this, "Image unavailable", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        // Shared-element transition: wait until the image is loaded, then start
        ivFull.setTransitionName(TRANSITION_IMAGE);
        supportPostponeEnterTransition();

        Picasso.get()
                .load(new File(path))
                .noFade()
                .into(ivFull, new Callback() {
                    @Override
                    public void onSuccess() {
                        supportStartPostponedEnterTransition();
                    }

                    @Override
                    public void onError(Exception e) {
                        supportStartPostponedEnterTransition();
                    }
                });

        setupZoom();
    }

    // ----------------------------------------------------------- zoom & pan

    @SuppressLint("ClickableViewAccessibility")
    private void setupZoom() {
        ScaleGestureDetector scaleDetector = new ScaleGestureDetector(this,
                new ScaleGestureDetector.SimpleOnScaleGestureListener() {
                    @Override
                    public boolean onScale(ScaleGestureDetector detector) {
                        scale = Math.max(1f, Math.min(MAX_SCALE, scale * detector.getScaleFactor()));
                        clampTranslation();
                        applyTransform();
                        return true;
                    }
                });

        GestureDetector gestureDetector = new GestureDetector(this,
                new GestureDetector.SimpleOnGestureListener() {
                    @Override
                    public boolean onDown(MotionEvent e) {
                        return true;
                    }

                    @Override
                    public boolean onDoubleTap(MotionEvent e) {
                        float target = scale > 1f ? 1f : 2.5f;
                        scale = target;
                        tx = 0f;
                        ty = 0f;
                        ivFull.animate()
                                .scaleX(target).scaleY(target)
                                .translationX(0f).translationY(0f)
                                .setDuration(220)
                                .start();
                        return true;
                    }

                    @Override
                    public boolean onScroll(MotionEvent e1, MotionEvent e2,
                                            float dx, float dy) {
                        if (scale > 1f && !scaleDetector.isInProgress()) {
                            tx -= dx;
                            ty -= dy;
                            clampTranslation();
                            applyTransform();
                        }
                        return true;
                    }
                });

        ivFull.setOnTouchListener((v, event) -> {
            scaleDetector.onTouchEvent(event);
            gestureDetector.onTouchEvent(event);
            return true;
        });
    }

    private void clampTranslation() {
        float maxX = ivFull.getWidth() * (scale - 1f) / 2f;
        float maxY = ivFull.getHeight() * (scale - 1f) / 2f;
        tx = Math.max(-maxX, Math.min(maxX, tx));
        ty = Math.max(-maxY, Math.min(maxY, ty));
    }

    private void applyTransform() {
        ivFull.setScaleX(scale);
        ivFull.setScaleY(scale);
        ivFull.setTranslationX(tx);
        ivFull.setTranslationY(ty);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}