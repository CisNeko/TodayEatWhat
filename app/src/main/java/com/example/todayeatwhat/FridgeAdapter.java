package com.example.todayeatwhat;

import android.content.Context;
import android.graphics.Color;
import android.net.Uri;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class FridgeAdapter extends RecyclerView.Adapter<FridgeAdapter.FridgeViewHolder> {

    private final Context context;
    private final List<FridgeItem> itemList;
    private final OnItemLongClickListener longClickListener;
    private final OnUseTimeChangeListener useTimeListener;

    // Interfaces for handling clicks in the Activity
    public interface OnItemLongClickListener { void onLongClick(FridgeItem item); }
    public interface OnUseTimeChangeListener { void onUseTimeChanged(FridgeItem item, int newUseTime); }

    public FridgeAdapter(Context context,
                         List<FridgeItem> itemList,
                         OnItemLongClickListener longClickListener,
                         OnUseTimeChangeListener useTimeListener) {
        this.context = context;
        this.itemList = itemList;
        this.longClickListener = longClickListener;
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

        // 1. Set Name
        holder.tvName.setText(item.getName());

        // 2. Set Expiration Date & Color Logic
        long expiryMillis = item.getBestBeforeDate();
        if (expiryMillis > 0) {
            SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());
            holder.tvDate.setText("Exp: " + sdf.format(new Date(expiryMillis)));

            // If expired, turn text Red
            if (expiryMillis < System.currentTimeMillis()) {
                holder.tvDate.setTextColor(Color.RED);
            } else {
                holder.tvDate.setTextColor(Color.GRAY);
            }
        } else {
            holder.tvDate.setText("Exp: -");
            holder.tvDate.setTextColor(Color.GRAY);
        }

        // 3. Set Quantity (UseTime)
        holder.etUseTime.setText(String.valueOf(item.getUseTime()));

        // 4. Load Image via MediaStore Filename Bridge
        // This converts the filename (e.g., "Milk_123.jpg") stored in item.getImageUri() into a real URI
        Uri localUri = BaseRecipeActivity.getLocalUriFromFilename(context, item.getImageUri());

        Glide.with(context)
                .load(localUri)
                .placeholder(R.drawable.ic_image)
                .error(R.drawable.ic_image)
                .centerCrop()
                .into(holder.imgItem);

        // 5. Handle Quantity Plus Button
        holder.btnPlus.setOnClickListener(v -> {
            int newCount = item.getUseTime() + 1;
            item.setUseTime(newCount);
            holder.etUseTime.setText(String.valueOf(newCount));
            if (useTimeListener != null) {
                useTimeListener.onUseTimeChanged(item, newCount);
            }
        });

        // 6. Handle Quantity Minus Button
        holder.btnMinus.setOnClickListener(v -> {
            if (item.getUseTime() > 0) {
                int newCount = item.getUseTime() - 1;
                item.setUseTime(newCount);
                holder.etUseTime.setText(String.valueOf(newCount));
                if (useTimeListener != null) {
                    useTimeListener.onUseTimeChanged(item, newCount);
                }
            }
        });

        // 7. Handle Long Click (Delete/Edit)
        holder.itemView.setOnLongClickListener(v -> {
            if (longClickListener != null) {
                longClickListener.onLongClick(item);
            }
            return true;
        });
    }

    @Override
    public int getItemCount() {
        return itemList.size();
    }

    // ViewHolder class to match your item_fridge.xml IDs
    static class FridgeViewHolder extends RecyclerView.ViewHolder {
        TextView tvName, tvDate, btnMinus, etUseTime, btnPlus;
        ImageView imgItem;

        public FridgeViewHolder(@NonNull View itemView) {
            super(itemView);
            tvName = itemView.findViewById(R.id.tvName);
            tvDate = itemView.findViewById(R.id.tvDate);
            btnMinus = itemView.findViewById(R.id.btnMinus);
            etUseTime = itemView.findViewById(R.id.etUseTime);
            btnPlus = itemView.findViewById(R.id.btnPlus);
            imgItem = itemView.findViewById(R.id.imgItem);
        }
    }
}