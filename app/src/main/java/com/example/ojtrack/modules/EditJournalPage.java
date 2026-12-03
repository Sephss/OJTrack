package com.example.ojtrack.modules;

import android.animation.ObjectAnimator;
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
import com.example.ojtrack.utils.DeleteNoteDialog;
import com.example.ojtrack.utils.ImageStorage;
import com.squareup.picasso.Picasso;

import java.io.File;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class EditJournalPage extends AppCompatActivity {

    private EditText etTitle, etDescription;
    private Button btnSave;
    private View btnBack, btnDelete, attachBox, previewFrame, btnRemoveImage, llImageMissing;
    private ImageView ivPreview;
    private TextView tvEntryDate;

    private JournalDbHelper dbHelper;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    private JournalModel journal;
    private int journalId;

    private String originalPath;        // image currently stored for this entry
    private Uri newImageUri = null;     // freshly picked image, not copied yet
    private boolean removeImage = false; // user pressed X

    private final ActivityResultLauncher<PickVisualMediaRequest> imagePicker =
            registerForActivityResult(new ActivityResultContracts.PickVisualMedia(), uri -> {
                if (uri != null) showPicked(uri);
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_edit_journal_page);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        etTitle = findViewById(R.id.etTitle);
        etDescription = findViewById(R.id.etDescription);
        btnSave = findViewById(R.id.btnSave);
        btnBack = findViewById(R.id.btnBack);
        btnDelete = findViewById(R.id.btnDelete);
        attachBox = findViewById(R.id.attachBox);
        previewFrame = findViewById(R.id.previewFrame);
        btnRemoveImage = findViewById(R.id.btnRemoveImage);
        llImageMissing = findViewById(R.id.llImageMissing);
        ivPreview = findViewById(R.id.ivPreview);
        tvEntryDate = findViewById(R.id.tvEntryDate);

        dbHelper = new JournalDbHelper(this);

        journalId = getIntent().getIntExtra("journal_id", -1);
        journal = dbHelper.getJournalById(journalId);

        if (journal == null) {
            Toast.makeText(this, "Entry not found", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        populateFields();

        AnimUtils.addPressEffect(btnBack);
        AnimUtils.addPressEffect(btnDelete);
        AnimUtils.addPressEffect(attachBox);
        AnimUtils.addPressEffect(btnRemoveImage);
        AnimUtils.addPressEffect(btnSave);

        btnBack.setOnClickListener(v -> finish());
        btnDelete.setOnClickListener(v -> confirmDelete());
        attachBox.setOnClickListener(v -> pickImage());
        previewFrame.setOnClickListener(v -> pickImage()); // tap preview to replace
        btnRemoveImage.setOnClickListener(v -> removePreview());
        btnSave.setOnClickListener(v -> updateEntry());
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executor.shutdown();
    }

    // ------------------------------------------------------------- populate

    private void populateFields() {
        etTitle.setText(journal.getTitle());
        etDescription.setText(journal.getDescription());
        etTitle.setSelection(etTitle.getText().length());

        // Date + original time
        try {
            Date date = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
                    .parse(journal.getEntryDate() + " " + journal.getEntryTime());
            tvEntryDate.setText(new SimpleDateFormat("EEE, MMM d, yyyy \u2022 h:mm a",
                    Locale.getDefault()).format(date));
        } catch (ParseException | NullPointerException e) {
            tvEntryDate.setText(journal.getEntryDate());
        }

        originalPath = journal.getImagePath();

        if (originalPath == null || originalPath.isEmpty()) {
            attachBox.setVisibility(View.VISIBLE);
            previewFrame.setVisibility(View.GONE);
        } else {
            attachBox.setVisibility(View.GONE);
            previewFrame.setVisibility(View.VISIBLE);

            if (ImageStorage.exists(originalPath)) {
                llImageMissing.setVisibility(View.GONE);
                ivPreview.setVisibility(View.VISIBLE);
                Picasso.get()
                        .load(new File(originalPath))
                        .fit()
                        .centerCrop()
                        .into(ivPreview);
            } else {
                // File was deleted from OJTImages
                ivPreview.setVisibility(View.GONE);
                llImageMissing.setVisibility(View.VISIBLE);
            }
        }
    }

    // ---------------------------------------------------------- image handling

    private void pickImage() {
        imagePicker.launch(new PickVisualMediaRequest.Builder()
                .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE)
                .build());
    }

    private void showPicked(Uri uri) {
        newImageUri = uri;
        removeImage = false;

        llImageMissing.setVisibility(View.GONE);
        ivPreview.setVisibility(View.VISIBLE);
        Picasso.get()
                .load(uri)
                .fit()
                .centerCrop()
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
                    newImageUri = null;
                    removeImage = true;
                    ivPreview.setImageDrawable(null);
                    previewFrame.setVisibility(View.GONE);
                    previewFrame.setAlpha(1f);
                    previewFrame.setScaleX(1f);
                    previewFrame.setScaleY(1f);

                    attachBox.setVisibility(View.VISIBLE);
                    attachBox.setAlpha(0f);
                    attachBox.animate().alpha(1f).setDuration(200).start();
                })
                .start();
    }

    // ----------------------------------------------------------------- update

    private void updateEntry() {
        String title = etTitle.getText().toString().trim();
        String description = etDescription.getText().toString().trim();

        if (title.isEmpty()) {
            etTitle.setError("Title is required");
            return;
        }

        btnSave.setEnabled(false);
        btnSave.setText("Saving...");

        final Uri pickedUri = newImageUri;
        final boolean removed = removeImage;
        final String oldPath = originalPath;

        executor.execute(() -> {
            String finalPath = oldPath;
            String newPath = null;
            boolean imageFailed = false;

            if (pickedUri != null) {
                newPath = ImageStorage.copyToAppFolder(getApplicationContext(), pickedUri);
                if (newPath != null) {
                    finalPath = newPath;
                } else {
                    imageFailed = true; // keep the old image
                }
            } else if (removed) {
                finalPath = null;
            }

            journal.setTitle(title);
            journal.setDescription(description);
            journal.setImagePath(finalPath);

            final int rows = dbHelper.updateJournal(journal);

            if (rows > 0) {
                // Only now is it safe to drop the replaced/removed file
                if (!java.util.Objects.equals(oldPath, finalPath)) {
                    ImageStorage.delete(oldPath);
                }
            } else if (newPath != null) {
                ImageStorage.delete(newPath); // no orphan file
            }

            final boolean failedImage = imageFailed;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;

                if (rows > 0) {
                    Toast.makeText(this,
                            failedImage ? "Updated, but the new image couldn't be attached"
                                    : "Entry updated",
                            Toast.LENGTH_SHORT).show();
                    finish();
                } else {
                    btnSave.setEnabled(true);
                    btnSave.setText("Update Entry");
                    Toast.makeText(this, "Failed to update entry", Toast.LENGTH_SHORT).show();
                }
            });
        });
    }

    // ----------------------------------------------------------------- delete

    private void confirmDelete() {
        ObjectAnimator.ofFloat(btnDelete, View.ROTATION, 0f, -12f, 12f, -8f, 8f, 0f)
                .setDuration(300)
                .start();

        String message = "\u201C" + journal.getTitle() + "\u201D will be permanently deleted"
                + (originalPath != null ? ", including its attached image. " : ". ")
                + "This can\u2019t be undone.";

        btnDelete.postDelayed(() ->
                DeleteNoteDialog.show(this, "Delete this entry?", message, () -> {
                    dbHelper.deleteJournal(journalId); // also removes the image file
                    Toast.makeText(this, "Entry deleted", Toast.LENGTH_SHORT).show();
                    finish();
                }), 150);
    }
}