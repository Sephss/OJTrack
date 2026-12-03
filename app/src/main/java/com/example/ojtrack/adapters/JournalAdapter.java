package com.example.ojtrack.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;


import com.example.ojtrack.R;
import com.example.ojtrack.models.JournalModel;
import com.example.ojtrack.utils.AnimUtils;
import com.example.ojtrack.utils.ImageStorage;
import com.squareup.picasso.Picasso;

import java.io.File;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class JournalAdapter extends RecyclerView.Adapter<JournalAdapter.JournalViewHolder> {

    public interface OnJournalClickListener {
        void onJournalClick(JournalModel journal);
        void onJournalLongClick(JournalModel journal);
        void onImageClick(JournalModel journal, View imageView);
    }

    private static final String PAYLOAD_LINES = "lines";

    private static final int[] CARD_BACKGROUNDS = {
            R.drawable.journal_bg,
            R.drawable.note_bg,
            R.drawable.timein_bg,
            R.drawable.pink_bg
    };

    private static final SimpleDateFormat DB_TIME =
            new SimpleDateFormat("HH:mm:ss", Locale.US);
    private static final SimpleDateFormat DISPLAY_TIME =
            new SimpleDateFormat("h:mm a", Locale.getDefault());

    private final List<JournalModel> journals = new ArrayList<>();
    private final OnJournalClickListener listener;

    public JournalAdapter(OnJournalClickListener listener) {
        this.listener = listener;
    }

    public void setJournals(List<JournalModel> newList) {
        journals.clear();
        journals.addAll(newList);
        notifyDataSetChanged();
    }

    /** Removes one entry with the item animation, then refreshes the timeline line caps. */
    public void removeJournal(int journalId) {
        for (int i = 0; i < journals.size(); i++) {
            if (journals.get(i).getJournalId() == journalId) {
                journals.remove(i);
                notifyItemRemoved(i);
                if (!journals.isEmpty()) {
                    notifyItemRangeChanged(0, journals.size(), PAYLOAD_LINES);
                }
                return;
            }
        }
    }

    @NonNull
    @Override
    public JournalViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_journal, parent, false);
        return new JournalViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull JournalViewHolder holder, int position,
                                 @NonNull List<Object> payloads) {
        if (!payloads.isEmpty()) {
            bindLines(holder, position); // only the timeline lines changed
        } else {
            super.onBindViewHolder(holder, position, payloads);
        }
    }

    @Override
    public void onBindViewHolder(@NonNull JournalViewHolder holder, int position) {
        JournalModel journal = journals.get(position);
        View card = holder.card;

        // Reset leftover animation state from a recycled view
        card.animate().cancel();
        card.setScaleX(1f);
        card.setScaleY(1f);
        card.setAlpha(1f);
        card.setRotation(0f);

        holder.time.setText(formatTime(journal.getEntryTime()));
        holder.title.setText(journal.getTitle());

        String desc = journal.getDescription();
        if (desc == null || desc.trim().isEmpty()) {
            holder.description.setVisibility(View.GONE);
        } else {
            holder.description.setVisibility(View.VISIBLE);
            holder.description.setText(desc);
        }

        bindLines(holder, position);

        card.setBackgroundResource(
                CARD_BACKGROUNDS[Math.abs(journal.getJournalId()) % CARD_BACKGROUNDS.length]);

        bindImage(holder, journal);

        // Interactions
        AnimUtils.addHoldEffect(card, 0.97f);
        card.setOnClickListener(v -> {
            if (listener != null) listener.onJournalClick(journal);
        });

        View.OnLongClickListener longClick = v -> {
            AnimUtils.wiggle(card);
            card.postDelayed(() -> {
                if (listener != null) listener.onJournalLongClick(journal);
            }, 150);
            return true;
        };
        card.setOnLongClickListener(longClick);
        holder.imageFrame.setOnLongClickListener(longClick);
    }

    private void bindLines(JournalViewHolder holder, int position) {
        holder.lineTop.setVisibility(position == 0 ? View.INVISIBLE : View.VISIBLE);
        holder.lineBottom.setVisibility(
                position == getItemCount() - 1 ? View.INVISIBLE : View.VISIBLE);
    }

    private void bindImage(JournalViewHolder holder, JournalModel journal) {
        String path = journal.getImagePath();

        if (path == null || path.isEmpty()) {
            Picasso.get().cancelRequest(holder.image);
            holder.imageFrame.setVisibility(View.GONE);
            holder.imageFrame.setOnClickListener(null);
            holder.imageFrame.setClickable(false);
            return;
        }

        holder.imageFrame.setVisibility(View.VISIBLE);

        if (ImageStorage.exists(path)) {
            holder.missing.setVisibility(View.GONE);
            holder.image.setVisibility(View.VISIBLE);
            Picasso.get()
                    .load(new File(path))
                    .fit()
                    .centerCrop()
                    .noFade()
                    .into(holder.image);

            // Tap the photo to open it full screen
            AnimUtils.addPressEffect(holder.imageFrame);
            holder.imageFrame.setOnClickListener(v -> {
                if (listener != null) listener.onImageClick(journal, holder.image);
            });
        } else {
            // File was deleted from OJTImages, show the placeholder (not tappable)
            Picasso.get().cancelRequest(holder.image);
            holder.image.setVisibility(View.GONE);
            holder.missing.setVisibility(View.VISIBLE);
            holder.imageFrame.setOnTouchListener(null);
            holder.imageFrame.setOnClickListener(null);
            holder.imageFrame.setClickable(false);
        }
    }

    @Override
    public int getItemCount() {
        return journals.size();
    }

    private String formatTime(String dbTime) {
        if (dbTime == null) return "";
        try {
            Date date = DB_TIME.parse(dbTime);
            return date != null ? DISPLAY_TIME.format(date) : dbTime;
        } catch (ParseException e) {
            return dbTime;
        }
    }

    static class JournalViewHolder extends RecyclerView.ViewHolder {
        View card, lineTop, lineBottom, imageFrame, missing;
        TextView time, title, description;
        ImageView image;

        JournalViewHolder(@NonNull View itemView) {
            super(itemView);
            card = itemView.findViewById(R.id.journalCard);
            lineTop = itemView.findViewById(R.id.lineTop);
            lineBottom = itemView.findViewById(R.id.lineBottom);
            imageFrame = itemView.findViewById(R.id.imageFrame);
            missing = itemView.findViewById(R.id.llImageMissing);
            time = itemView.findViewById(R.id.tvJournalTime);
            title = itemView.findViewById(R.id.tvJournalTitle);
            description = itemView.findViewById(R.id.tvJournalDescription);
            image = itemView.findViewById(R.id.ivJournalImage);
        }
    }
}