package com.example.todayeatwhat;

import android.content.Context;
import android.net.Uri;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class FridgeAdapter extends RecyclerView.Adapter<FridgeAdapter.FridgeViewHolder> {

    private final Context context;
    private final List<FridgeItem> itemList;
    private final OnItemLongClickListener listener;
    private final OnUseTimeChangeListener useTimeListener;

    public interface OnItemLongClickListener { void onLongClick(FridgeItem item); }
    public interface OnUseTimeChangeListener { void onUseTimeChanged(FridgeItem item, int newUseTime); }

    public FridgeAdapter(Context context,
                         List<FridgeItem> itemList,
                         OnItemLongClickListener listener,
                         OnUseTimeChangeListener useTimeListener) {
        this.context = context;
        this.itemList = itemList;
        this.listener = listener;
        this.useTimeListener = useTimeListener;
    }

    @NonNull
    @Override
    public FridgeViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.item_fridge, parent, false);
        return new FridgeViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull FridgeViewHolder holder, int position) {
        FridgeItem item = itemList.get(position);
        holder.tvName.setText(item.getName());

        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());
        holder.tvDate.setText("Exp: " + (item.getBestBeforeDate() > 0 ? sdf.format(new Date(item.getBestBeforeDate())) : "-"));
        holder.tvUseTime.setText(String.valueOf(item.getUseTime()));

        // Load local image
        String imageUriStr = context.getSharedPreferences("FridgeItemImages", Context.MODE_PRIVATE)
                .getString(item.getId(), null);
        if (imageUriStr != null) holder.imgItem.setImageURI(Uri.parse(imageUriStr));
        else holder.imgItem.setImageResource(R.drawable.ic_image);

        // Handle + / - buttons
        holder.btnPlus.setOnClickListener(v -> {
            int newTime = item.getUseTime() + 1;
            item.setUseTime(newTime);
            holder.tvUseTime.setText(String.valueOf(newTime));
            if (useTimeListener != null) useTimeListener.onUseTimeChanged(item, newTime);
        });

        holder.btnMinus.setOnClickListener(v -> {
            int newTime = Math.max(0, item.getUseTime() - 1);
            item.setUseTime(newTime);
            holder.tvUseTime.setText(String.valueOf(newTime));
            if (useTimeListener != null) useTimeListener.onUseTimeChanged(item, newTime);
        });

        // Long click
        holder.itemView.setOnLongClickListener(v -> { listener.onLongClick(item); return true; });
    }

    @Override
    public int getItemCount() { return itemList.size(); }

    static class FridgeViewHolder extends RecyclerView.ViewHolder {
        TextView tvName, tvDate, btnMinus, tvUseTime, btnPlus;
        ImageView imgItem;

        public FridgeViewHolder(@NonNull View itemView) {
            super(itemView);
            tvName = itemView.findViewById(R.id.tvName);
            tvDate = itemView.findViewById(R.id.tvDate);
            btnMinus = itemView.findViewById(R.id.btnMinus);
            tvUseTime = itemView.findViewById(R.id.tvUseTime);
            btnPlus = itemView.findViewById(R.id.btnPlus);
            imgItem = itemView.findViewById(R.id.imgItem);
        }
    }
}
