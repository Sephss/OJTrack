package com.example.ojtrack.modules;

import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.view.animation.OvershootInterpolator;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;


import com.example.ojtrack.DatabaseHelpers.JournalDbHelper;
import com.example.ojtrack.R;
import com.example.ojtrack.models.JournalModel;
import com.example.ojtrack.utils.AnimUtils;
import com.example.ojtrack.utils.ImageStorage;
import com.squareup.picasso.Picasso;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class CreateJournalPage extends AppCompatActivity {

    private static final SimpleDateFormat DB_DATE =
            new SimpleDateFormat("yyyy-MM-dd", Locale.US);

    private EditText etTitle, etDescription;
    private Button btnSave;
    private View btnBack, attachBox, previewFrame, btnRemoveImage;
    private ImageView ivPreview;
    private TextView tvEntryDate;

    private JournalDbHelper dbHelper;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    private String entryDate;
    private Uri selectedImageUri = null;

    // System photo picker, no permissions needed
    private final ActivityResultLauncher<PickVisualMediaRequest> imagePicker =
            registerForActivityResult(new ActivityResultContracts.PickVisualMedia(), uri -> {
                if (uri != null) showPreview(uri);
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_create_journal_page);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        etTitle = findViewById(R.id.etTitle);
        etDescription = findViewById(R.id.etDescription);
        btnSave = findViewById(R.id.btnSave);
        btnBack = findViewById(R.id.btnBack);
        attachBox = findViewById(R.id.attachBox);
        previewFrame = findViewById(R.id.previewFrame);
        btnRemoveImage = findViewById(R.id.btnRemoveImage);
        ivPreview = findViewById(R.id.ivPreview);
        tvEntryDate = findViewById(R.id.tvEntryDate);

        dbHelper = new JournalDbHelper(this);

        entryDate = getIntent().getStringExtra("entry_date");
        if (entryDate == null) entryDate = DB_DATE.format(new Date());
        showEntryDate();

        AnimUtils.addPressEffect(btnBack);
        AnimUtils.addPressEffect(attachBox);
        AnimUtils.addPressEffect(btnRemoveImage);
        AnimUtils.addPressEffect(btnSave);

        btnBack.setOnClickListener(v -> finish());
        attachBox.setOnClickListener(v -> pickImage());
        btnRemoveImage.setOnClickListener(v -> removePreview());
        btnSave.setOnClickListener(v -> saveEntry());
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executor.shutdown(); // lets an in-progress save finish
    }

    private void showEntryDate() {
        try {
            Date date = DB_DATE.parse(entryDate);
            tvEntryDate.setText(new SimpleDateFormat("EEEE, MMMM d, yyyy", Locale.getDefault())
                    .format(date));
        } catch (ParseException | NullPointerException e) {
            tvEntryDate.setText(entryDate);
        }
    }

    // ---------------------------------------------------------- image attach

    private void pickImage() {
        imagePicker.launch(new PickVisualMediaRequest.Builder()
                .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE)
                .build());
    }

    private void showPreview(Uri uri) {
        selectedImageUri = uri;
        Picasso.get()
                .load(uri)
                .fit()
                .centerCrop()
                .fit()
                .into(ivPreview);

        attachBox.setVisibility(View.GONE);
        previewFrame.setVisibility(View.VISIBLE);
        previewFrame.setAlpha(0f);
        previewFrame.setScaleX(0.92f);
        previewFrame.setScaleY(0.92f);
        previewFrame.animate()
                .alpha(1f).scaleX(1f).scaleY(1f)
                .setDuration(300)
                .setInterpolator(new OvershootInterpolator(1.1f))
                .start();
    }

    private void removePreview() {
        previewFrame.animate()
                .alpha(0f).scaleX(0.9f).scaleY(0.9f)
                .setDuration(160)
                .withEndAction(() -> {
                    selectedImageUri = null;
                    ivPreview.setImageDrawable(null);
                    previewFrame.setVisibility(View.GONE);

                    attachBox.setVisibility(View.VISIBLE);
                    attachBox.setAlpha(0f);
                    attachBox.animate().alpha(1f).setDuration(200).start();
                })
                .start();
    }

    // ------------------------------------------------------------------ save

    private void saveEntry() {
        String title = etTitle.getText().toString().trim();
        String description = etDescription.getText().toString().trim();

        if (title.isEmpty()) {
            etTitle.setError("Title is required");
            return;
        }

        btnSave.setEnabled(false);
        btnSave.setText("Saving...");

        final Uri imageUri = selectedImageUri;
        final String date = entryDate;

        executor.execute(() -> {
            // Duplicate the image into OJTImages (folder is created if missing)
            final String savedPath = imageUri != null
                    ? ImageStorage.copyToAppFolder(getApplicationContext(), imageUri)
                    : null;
            final boolean imageFailed = imageUri != null && savedPath == null;

            JournalModel journal = new JournalModel();
            journal.setTitle(title);
            journal.setDescription(description);
            journal.setImagePath(savedPath);
            journal.setEntryDate(date);

            final long result = dbHelper.insertJournal(journal);

            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;

                if (result != -1) {
                    Toast.makeText(this,
                            imageFailed ? "Saved, but the image couldn't be attached"
                                    : "Entry saved",
                            Toast.LENGTH_SHORT).show();
                    finish();
                } else {
                    if (savedPath != null) ImageStorage.delete(savedPath); // no orphan file
                    btnSave.setEnabled(true);
                    btnSave.setText("Save Entry");
                    Toast.makeText(this, "Failed to save entry", Toast.LENGTH_SHORT).show();
                }
            });
        });
    }
}