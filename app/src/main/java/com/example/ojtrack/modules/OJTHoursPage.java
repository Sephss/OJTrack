package com.example.ojtrack.modules;

import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.transition.AutoTransition;
import android.transition.Transition;
import android.transition.TransitionManager;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.AnimationUtils;
import android.view.animation.OvershootInterpolator;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.ojtrack.DatabaseHelpers.OjtDbHelper;
import com.example.ojtrack.R;
import com.example.ojtrack.adapters.OjtSessionAdapter;
import com.example.ojtrack.models.OjtGoalModel;
import com.example.ojtrack.models.OjtSessionModel;
import com.example.ojtrack.utils.AnimUtils;
import com.example.ojtrack.utils.OjtTimeUtils;
import com.google.android.material.progressindicator.CircularProgressIndicator;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class OJTHoursPage extends AppCompatActivity
        implements OjtSessionAdapter.OnSessionClickListener {

    private static final int RECENT_LIMIT = 5;
    private static final int PROGRESS_MAX = 10000;
    private static final int COLOR_WORKING = 0xFF30A46C;
    private static final int COLOR_BREAK = 0xFFF5A524;

    private enum State { IDLE, WORKING, ON_BREAK, REACHED }

    // views
    private ImageView homePage, journalBtn, notePage, btnEditGoal, ivSuccess;
    private TextView tvClock, tvDate, tvPercent, tvRequired, tvRendered, tvLeft;
    private TextView tvStatus, tvStatusSub, tvTimer, tvTimerSub, tvSuccessSub;
    private TextView tvHistoryToggle, tvEmpty;
    private Button btnTimeIn, btnBreak, btnNewGoal;
    private View trackerCard, successCard, activePanel, viewDot, ringWrapper;
    private ViewGroup contentLayout;
    private CircularProgressIndicator hoursRing;
    private RecyclerView rvSessions;

    // data
    private OjtDbHelper db;
    private OjtSessionAdapter adapter;
    private OjtGoalModel goal;
    private OjtSessionModel active;        // running session, null if not timed in
    private long finishedNetMs = 0;        // worked time of finished sessions for this goal
    private boolean showAll = false;

    // render bookkeeping
    private State currentState = null;
    private int shownPercent = 0;
    private int lastProgress = -1;
    private ObjectAnimator pulse;
    private ValueAnimator percentAnimator;

    private final SimpleDateFormat clockFmt = new SimpleDateFormat("h:mm:ss a", Locale.getDefault());
    private final SimpleDateFormat dateFmt = new SimpleDateFormat("EEE, MMM d", Locale.getDefault());
    private final SimpleDateFormat timeFmt = new SimpleDateFormat("h:mm a", Locale.getDefault());

    // Ticks once per second, aligned to the real second so the clock never drifts
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            tick();
            handler.postDelayed(this, 1000 - (System.currentTimeMillis() % 1000));
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_ojthours_page);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        bindViews();

        db = new OjtDbHelper(this);

        adapter = new OjtSessionAdapter(this);
        rvSessions.setLayoutManager(new LinearLayoutManager(this));
        rvSessions.setAdapter(adapter);
        rvSessions.setLayoutAnimation(
                AnimationUtils.loadLayoutAnimation(this, R.anim.layout_fall_down));

        setupClicks();
        setupNavigation();
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Everything is recomputed from the saved timestamps, so reopening the app
        // (even hours later) shows the correct running time right away.
        loadState();
        handler.post(ticker);
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(ticker);
        stopPulse();
        if (percentAnimator != null) percentAnimator.cancel();
    }

    private void bindViews() {
        homePage = findViewById(R.id.homePage);
        journalBtn = findViewById(R.id.journalBtn);
        notePage = findViewById(R.id.notesBtn);
        btnEditGoal = findViewById(R.id.btnEditGoal);
        ivSuccess = findViewById(R.id.ivSuccess);
        tvClock = findViewById(R.id.tvClock);
        tvDate = findViewById(R.id.tvDate);
        tvPercent = findViewById(R.id.tvPercent);
        tvRequired = findViewById(R.id.tvRequired);
        tvRendered = findViewById(R.id.tvRendered);
        tvLeft = findViewById(R.id.tvLeft);
        tvStatus = findViewById(R.id.tvStatus);
        tvStatusSub = findViewById(R.id.tvStatusSub);
        tvTimer = findViewById(R.id.tvTimer);
        tvTimerSub = findViewById(R.id.tvTimerSub);
        tvSuccessSub = findViewById(R.id.tvSuccessSub);
        tvHistoryToggle = findViewById(R.id.tvHistoryToggle);
        tvEmpty = findViewById(R.id.tvEmpty);
        btnTimeIn = findViewById(R.id.btnTimeIn);
        btnBreak = findViewById(R.id.btnBreak);
        btnNewGoal = findViewById(R.id.btnNewGoal);
        trackerCard = findViewById(R.id.trackerCard);
        successCard = findViewById(R.id.successCard);
        activePanel = findViewById(R.id.activePanel);
        viewDot = findViewById(R.id.viewDot);
        ringWrapper = findViewById(R.id.ringWrapper);
        contentLayout = findViewById(R.id.contentLayout);
        hoursRing = findViewById(R.id.hoursRing);
        rvSessions = findViewById(R.id.rvSessions);
    }

    private void setupClicks() {
        AnimUtils.addPressEffect(btnTimeIn);
        AnimUtils.addPressEffect(btnBreak);
        AnimUtils.addPressEffect(btnNewGoal);
        AnimUtils.addPressEffect(btnEditGoal);
        AnimUtils.addPressEffect(tvHistoryToggle);

        btnTimeIn.setOnClickListener(v -> {
            if (active == null) doTimeIn();
            else doTimeOut();
        });

        btnBreak.setOnClickListener(v -> doBreakToggle());

        btnEditGoal.setOnClickListener(v -> {
            AnimUtils.wiggle(btnEditGoal);
            GoalDialog.show(this, "Edit target hours",
                    "How many hours do you need to render?",
                    goal.targetHours, "Save", hours -> {
                        db.updateTarget(goal.goalId, hours);
                        goal.targetHours = hours;
                        renderTracker(true);
                        renderSummary(true);
                    });
        });

        btnNewGoal.setOnClickListener(v ->
                GoalDialog.show(this, "Start a new goal",
                        "Your finished hours stay saved in your history. Set the target for your next goal.",
                        goal.targetHours, "Start", hours -> {
                            db.startNewGoal(goal.goalId, hours);
                            goal = db.getActiveGoal();
                            finishedNetMs = db.getFinishedNetMs(goal.goalId);
                            lastProgress = -1;
                            renderTracker(true);
                            renderSummary(true);
                        }));

        tvHistoryToggle.setOnClickListener(v -> {
            showAll = !showAll;
            TransitionManager.beginDelayedTransition(contentLayout, contentTransition());
            reloadList(true);
        });
    }

    private void setupNavigation() {
        homePage.setOnClickListener(g -> {
            startActivity(new Intent(this, HomePage.class));
            overridePendingTransition(0, 0);
            finish();
        });
        journalBtn.setOnClickListener(g -> {
            startActivity(new Intent(this, JournalPage.class));
            overridePendingTransition(0, 0);
            finish();
        });
        notePage.setOnClickListener(d -> {
            startActivity(new Intent(this, NotesPage.class));
            overridePendingTransition(0, 0);
            finish();
        });
    }

    // ----------------------------------------------------------------- loading

    private void loadState() {
        goal = db.getActiveGoal();
        active = db.getActiveSession();
        finishedNetMs = db.getFinishedNetMs(goal.goalId);
        lastProgress = -1;

        reloadList(true);
        renderTracker(false);
        renderSummary(true);
        tick();
    }

    private void reloadList(boolean animate) {
        List<OjtSessionModel> list = db.getFinishedSessions(showAll ? 0 : RECENT_LIMIT);
        boolean canExpand = db.countFinished() > RECENT_LIMIT;
        if (!canExpand) showAll = false;

        adapter.setSessions(list);
        tvEmpty.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
        tvHistoryToggle.setVisibility(canExpand ? View.VISIBLE : View.GONE);
        tvHistoryToggle.setText(showAll ? "Show less" : "View history");

        if (animate) rvSessions.scheduleLayoutAnimation();
    }

    // ----------------------------------------------------------------- actions

    private void doTimeIn() {
        long id = db.timeIn(goal.goalId, System.currentTimeMillis());
        if (id == -1) {
            Toast.makeText(this, "You\u2019re already timed in", Toast.LENGTH_SHORT).show();
        }
        active = db.getActiveSession();
        AnimUtils.pop(btnTimeIn);
        renderTracker(true);
        renderSummary(false);
        tick();
    }

    private void doTimeOut() {
        // Time out while on break ends the break first, then deducts it
        db.timeOut(active.sessionId, System.currentTimeMillis());
        active = null;
        finishedNetMs = db.getFinishedNetMs(goal.goalId);

        AnimUtils.pop(btnTimeIn);
        renderTracker(true);
        reloadList(true);
        renderSummary(true);
        tick();
    }

    private void doBreakToggle() {
        if (active == null) return;
        long now = System.currentTimeMillis();

        if (active.isOnBreak()) db.endBreak(active.sessionId, now);
        else db.startBreak(active.sessionId, now);

        active = db.getActiveSession();
        AnimUtils.pop(btnBreak);
        renderTracker(true);
        tick();
    }

    @Override
    public void onSessionClick(OjtSessionModel session) {
        EditSessionSheet.show(this, db, session, () -> {
            finishedNetMs = db.getFinishedNetMs(goal.goalId);
            renderTracker(true);
            reloadList(true);
            renderSummary(true);
        });
    }

    // --------------------------------------------------------------- rendering

    private long targetMs() {
        return (long) (goal.targetHours * 3600000d);
    }

    private State computeState() {
        if (active != null) return active.isOnBreak() ? State.ON_BREAK : State.WORKING;
        return finishedNetMs >= targetMs() ? State.REACHED : State.IDLE;
    }

    /** Applies the card for the current state. Animates only when the state changes. */
    private void renderTracker(boolean animate) {
        State state = computeState();
        boolean changed = state != currentState;

        if (changed && animate && currentState != null) {
            TransitionManager.beginDelayedTransition(contentLayout, contentTransition());
        }

        switch (state) {
            case IDLE:
                showTracker();
                activePanel.setVisibility(View.GONE);
                viewDot.setVisibility(View.GONE);
                stopPulse();
                tvStatus.setText("Not timed in");
                tvStatusSub.setText("Ready when you are");
                btnTimeIn.setText("Time In");
                btnTimeIn.setBackgroundResource(R.drawable.timein_btn_bg);
                break;

            case WORKING:
                showTracker();
                activePanel.setVisibility(View.VISIBLE);
                viewDot.setVisibility(View.VISIBLE);
                viewDot.setBackgroundTintList(ColorStateList.valueOf(COLOR_WORKING));
                startPulse(900);
                tvStatus.setText("Timed in");
                tvStatusSub.setText("Since " + timeFmt.format(new Date(active.timeIn)));
                btnTimeIn.setText("Time Out");
                btnTimeIn.setBackgroundResource(R.drawable.bg_btn_timeout);
                btnBreak.setText("Start Break");
                btnBreak.setBackgroundResource(R.drawable.bg_btn_break_start);
                btnBreak.setTextColor(ContextCompat.getColor(this, R.color.darktext));
                break;

            case ON_BREAK:
                showTracker();
                activePanel.setVisibility(View.VISIBLE);
                viewDot.setVisibility(View.VISIBLE);
                viewDot.setBackgroundTintList(ColorStateList.valueOf(COLOR_BREAK));
                startPulse(1500);
                tvStatus.setText("On break");
                tvStatusSub.setText("Since " + timeFmt.format(new Date(active.breakStart))
                        + " \u00B7 hours paused");
                btnTimeIn.setText("Time Out");
                btnTimeIn.setBackgroundResource(R.drawable.bg_btn_timeout);
                btnBreak.setText("End Break");
                btnBreak.setBackgroundResource(R.drawable.bg_btn_break_end);
                btnBreak.setTextColor(0xFFFFFFFF);
                break;

            case REACHED:
                stopPulse();
                trackerCard.setVisibility(View.GONE);
                successCard.setVisibility(View.VISIBLE);
                successCard.setScaleX(1f);
                successCard.setScaleY(1f);
                ivSuccess.setScaleX(1f);
                ivSuccess.setScaleY(1f);
                tvSuccessSub.setText("You rendered "
                        + OjtTimeUtils.hours(finishedNetMs / 3600000d) + " of "
                        + OjtTimeUtils.hours(goal.targetHours) + ".\nSet a new target to keep going.");
                if (changed && animate && currentState != null) celebrate();
                break;
        }

        currentState = state;
    }

    private void showTracker() {
        trackerCard.setVisibility(View.VISIBLE);
        successCard.setVisibility(View.GONE);
    }

    /** Ring percent + Required / Rendered / Left. Includes the running session live. */
    private void renderSummary(boolean animate) {
        long now = System.currentTimeMillis();
        long renderedMs = finishedNetMs + (active != null ? active.netMs(now) : 0);

        double targetH = goal.targetHours;
        double renderedH = renderedMs / 3600000d;
        double leftH = Math.max(0, targetH - renderedH);

        tvRequired.setText(OjtTimeUtils.hours(targetH));
        tvRendered.setText(OjtTimeUtils.hours(renderedH));
        tvLeft.setText(OjtTimeUtils.hours(leftH));

        double ratio = Math.min(1d, renderedH / targetH);
        int progress = (int) (ratio * PROGRESS_MAX);
        int percent = (int) Math.floor(ratio * 100);

        if (animate) {
            hoursRing.setProgressCompat(progress, true);
            animatePercent(percent);
            lastProgress = progress;
        } else if (progress != lastProgress) {
            hoursRing.setProgressCompat(progress, false);
            if (percentAnimator == null || !percentAnimator.isRunning()) {
                tvPercent.setText(percent + "%");
                shownPercent = percent;
            }
            lastProgress = progress;
        }
    }

    private void animatePercent(int to) {
        if (percentAnimator != null) percentAnimator.cancel();
        percentAnimator = ValueAnimator.ofInt(shownPercent, to);
        percentAnimator.setDuration(650);
        percentAnimator.addUpdateListener(a -> {
            shownPercent = (int) a.getAnimatedValue();
            tvPercent.setText(shownPercent + "%");
        });
        percentAnimator.start();
    }

    /** Runs every second: clock, date, running timer and live totals. */
    private void tick() {
        long now = System.currentTimeMillis();
        Date date = new Date(now);
        tvClock.setText(clockFmt.format(date));
        tvDate.setText(dateFmt.format(date));

        if (active != null) {
            tvTimer.setText(OjtTimeUtils.clock(active.netMs(now)));

            if (active.isOnBreak()) {
                tvTimerSub.setText("Break running \u00B7 "
                        + OjtTimeUtils.clock(now - active.breakStart));
            } else {
                tvTimerSub.setText("Break total \u00B7 "
                        + OjtTimeUtils.duration(active.totalBreakMs(now)));
            }
            renderSummary(false);
        }
    }

    // --------------------------------------------------------------- animation

    private Transition contentTransition() {
        AutoTransition t = new AutoTransition();
        t.setDuration(260);
        t.excludeChildren(rvSessions, true); // the list has its own fall-in animation
        return t;
    }

    private void startPulse(long duration) {
        stopPulse();
        pulse = ObjectAnimator.ofFloat(viewDot, View.ALPHA, 1f, 0.25f);
        pulse.setDuration(duration);
        pulse.setRepeatMode(ValueAnimator.REVERSE);
        pulse.setRepeatCount(ValueAnimator.INFINITE);
        pulse.start();
    }

    private void stopPulse() {
        if (pulse != null) {
            pulse.cancel();
            pulse = null;
        }
        viewDot.setAlpha(1f);
    }

    private void celebrate() {
        successCard.setScaleX(0.85f);
        successCard.setScaleY(0.85f);
        successCard.animate().scaleX(1f).scaleY(1f)
                .setDuration(380)
                .setInterpolator(new OvershootInterpolator(1.6f))
                .start();

        ivSuccess.setScaleX(0f);
        ivSuccess.setScaleY(0f);
        ivSuccess.animate().scaleX(1f).scaleY(1f)
                .setStartDelay(200)
                .setDuration(450)
                .setInterpolator(new OvershootInterpolator(3f))
                .withEndAction(() -> ObjectAnimator.ofFloat(
                                ivSuccess, View.ROTATION, 0f, -12f, 12f, -7f, 7f, 0f)
                        .setDuration(450).start())
                .start();

        // Progress ring gives a little bounce too
        ringWrapper.animate().scaleX(1.04f).scaleY(1.04f).setDuration(160)
                .withEndAction(() -> ringWrapper.animate().scaleX(1f).scaleY(1f)
                        .setDuration(260)
                        .setInterpolator(new OvershootInterpolator(2f))
                        .start())
                .start();
    }
}