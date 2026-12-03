package com.example.ojtrack.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.ojtrack.R;
import com.example.ojtrack.models.OjtSessionModel;
import com.example.ojtrack.utils.AnimUtils;
import com.example.ojtrack.utils.OjtTimeUtils;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class OjtSessionAdapter extends RecyclerView.Adapter<OjtSessionAdapter.VH> {

    public interface OnSessionClickListener {
        void onSessionClick(OjtSessionModel session);
    }

    private static final SimpleDateFormat DATE = new SimpleDateFormat("EEE, MMM d", Locale.getDefault());
    private static final SimpleDateFormat TIME = new SimpleDateFormat("h:mm a", Locale.getDefault());

    private final List<OjtSessionModel> sessions = new ArrayList<>();
    private final OnSessionClickListener listener;

    public OjtSessionAdapter(OnSessionClickListener listener) {
        this.listener = listener;
    }

    public void setSessions(List<OjtSessionModel> list) {
        sessions.clear();
        sessions.addAll(list);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new VH(LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_ojt_session, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        OjtSessionModel s = sessions.get(position);

        h.row.animate().cancel();
        h.row.setScaleX(1f);
        h.row.setScaleY(1f);

        h.date.setText(DATE.format(new Date(s.timeIn)));
        h.range.setText(TIME.format(new Date(s.timeIn)) + " \u2013 "
                + TIME.format(new Date(s.timeOut)) + " \u00B7 "
                + OjtTimeUtils.duration(s.breakMs) + " break");
        h.hours.setText(OjtTimeUtils.duration(s.netMs(s.timeOut)));

        AnimUtils.addPressEffect(h.row);
        h.row.setOnClickListener(v -> {
            if (listener != null) listener.onSessionClick(s);
        });
    }

    @Override
    public int getItemCount() {
        return sessions.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        View row;
        TextView date, range, hours;

        VH(@NonNull View itemView) {
            super(itemView);
            row = itemView.findViewById(R.id.sessionRow);
            date = itemView.findViewById(R.id.tvSessionDate);
            range = itemView.findViewById(R.id.tvSessionRange);
            hours = itemView.findViewById(R.id.tvSessionHours);
        }
    }
}