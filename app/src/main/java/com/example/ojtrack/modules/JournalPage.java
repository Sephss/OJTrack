package com.example.ojtrack.modules;

import android.app.DatePickerDialog;
import android.content.Intent;
import android.os.Bundle;
import android.transition.TransitionManager;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.AnimationUtils;
import android.view.animation.DecelerateInterpolator;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityOptionsCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.ojtrack.DatabaseHelpers.JournalDbHelper;
import com.example.ojtrack.R;
import com.example.ojtrack.adapters.JournalAdapter;
import com.example.ojtrack.models.JournalModel;
import com.example.ojtrack.utils.AnimUtils;
import com.example.ojtrack.utils.DeleteNoteDialog;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

public class JournalPage extends AppCompatActivity implements JournalAdapter.OnJournalClickListener {

    private static final String STATE_DATE = "state_selected_date";
    private static final String TRANSITION_IMAGE = "journal_image";
    private static final SimpleDateFormat DB_DATE =
            new SimpleDateFormat("yyyy-MM-dd", Locale.US);

    private ImageView homeBtn, noteBtn, ojtBtn, btnPrevDay, btnNextDay;
    private Button btnAdd;
    private TextView tvDate, tvDateLabel, tvEmpty;
    private View dateCenter;
    private ViewGroup timelineContainer;
    private RecyclerView rvJournal;

    private JournalDbHelper dbHelper;
    private JournalAdapter adapter;

    private final Calendar selected = Calendar.getInstance();
    private boolean isAnimating = false;
    private boolean skipNextReload = false; // set when we open the image viewer

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_journal_page);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        homeBtn = findViewById(R.id.homeBtn);
        noteBtn = findViewById(R.id.noteBtn);
        ojtBtn = findViewById(R.id.ojtBtn);
        btnAdd = findViewById(R.id.btnAdd);
        btnPrevDay = findViewById(R.id.btnPrevDay);
        btnNextDay = findViewById(R.id.btnNextDay);
        dateCenter = findViewById(R.id.dateCenter);
        tvDate = findViewById(R.id.tvDate);
        tvDateLabel = findViewById(R.id.tvDateLabel);
        tvEmpty = findViewById(R.id.tvEmpty);
        timelineContainer = findViewById(R.id.timelineContainer);
        rvJournal = findViewById(R.id.rvJournal);

        dbHelper = new JournalDbHelper(this);

        if (savedInstanceState != null) {
            selected.setTimeInMillis(savedInstanceState.getLong(STATE_DATE, selected.getTimeInMillis()));
        }

        setupRecyclerView();
        setupDateNavigation();
        setupNavigation();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (skipNextReload) { // returning from the image viewer, nothing changed
            skipNextReload = false;
            return;
        }
        loadJournals(true);
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putLong(STATE_DATE, selected.getTimeInMillis());
    }

    // ---------------------------------------------------------------- setup

    private void setupRecyclerView() {
        adapter = new JournalAdapter(this);
        rvJournal.setLayoutManager(new LinearLayoutManager(this));
        rvJournal.setAdapter(adapter);
        rvJournal.setLayoutAnimation(
                AnimationUtils.loadLayoutAnimation(this, R.anim.layout_fall_down));
    }

    private void setupDateNavigation() {
        AnimUtils.addPressEffect(btnPrevDay);
        AnimUtils.addPressEffect(btnNextDay);
        AnimUtils.addPressEffect(dateCenter);
        AnimUtils.addPressEffect(btnAdd);

        btnPrevDay.setOnClickListener(v -> shiftDay(-1));
        btnNextDay.setOnClickListener(v -> shiftDay(1));
        dateCenter.setOnClickListener(v -> openDatePicker());

        btnAdd.setOnClickListener(v -> {
            Intent intent = new Intent(this, CreateJournalPage.class);
            intent.putExtra("entry_date", DB_DATE.format(selected.getTime()));
            startActivity(intent);
        });
    }

    private void setupNavigation() {
        homeBtn.setOnClickListener(v -> {
            startActivity(new Intent(this, HomePage.class));
            overridePendingTransition(0, 0);
            finish();
        });
        noteBtn.setOnClickListener(v -> {
            startActivity(new Intent(this, NotesPage.class));
            overridePendingTransition(0, 0);
            finish();
        });
        ojtBtn.setOnClickListener(v -> {
            startActivity(new Intent(this, OJTHoursPage.class));
            overridePendingTransition(0, 0);
            finish();
        });
    }

    // ------------------------------------------------------ card interactions

    @Override
    public void onJournalClick(JournalModel journal) {
        Intent intent = new Intent(this, EditJournalPage.class);
        intent.putExtra("journal_id", journal.getJournalId());
        startActivity(intent);
    }

    @Override
    public void onJournalLongClick(JournalModel journal) {
        String message = "\u201C" + journal.getTitle() + "\u201D will be permanently deleted"
                + (journal.getImagePath() != null ? ", including its attached image. "
                : ". ") + "This can\u2019t be undone.";

        DeleteNoteDialog.show(this, "Delete this entry?", message, () -> {
            dbHelper.deleteJournal(journal.getJournalId()); // also removes the image file

            TransitionManager.beginDelayedTransition(timelineContainer);
            adapter.removeJournal(journal.getJournalId());
            tvEmpty.setVisibility(adapter.getItemCount() == 0 ? View.VISIBLE : View.GONE);
            updateDateHeader(adapter.getItemCount());
        });
    }

    @Override
    public void onImageClick(JournalModel journal, View imageView) {
        ViewCompat.setTransitionName(imageView, TRANSITION_IMAGE);

        Intent intent = new Intent(this, ImageViewerPage.class);
        intent.putExtra("image_path", journal.getImagePath());

        ActivityOptionsCompat options = ActivityOptionsCompat
                .makeSceneTransitionAnimation(this, imageView, TRANSITION_IMAGE);

        skipNextReload = true;
        startActivity(intent, options.toBundle());
    }

    // ------------------------------------------------------- date handling

    private void shiftDay(int offset) {
        if (offset > 0 && isToday()) return;

        Calendar target = (Calendar) selected.clone();
        target.add(Calendar.DAY_OF_YEAR, offset);
        animateToDate(target, offset > 0 ? 1 : -1);
    }

    private void openDatePicker() {
        DatePickerDialog dialog = new DatePickerDialog(this, (view, year, month, day) -> {
            Calendar target = Calendar.getInstance();
            target.set(year, month, day);

            if (isSameDay(target, selected)) return;
            animateToDate(target, target.before(selected) ? -1 : 1);
        }, selected.get(Calendar.YEAR), selected.get(Calendar.MONTH),
                selected.get(Calendar.DAY_OF_MONTH));

        dialog.getDatePicker().setMaxDate(System.currentTimeMillis());
        dialog.show();
    }

    private void animateToDate(Calendar target, int direction) {
        if (isAnimating) return;
        isAnimating = true;

        float shift = dp(40) * direction;

        timelineContainer.animate()
                .translationX(-shift).alpha(0f)
                .setDuration(130)
                .withEndAction(() -> {
                    selected.setTimeInMillis(target.getTimeInMillis());
                    loadJournals(true);

                    tvDate.setAlpha(0f);
                    tvDate.animate().alpha(1f).setDuration(220).start();

                    timelineContainer.setTranslationX(shift);
                    timelineContainer.animate()
                            .translationX(0f).alpha(1f)
                            .setDuration(240)
                            .setInterpolator(new DecelerateInterpolator())
                            .withEndAction(() -> isAnimating = false)
                            .start();
                })
                .start();
    }

    private void loadJournals(boolean animate) {
        List<JournalModel> list = dbHelper.getJournalsByDate(DB_DATE.format(selected.getTime()));

        adapter.setJournals(list);
        tvEmpty.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);

        updateDateHeader(list.size());
        updateNextButton();

        if (animate) rvJournal.scheduleLayoutAnimation();
    }

    private void updateDateHeader(int count) {
        tvDate.setText(new SimpleDateFormat("MMMM d, yyyy", Locale.getDefault())
                .format(selected.getTime()));

        String entries = count == 1 ? "1 entry" : count + " entries";
        tvDateLabel.setText(dayLabel() + " \u2022 " + entries);
    }

    private void updateNextButton() {
        boolean canGoForward = !isToday();
        btnNextDay.setEnabled(canGoForward);
        btnNextDay.animate().alpha(canGoForward ? 1f : 0.3f).setDuration(150).start();
    }

    private String dayLabel() {
        Calendar today = Calendar.getInstance();
        if (isSameDay(selected, today)) return "Today";

        today.add(Calendar.DAY_OF_YEAR, -1);
        if (isSameDay(selected, today)) return "Yesterday";

        return new SimpleDateFormat("EEEE", Locale.getDefault()).format(selected.getTime());
    }

    private boolean isToday() {
        return isSameDay(selected, Calendar.getInstance());
    }

    private boolean isSameDay(Calendar a, Calendar b) {
        return a.get(Calendar.YEAR) == b.get(Calendar.YEAR)
                && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}