package com.example.todayeatwhat;

import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class CalendarAdapter extends RecyclerView.Adapter<CalendarAdapter.VH> {

    public interface OnDateClick {
        void onClick(String date);
    }

    List<CalendarDay> list;
    OnDateClick listener;

    String today;

    public CalendarAdapter(List<CalendarDay> list, OnDateClick listener) {
        this.list = list;
        this.listener = listener;

        today = new SimpleDateFormat("yyyy-M-d", Locale.getDefault())
                .format(new Date());
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.calendar_item, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        CalendarDay d = list.get(position);

        // 1. Handle Empty/Placeholder Days
        if (d.dayNumber == 0) {
            h.tvDay.setText("");
            h.tvDay.setBackgroundColor(Color.TRANSPARENT);
            h.dotB.setVisibility(View.INVISIBLE);
            h.dotL.setVisibility(View.INVISIBLE);
            h.dotD.setVisibility(View.INVISIBLE);
            h.itemView.setOnClickListener(null);
            return; // Early exit for empty grid blocks
        }

        // 2. Set Day Text
        h.tvDay.setText(String.valueOf(d.dayNumber));

        // 3. Handle Text Color & Today Highlight combined
        if (d.date != null && d.date.equals(today)) {
            h.tvDay.setBackgroundResource(R.drawable.bg_today_circle);
            h.tvDay.setTextColor(Color.WHITE);
        } else {
            h.tvDay.setBackgroundColor(Color.TRANSPARENT);
            if (d.isCurrentMonth) {
                h.tvDay.setTextColor(Color.BLACK); // Active month text color
            } else {
                h.tvDay.setTextColor(Color.LTGRAY); // Greyed out trailing/leading days
            }
        }

        // 4. Reset & Apply 3 Dots Visibility explicitly
        h.dotB.setVisibility(d.hasBreakfast ? View.VISIBLE : View.INVISIBLE);
        h.dotL.setVisibility(d.hasLunch ? View.VISIBLE : View.INVISIBLE);
        h.dotD.setVisibility(d.hasDinner ? View.VISIBLE : View.INVISIBLE);

        // 5. Click Listener
        h.itemView.setOnClickListener(v -> {
            if (d.date != null && !d.date.isEmpty()) {
                listener.onClick(d.date);
            }
        });
    }

    @Override
    public int getItemCount() {
        return list.size();
    }

    static class VH extends RecyclerView.ViewHolder {

        TextView tvDay;
        View dotB, dotL, dotD;

        public VH(@NonNull View itemView) {
            super(itemView);

            tvDay = itemView.findViewById(R.id.tvDay);

            dotB = itemView.findViewById(R.id.dotBreakfast);
            dotL = itemView.findViewById(R.id.dotLunch);
            dotD = itemView.findViewById(R.id.dotDinner);
        }
    }
}