package com.example.todayeatwhat;

import androidx.appcompat.app.AppCompatActivity;

import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.bumptech.glide.Glide;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.text.SimpleDateFormat;

import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.github.ybq.android.spinkit.SpinKitView;

import org.checkerframework.checker.nullness.qual.Nullable;

/**
 * 冰箱管理页面
 * 功能：
 * - 显示不同分类的食材（冷冻 / 冷藏 / 干货 / 需买）
 * - 添加 / 修改 / 删除 食材
 * - 食材用完 → 移到需买
 * - 需买 → 标记已买 → 选择存放位置
 * - 根据日期标记颜色
 */
public class FridgeActivity extends AppCompatActivity {

    private LinearLayout containerFrozen, containerFridge, containerDry, containerNeedBuy;
    private FirebaseFirestore db;
    private String userId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_fridge);

        // lock UI
        containerFrozen = findViewById(R.id.containerFrozen);
        containerFridge = findViewById(R.id.containerFridge);
        containerDry = findViewById(R.id.containerDry);
        //containerNeedBuy = findViewById(R.id.containerNeedBuy);

        db = FirebaseFirestore.getInstance();

        // from SharedPreferences get current User ID
        SharedPreferences sp = getSharedPreferences("user_session", MODE_PRIVATE);
        userId = sp.getString("uid", null);

        if (userId == null) {
            Toast.makeText(this, getString(R.string.please_login_first), Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        // 返回按钮
        ImageButton btnBack = findViewById(R.id.btnBack);
        btnBack.setOnClickListener(v -> {
            Intent intent = new Intent(FridgeActivity.this, MainActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
            finish();
        });

        //Grocery List
        ImageButton btnNote = findViewById(R.id.btnNote);
        btnNote.setOnClickListener(v -> {
            Intent intent = new Intent(FridgeActivity.this, GroceryList.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
            finish();
        });

        // 加载数据
        loadItems();

        // 添加按钮
        findViewById(R.id.btnAddFrozen).setOnClickListener(v -> addItemDialog("frozen"));
        findViewById(R.id.btnAddFridge).setOnClickListener(v -> addItemDialog("fridge"));
        findViewById(R.id.btnAddDry).setOnClickListener(v -> addItemDialog("dry"));
        //findViewById(R.id.btnAddNeedBuy).setOnClickListener(v -> addItemDialog("needBuy"));
    }

    /** load data from firebase */
    private void loadItems() {
        showLoading(true);
        db.collection("fridgeItems").whereEqualTo("userId", userId).get()
                .addOnSuccessListener(query -> {
                    clearAllSections();
                    for (QueryDocumentSnapshot doc : query) {
                        FridgeItem item = doc.toObject(FridgeItem.class);
                        item.setId(doc.getId());
                        displayItem(item);
                    }
                    showLoading(false);
                })
                .addOnFailureListener(e ->
                        Toast.makeText(this, getString(R.string.load_failed, e.getMessage()), Toast.LENGTH_SHORT).show()
                );
    }

    /** Show/hide loading spinner only (keep content visible) */
    private void showLoading(boolean show) {
        View loadingOverlay = findViewById(R.id.loadingOverlay);
        if (loadingOverlay != null) {
            loadingOverlay.setVisibility(show ? View.VISIBLE : View.GONE);
        }
    }

    /** show each ingredient */
    private void displayItem(FridgeItem item) {
        LayoutInflater inflater = LayoutInflater.from(this);
        View row = inflater.inflate(R.layout.item_fridge, null);

        TextView tvName = row.findViewById(R.id.tvName);
        TextView tvDate = row.findViewById(R.id.tvDate);
        TextView tvUseTime = row.findViewById(R.id.tvUseTime);
        TextView btnMinus = row.findViewById(R.id.btnMinus);
        TextView btnPlus = row.findViewById(R.id.btnPlus);

        ImageView imgItem = row.findViewById(R.id.imgItem);

        // Load image from SharedPreferences
        SharedPreferences prefs = getSharedPreferences("FridgePrefs", MODE_PRIVATE);
        String uriStr = null;
        if (item.getId() != null) {
            uriStr = prefs.getString("image_" + item.getId(), null);
        }

        if (uriStr != null) {
            Glide.with(this).load(Uri.parse(uriStr)).placeholder(R.drawable.ic_image).into(imgItem);
        } else {
            imgItem.setImageResource(R.drawable.ic_image);
        }

        // Set name and expiry date
        SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());
        String bestBeforeStr = item.getBestBeforeDate() > 0
                ? sdf.format(new Date(item.getBestBeforeDate()))
                : "-";

        tvName.setText(item.getName());
        tvDate.setText("Exp: " + bestBeforeStr);

        // Set current use time
        tvUseTime.setText(String.valueOf(item.getUseTime()));

        // Apply color by date
        applyColorByDate(tvName, tvDate, item.getPurchaseDate(), item.getBestBeforeDate(), item.getUseTime());

        // Minus button logic
        btnMinus.setOnClickListener(v -> {
            if (item.getUseTime() > 0) {
                item.setUseTime(item.getUseTime() - 1);
                updateUseTime(item);
                loadItems();
            }
        });

        // Plus button logic
        btnPlus.setOnClickListener(v -> {
            item.setUseTime(item.getUseTime() + 1);
            updateUseTime(item);
            loadItems();
        });

        // Long press to show options
        row.setOnLongClickListener(v -> {
            showItemOptions(item);
            return true;
        });

        // Add to correct section container
        switch (item.getSection()) {
            case "frozen":
                containerFrozen.addView(row);
                break;
            case "fridge":
                containerFridge.addView(row);
                break;
            case "dry":
                containerDry.addView(row);
                break;
            //case "needBuy":
            //    containerNeedBuy.addView(row); break;
        }
    }

    /** update only useTime in Firestore */
    private void updateUseTime(FridgeItem item) {
        db.collection("fridgeItems").document(item.getId())
                .update("useTime", item.getUseTime())
                .addOnFailureListener(e ->
                        Toast.makeText(this, "Failed to update useTime", Toast.LENGTH_SHORT).show()
                );
    }

    /** clear all section */
    private void clearAllSections() {
        containerFrozen.removeAllViews();
        containerFridge.removeAllViews();
        containerDry.removeAllViews();
        //containerNeedBuy.removeAllViews();
    }

    /** long press ingredients */
    private void showItemOptions(FridgeItem item) {
        String[] options;
        if ("needBuy".equals(item.getSection())) {
            options = new String[]{getString(R.string.item_chg), getString(R.string.item_delete), getString(R.string.item_buy)};
        } else {
            //options = new String[]{getString(R.string.item_chg), getString(R.string.item_delete), getString(R.string.item_usedUp)};
            options = new String[]{getString(R.string.item_chg), getString(R.string.item_delete),getString(R.string.item_need_buy) };
        }

        new AlertDialog.Builder(this)
                .setTitle(item.getName())
                .setItems(options, (d, which) -> {
                    if (which == 0) {
                        editItem(item);
                    } else if (which == 1) {
                        deleteItem(item);
                    }
                    else if (which == 2) {
                        addToGroceryList(item);
                    }
                }).show();
    }

    /** add ingredients */
    private void addItemDialog(String section) {
        FridgeDialogHelper.showAddDialog(this, section, userId, db, null, 1, this::loadItems);
    }

    /** edit details of ingredients */
    private void editItem(FridgeItem item) {
        FridgeDialogHelper.showEditDialog(this, item, db, this::loadItems);
    }

    /** buy then store to fridge */
    /*
    private void markAsBought(FridgeItem item) {
        FridgeDialogHelper.showMarkAsBoughtDialog(this, item, userId, db, this::loadItems);
    }
    */
    /** Delete */
    private void deleteItem(FridgeItem item) {
        db.collection("fridgeItems").document(item.getId())
                .delete()
                .addOnSuccessListener(unused -> loadItems());
    }

    /** move to need Buy if used up */

    /*
    private void moveToNeedBuy(FridgeItem item) {
        item.setSection("needBuy");
        item.setUserId(userId);
        db.collection("fridgeItems").document(item.getId())
                .set(item)
                .addOnSuccessListener(unused -> loadItems());
    }
    */

    /** color logic including useTime */
    private void applyColorByDate(TextView tv, TextView exp, long purchaseDate, Long bestBeforeDate, int useTime) {
        if (useTime == 0) {
            tv.setTextColor(Color.GRAY); // greyed out
            return;
        }

        long now = System.currentTimeMillis();
        long daysSincePurchase = (now - purchaseDate) / (1000 * 60 * 60 * 24);

        if (bestBeforeDate != null && bestBeforeDate > 0) {
            long daysLeft = (bestBeforeDate - now) / (1000 * 60 * 60 * 24);
            if (daysLeft <= 3) {
                exp.setTextColor(Color.parseColor("#C62828")); // red
                return;
            }
        }

        if (daysSincePurchase <= 7) {
            exp.setTextColor(Color.parseColor("#388E3C")); // green
        } else {
            exp.setTextColor(Color.parseColor("#FFA500")); // orange
        }
    }

    private void addToGroceryList(FridgeItem item) {
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        String userId = this.userId;

        // Reference to the user's grocery list document
        DocumentReference docRef = db.collection("groceryLists").document(userId);

        // Create the new item map
        Map<String, Object> newItem = new HashMap<>();
        newItem.put("name", item.getName());
        newItem.put("checked", false);

        // Add to the existing array "items"
        docRef.update("items", FieldValue.arrayUnion(newItem))
                .addOnSuccessListener(aVoid -> {
                    Toast.makeText(this, "Added to grocery list", Toast.LENGTH_SHORT).show();
                })
                .addOnFailureListener(e -> {
                    // If document doesn't exist yet, create it
                    Map<String, Object> data = new HashMap<>();
                    List<Map<String, Object>> items = new ArrayList<>();
                    items.add(newItem);
                    data.put("items", items);
                    docRef.set(data)
                            .addOnSuccessListener(v -> Toast.makeText(this, "Added to grocery list", Toast.LENGTH_SHORT).show())
                            .addOnFailureListener(err -> Toast.makeText(this, "Failed: " + err.getMessage(), Toast.LENGTH_SHORT).show());
                });
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if (requestCode == FridgeDialogHelper.IMAGE_PICK_CODE && resultCode == RESULT_OK && data != null && data.getData() != null) {
            Uri imageUri = data.getData();
            getSharedPreferences("TempFridgeImage", Context.MODE_PRIVATE)
                    .edit()
                    .putString("lastUri", imageUri.toString())
                    .apply();
        }
    }

}
