package com.example.todayeatwhat;

import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class WeekAdapter extends RecyclerView.Adapter<WeekAdapter.VH> {

    List<WeekMealModel> list;
    private boolean showBreakfast = true;
    private boolean showLunch = true;
    private boolean showDinner = true;

    // 1. Add variable to track today's date key format
    private final String today;

    public interface OnItemClickListener {
        void onItemClick(String dateKey);
    }

    private OnItemClickListener listener;

    public WeekAdapter(List<WeekMealModel> list, OnItemClickListener listener) {
        this.list = list;
        this.listener = listener;

        // 2. Initialize today's date in constructor matching your Firebase format
        this.today = new SimpleDateFormat("yyyy-M-d", Locale.getDefault())
                .format(new Date());
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_week_meal, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        WeekMealModel m = list.get(position);

        h.tvDate.setText(m.dateTitle);
        h.tvBreakfast.setText(safe(m.breakfast));
        h.tvLunch.setText(safe(m.lunch));
        h.tvDinner.setText(safe(m.dinner));

        h.llBreakfast.setVisibility(showBreakfast ? View.VISIBLE : View.GONE);
        h.llLunch.setVisibility(showLunch ? View.VISIBLE : View.GONE);
        h.llDinner.setVisibility(showDinner ? View.VISIBLE : View.GONE);

        // ===== TODAY HIGHLIGHT LOGIC =====
        if (m.dateKey != null && m.dateKey.equals(today)) {
            // Today: Change the entire card background to a highlighted resource
            h.itemView.setBackgroundResource(R.drawable.bg_meal_card_today);

            // Optional: Change date text color to give it extra prominence
            h.tvDate.setTextColor(Color.parseColor("#00796B"));
        } else {
            // Not Today: Revert back to your standard background resource
            h.itemView.setBackgroundResource(R.drawable.bg_meal_card);
            h.tvDate.setTextColor(Color.parseColor("#1F1F1F"));
        }

        h.itemView.setOnClickListener(v -> {
            if (listener != null) {
                listener.onItemClick(m.dateKey);
            }
        });
    }

    private String safe(String s) {
        return (s == null || s.isEmpty()) ? "-" : s;
    }

    @Override
    public int getItemCount() {
        return list.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        TextView tvDate, tvBreakfast, tvLunch, tvDinner;
        LinearLayout llBreakfast, llLunch, llDinner;

        public VH(@NonNull View itemView) {
            super(itemView);
            tvDate = itemView.findViewById(R.id.tvDate);
            tvBreakfast = itemView.findViewById(R.id.tvBreakfast);
            tvLunch = itemView.findViewById(R.id.tvLunch);
            tvDinner = itemView.findViewById(R.id.tvDinner);
            llBreakfast = itemView.findViewById(R.id.llBreakfast);
            llLunch = itemView.findViewById(R.id.llLunch);
            llDinner = itemView.findViewById(R.id.llDinner);
        }
    }

    public void setMealVisibility(boolean breakfast, boolean lunch, boolean dinner) {
        showBreakfast = breakfast;
        showLunch = lunch;
        showDinner = dinner;
        notifyDataSetChanged();
    }
}