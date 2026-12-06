package com.example.ojtrack.modules;

import android.animation.ValueAnimator;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.ojtrack.DatabaseHelpers.JournalDbHelper;
import com.example.ojtrack.DatabaseHelpers.NotesDbHelper;
import com.example.ojtrack.DatabaseHelpers.OjtDbHelper;
import com.example.ojtrack.R;
import com.example.ojtrack.models.JournalModel;
import com.example.ojtrack.models.OjtGoalModel;
import com.example.ojtrack.models.OjtSessionModel;
import com.example.ojtrack.utils.AnimUtils;
import com.example.ojtrack.utils.Greetings;
import com.example.ojtrack.utils.OjtTimeUtils;
import com.google.android.material.progressindicator.CircularProgressIndicator;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

public class HomePage extends AppCompatActivity {

    private static final TimeZone PH = TimeZone.getTimeZone("Asia/Manila");
    private static final long DAY_MS = 86_400_000L;
    private static final long MIN_WORKED_MS = 60_000L;   // a day counts once it has 1+ minute
    private static final int PROGRESS_MAX = 10000;
    private static final int[] JOURNAL_CARD_BGS = {
            R.drawable.journal_bg, R.drawable.note_bg, R.drawable.pink_bg
    };

    // views
    private ImageView notesBtn, ojtBtn, journalBtn;
    private TextView tvDate, tvGreeting, tvOjtLabel, tvOjtPercent, tvOjtRendered, tvOjtRemaining;
    private TextView tvTileTime, tvSeeAll, tvWeekTotal;
    private TextView tvStatStreak, tvStatAvg, tvStatJournals, tvStatNotes;
    private TextView tvProjectionDate, tvProjectionSub;
    private View progressCard, tileJournal, tileNote, tileTime, quickTiles;
    private LinearLayout weekBars, journalSnapshot;
    private CircularProgressIndicator hoursRing;

    // data
    private OjtDbHelper ojtDb;
    private JournalDbHelper journalDb;
    private NotesDbHelper notesDb;
    private OjtGoalModel goal;
    private OjtSessionModel active;
    private long finishedNetMs = 0;

    // render bookkeeping
    private int lastProgress = -1;
    private ValueAnimator percentAnim;
    private final List<ValueAnimator> animators = new ArrayList<>();

    private final SimpleDateFormat dateFmt = phFormat("EEEE, MMMM d");
    private final SimpleDateFormat letterFmt = phFormat("EEEEE");
    private final SimpleDateFormat shortDateFmt = phFormat("MMM d");
    private final SimpleDateFormat fullDateFmt = phFormat("MMM d, yyyy");
    private final SimpleDateFormat dbDateFmt = phFormat("yyyy-MM-dd");
    private final SimpleDateFormat dbTimeFmt = phFormat("HH:mm:ss");
    private final SimpleDateFormat timeFmt = phFormat("h:mm a");

    // Ticks once per second, aligned to the real second
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            tick();
            handler.postDelayed(this, 1000 - (System.currentTimeMillis() % 1000));
        }
    };

    private static SimpleDateFormat phFormat(String pattern) {
        SimpleDateFormat f = new SimpleDateFormat(pattern, Locale.getDefault());
        f.setTimeZone(PH);
        return f;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_home_page);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        bindViews();

        ojtDb = new OjtDbHelper(this);
        journalDb = new JournalDbHelper(this);
        notesDb = new NotesDbHelper(this);

        tvGreeting.setText(Greetings.random());

        setupClicks();
        staggerIn(progressCard, quickTiles);
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateDate();
        loadAll(true);
        handler.post(ticker);
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(ticker);
        for (ValueAnimator a : animators) a.cancel();
        animators.clear();
    }

    private void bindViews() {
        notesBtn = findViewById(R.id.notesBtn);
        journalBtn = findViewById(R.id.journalBtn);
        ojtBtn = findViewById(R.id.ojtBtn);
        tvDate = findViewById(R.id.currentDate);
        tvGreeting = findViewById(R.id.welcomeGreeting);
        tvOjtLabel = findViewById(R.id.tvOjtLabel);
        tvOjtPercent = findViewById(R.id.tvOjtPercent);
        tvOjtRendered = findViewById(R.id.tvOjtRendered);
        tvOjtRemaining = findViewById(R.id.tvOjtRemaining);
        tvTileTime = findViewById(R.id.tvTileTime);
        tvSeeAll = findViewById(R.id.tvSeeAll);
        tvWeekTotal = findViewById(R.id.tvWeekTotal);
        tvStatStreak = findViewById(R.id.tvStatStreak);
        tvStatAvg = findViewById(R.id.tvStatAvg);
        tvStatJournals = findViewById(R.id.tvStatJournals);
        tvStatNotes = findViewById(R.id.tvStatNotes);
        tvProjectionDate = findViewById(R.id.tvProjectionDate);
        tvProjectionSub = findViewById(R.id.tvProjectionSub);
        progressCard = findViewById(R.id.progressTimeCard);
        quickTiles = findViewById(R.id.linearLayout4);
        tileJournal = findViewById(R.id.tileJournal);
        tileNote = findViewById(R.id.tileNote);
        tileTime = findViewById(R.id.tileTime);
        weekBars = findViewById(R.id.weekBars);
        journalSnapshot = findViewById(R.id.journalSnaphot);
        hoursRing = findViewById(R.id.hoursRing);
    }

    private void setupClicks() {
        AnimUtils.addPressEffect(progressCard);
        AnimUtils.addPressEffect(tileJournal);
        AnimUtils.addPressEffect(tileNote);
        AnimUtils.addPressEffect(tileTime);
        AnimUtils.addPressEffect(tvSeeAll);

        progressCard.setOnClickListener(v -> openPage(OJTHoursPage.class, true));
        tileTime.setOnClickListener(v -> openPage(OJTHoursPage.class, true));
        tileJournal.setOnClickListener(v -> openPage(CreateJournalPage.class, false));
        tileNote.setOnClickListener(v -> openPage(CreateNotesPage.class, false));
        tvSeeAll.setOnClickListener(v -> openPage(JournalPage.class, true));

        notesBtn.setOnClickListener(d -> openPage(NotesPage.class, true));
        journalBtn.setOnClickListener(d -> openPage(JournalPage.class, true));
        ojtBtn.setOnClickListener(d -> openPage(OJTHoursPage.class, true));
    }

    private void openPage(Class<?> page, boolean finishHome) {
        startActivity(new Intent(this, page));
        overridePendingTransition(0, 0);
        if (finishHome) finish();
    }

    // ----------------------------------------------------------------- loading

    /** Reads everything from SQLite and redraws the dashboard. */
    private void loadAll(boolean animate) {
        long now = System.currentTimeMillis();

        goal = ojtDb.getActiveGoal();
        finishedNetMs = ojtDb.getFinishedNetMs(goal.goalId);
        active = ojtDb.getActiveSession();

        // Worked time per day (Philippine time). A session counts on the day it started.
        Map<Long, Long> perDay = new HashMap<>();
        for (OjtSessionModel s : ojtDb.getAllSessions()) {
            long day = dayIndex(s.timeIn);
            Long cur = perDay.get(day);
            perDay.put(day, (cur == null ? 0 : cur) + s.netMs(now));
        }

        tvTileTime.setText(active != null ? "Time Out" : "Time In");
        renderProgress(animate);
        renderWeek(perDay, now, animate);
        renderOverview(perDay, now, animate);
        if (animate) renderJournals();
    }

    // ------------------------------------------------------------------- tick

    private void tick() {
        updateDate();
        if (active != null) {
            renderProgress(false);
            // Refresh the bars and stats every 30s so today's bar grows while timed in
            if ((System.currentTimeMillis() / 1000) % 30 == 0) loadAll(false);
        }
    }

    private void updateDate() {
        String d = dateFmt.format(new Date());
        if (!d.contentEquals(tvDate.getText())) tvDate.setText(d);
    }

    // --------------------------------------------------------- OJT progress card

    private void renderProgress(boolean animate) {
        long now = System.currentTimeMillis();
        long renderedMs = finishedNetMs + (active != null ? active.netMs(now) : 0);

        double targetH = goal.targetHours;
        double renderedH = renderedMs / 3600000d;
        double leftH = Math.max(0, targetH - renderedH);
        double ratio = Math.min(1d, renderedH / targetH);

        int progress = (int) (ratio * PROGRESS_MAX);
        int percent = (int) Math.floor(ratio * 100);

        tvOjtLabel.setText(active != null ? "OJT progress \u2022 Live" : "OJT progress");
        tvOjtRendered.setText(OjtTimeUtils.hours(renderedH) + " of "
                + OjtTimeUtils.hours(targetH) + " rendered");
        tvOjtRemaining.setText(leftH <= 0 ? "Goal reached!"
                : OjtTimeUtils.hours(leftH) + " remaining");

        if (animate) {
            hoursRing.setProgressCompat(progress, true);
            percentAnim = countUp(tvOjtPercent, percent, false, "%", true);
            lastProgress = progress;
        } else if (progress != lastProgress) {
            hoursRing.setProgressCompat(progress, false);
            if (percentAnim == null || !percentAnim.isRunning()) {
                tvOjtPercent.setText(percent + "%");
            }
            lastProgress = progress;
        }
    }

    // --------------------------------------------------------------- week bars

    private void renderWeek(Map<Long, Long> perDay, long now, boolean animate) {
        long today = dayIndex(now);
        float[] hours = new float[7];
        String[] labels = new String[7];
        float total = 0;

        Calendar cal = Calendar.getInstance(PH);
        cal.add(Calendar.DAY_OF_YEAR, -6);
        for (int i = 0; i < 7; i++) {
            Long ms = perDay.get(today - 6 + i);
            hours[i] = ms == null ? 0f : ms / 3600000f;
            total += hours[i];
            labels[i] = letterFmt.format(cal.getTime());
            cal.add(Calendar.DAY_OF_YEAR, 1);
        }

        tvWeekTotal.setText(OjtTimeUtils.hours(total));
        renderWeekBars(weekBars, hours, labels, 6, animate);
    }

    private void renderWeekBars(LinearLayout container, float[] hours, String[] labels,
                                int todayIndex, boolean animate) {
        container.removeAllViews();
        float d = getResources().getDisplayMetrics().density;

        // Scale to the biggest day, with an 8h floor so short days don't look full
        float max = 8f;
        for (float h : hours) max = Math.max(max, h);

        for (int i = 0; i < hours.length; i++) {
            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setGravity(Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
            col.setClipChildren(false);
            LinearLayout.LayoutParams colLp =
                    new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
            colLp.setMargins((int) (5 * d), 0, (int) (5 * d), 0);
            col.setLayoutParams(colLp);

            // Hours value above the bar
            TextView value = new TextView(this);
            value.setText(hours[i] >= 0.05f ? String.format(Locale.US, "%.1f", hours[i]) : "");
            value.setTextSize(10);
            value.setTypeface(null, Typeface.BOLD);
            value.setTextColor(i == todayIndex ? 0xFF49418F : 0xFF85849A);
            value.setGravity(Gravity.CENTER);
            value.setPadding(0, 0, 0, (int) (3 * d));

            // The bar (minimum 4dp so empty days still show a stub)
            View bar = new View(this);
            int barHeight = (int) (Math.max(4f, hours[i] / max * 70f) * d);
            bar.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, barHeight));

            GradientDrawable shape = new GradientDrawable();
            shape.setCornerRadius(8 * d);
            shape.setColor(i == todayIndex ? 0xFF49418F : 0xD96C63C7);
            bar.setBackground(shape);

            TextView label = new TextView(this);
            label.setText(labels[i]);
            label.setTextSize(11);
            label.setTextColor(0xFF85849A);
            label.setGravity(Gravity.CENTER);
            label.setPadding(0, (int) (4 * d), 0, 0);

            col.addView(value);
            col.addView(bar);
            col.addView(label);
            container.addView(col);

            if (animate) {
                // Bars grow up from the bottom, one after another
                bar.setPivotY(barHeight);
                bar.setScaleY(0f);
                value.setAlpha(0f);
                bar.animate().scaleY(1f)
                        .setStartDelay(i * 60L).setDuration(450)
                        .setInterpolator(new OvershootInterpolator(1.1f)).start();
                value.animate().alpha(1f)
                        .setStartDelay(i * 60L + 250).setDuration(250).start();
            }
        }
    }

    // ---------------------------------------------------------------- overview

    private void renderOverview(Map<Long, Long> perDay, long now, boolean animate) {
        long today = dayIndex(now);

        // Work days + average (only days with at least a minute of work)
        int workDays = 0;
        long workedMs = 0;
        for (long ms : perDay.values()) {
            if (ms >= MIN_WORKED_MS) {
                workDays++;
                workedMs += ms;
            }
        }
        long avgMs = workDays > 0 ? workedMs / workDays : 0;

        // Streak: consecutive work days. Weekends without hours don't break it,
        // and today doesn't break it before you've timed in.
        int streak = 0;
        if (!perDay.isEmpty()) {
            long first = Collections.min(perDay.keySet());
            long day = today;
            if (!hasWorked(perDay, day)) day--;
            while (day >= first) {
                if (hasWorked(perDay, day)) streak++;
                else if (!isWeekend(day)) break;
                day--;
            }
        }

        countUp(tvStatStreak, streak, false, "", animate);
        if (workDays > 0) {
            countUp(tvStatAvg, avgMs / 3600000f, true, "h", animate);
        } else {
            tvStatAvg.setText("\u2014");
        }
        countUp(tvStatJournals, (int) journalDb.getTotalCount(), false, "", animate);
        countUp(tvStatNotes, (int) notesDb.getNotesCount(), false, "", animate);

        renderProjection(avgMs, hasWorked(perDay, today), now);
    }

    private void renderProjection(long avgMs, boolean workedToday, long now) {
        long renderedMs = finishedNetMs + (active != null ? active.netMs(now) : 0);
        long leftMs = (long) (goal.targetHours * 3600000d) - renderedMs;

        if (leftMs <= 0) {
            tvProjectionDate.setText("Goal reached!");
            tvProjectionSub.setText("Start a new goal from the OJT Hours page.");
            return;
        }
        if (avgMs <= 0) {
            tvProjectionDate.setText("Not enough data yet");
            tvProjectionSub.setText("Time in on a few days to see when you\u2019ll finish.");
            return;
        }

        long daysNeeded = (long) Math.ceil((double) leftMs / avgMs);
        if (daysNeeded > 3650) {
            tvProjectionDate.setText("Keep logging");
            tvProjectionSub.setText("Your pace is too slow to estimate a finish date.");
            return;
        }

        // Count forward over weekdays only; start tomorrow if today already has hours
        Calendar c = Calendar.getInstance(PH);
        if (workedToday) c.add(Calendar.DAY_OF_YEAR, 1);
        long left = daysNeeded;
        while (true) {
            int dow = c.get(Calendar.DAY_OF_WEEK);
            if (dow != Calendar.SATURDAY && dow != Calendar.SUNDAY) {
                if (--left <= 0) break;
            }
            c.add(Calendar.DAY_OF_YEAR, 1);
        }

        tvProjectionDate.setText(fullDateFmt.format(c.getTime()));
        tvProjectionSub.setText("About " + daysNeeded + " more work day"
                + (daysNeeded == 1 ? "" : "s") + " at your average of "
                + OjtTimeUtils.hours(avgMs / 3600000d) + " per day (weekdays)");
    }

    // ---------------------------------------------------------- latest journals

    private void renderJournals() {
        journalSnapshot.removeAllViews();
        List<JournalModel> list = journalDb.getLatestJournals(3);
        tvSeeAll.setVisibility(list.isEmpty() ? View.GONE : View.VISIBLE);

        LayoutInflater inflater = getLayoutInflater();

        if (list.isEmpty()) {
            View empty = inflater.inflate(R.layout.item_home_empty, journalSnapshot, false);
            AnimUtils.addPressEffect(empty);
            empty.setOnClickListener(v -> openPage(CreateJournalPage.class, false));
            journalSnapshot.addView(empty);
            fadeUp(empty, 0);
            return;
        }

        for (int i = 0; i < list.size(); i++) {
            JournalModel j = list.get(i);
            View card = inflater.inflate(R.layout.item_home_journal, journalSnapshot, false);
            card.setBackgroundResource(JOURNAL_CARD_BGS[i % JOURNAL_CARD_BGS.length]);

            ((TextView) card.findViewById(R.id.tvHomeJournalTitle)).setText(j.getTitle());
            ((TextView) card.findViewById(R.id.tvHomeJournalMeta)).setText(journalMeta(j));

            AnimUtils.addPressEffect(card);
            card.setOnClickListener(v -> {
                Intent intent = new Intent(this, EditJournalPage.class);
                intent.putExtra("journal_id", j.getJournalId());
                startActivity(intent);
            });

            journalSnapshot.addView(card);
            fadeUp(card, i);
        }
    }

    /** "Today • 8:30 AM | With photo" */
    private String journalMeta(JournalModel j) {
        StringBuilder sb = new StringBuilder(dayLabel(j.getEntryDate()));
        try {
            Date t = dbTimeFmt.parse(j.getEntryTime());
            if (t != null) sb.append(" \u2022 ").append(timeFmt.format(t));
        } catch (ParseException | NullPointerException ignored) { }

        if (j.getImagePath() != null && !j.getImagePath().isEmpty()) {
            sb.append(" | With photo");
        }
        return sb.toString();
    }

    private String dayLabel(String entryDate) {
        if (entryDate == null) return "";
        Date now = new Date();
        if (entryDate.equals(dbDateFmt.format(now))) return "Today";

        Calendar y = Calendar.getInstance(PH);
        y.add(Calendar.DAY_OF_YEAR, -1);
        if (entryDate.equals(dbDateFmt.format(y.getTime()))) return "Yesterday";

        try {
            Date parsed = dbDateFmt.parse(entryDate);
            return parsed != null ? shortDateFmt.format(parsed) : entryDate;
        } catch (ParseException e) {
            return entryDate;
        }
    }

    // --------------------------------------------------------------- animation

    private void staggerIn(View... views) {
        float shift = 18 * getResources().getDisplayMetrics().density;
        for (int i = 0; i < views.length; i++) {
            View v = views[i];
            v.setAlpha(0f);
            v.setTranslationY(shift);
            v.animate().alpha(1f).translationY(0f)
                    .setStartDelay(i * 80L).setDuration(380)
                    .setInterpolator(new DecelerateInterpolator())
                    .start();
        }
    }

    private void fadeUp(View v, int index) {
        v.setAlpha(0f);
        v.setTranslationY(12 * getResources().getDisplayMetrics().density);
        v.animate().alpha(1f).translationY(0f)
                .setStartDelay(index * 70L).setDuration(320)
                .setInterpolator(new DecelerateInterpolator())
                .start();
    }

    /** Counts a number up from 0 (or sets it directly when animate is false). */
    private ValueAnimator countUp(TextView tv, float to, boolean decimal, String suffix,
                                  boolean animate) {
        if (!animate) {
            tv.setText(formatNumber(to, decimal) + suffix);
            return null;
        }
        ValueAnimator a = ValueAnimator.ofFloat(0f, to);
        a.setDuration(700);
        a.setInterpolator(new DecelerateInterpolator());
        a.addUpdateListener(anim ->
                tv.setText(formatNumber((float) anim.getAnimatedValue(), decimal) + suffix));
        animators.add(a);
        a.start();
        return a;
    }

    private String formatNumber(float v, boolean decimal) {
        return decimal ? String.format(Locale.US, "%.1f", v) : String.valueOf(Math.round(v));
    }

    // ------------------------------------------------------------------ helpers

    /** Whole days since 1970 in Philippine time. */
    private static long dayIndex(long ms) {
        return (ms + PH.getOffset(ms)) / DAY_MS;
    }

    /** 1970-01-01 was a Thursday. 0 = Sunday ... 6 = Saturday. */
    private static boolean isWeekend(long dayIdx) {
        long dow = (dayIdx + 4) % 7;
        return dow == 0 || dow == 6;
    }

    private static boolean hasWorked(Map<Long, Long> perDay, long day) {
        Long ms = perDay.get(day);
        return ms != null && ms >= MIN_WORKED_MS;
    }
}