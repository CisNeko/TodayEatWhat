package com.example.todayeatwhat;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.SpannableString;
import android.text.style.StrikethroughSpan;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class GroceryList extends AppCompatActivity {

    private LinearLayout listContainer;
    private EditText etNewItem;
    private View loadingOverlay;
    private FirebaseFirestore db;
    private String userId;

    // Store row + checkbox together
    private final List<RowItem> itemRows = new ArrayList<>();

    // Row structure
    private static class RowItem {
        LinearLayout row;
        CheckBox checkBox;

        RowItem(LinearLayout row, CheckBox checkBox) {
            this.row = row;
            this.checkBox = checkBox;
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_grocery_list);

        listContainer = findViewById(R.id.listContainer);
        etNewItem = findViewById(R.id.etNewItem);
        loadingOverlay = findViewById(R.id.loadingOverlay);

        db = FirebaseFirestore.getInstance();
        userId = FirebaseAuth.getInstance().getCurrentUser() != null ?
                FirebaseAuth.getInstance().getCurrentUser().getUid() : "guest";

        ImageButton btnBack = findViewById(R.id.btnBack);
        btnBack.setOnClickListener(v -> {
            Intent intent = new Intent(GroceryList.this, FridgeActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
            startActivity(intent);
            finish();
        });

        etNewItem.setOnEditorActionListener((TextView v, int actionId, KeyEvent event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE ||
                    (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER
                            && event.getAction() == KeyEvent.ACTION_DOWN)) {
                addItem();
                return true;
            }
            return false;
        });

        loadItemsFromFirebase();
    }

    // --------------------------------------------------
    // LOAD ITEMS
    // --------------------------------------------------

    private void loadItemsFromFirebase() {
        showLoading(true);

        db.collection("groceryLists").document(userId)
                .get()
                .addOnSuccessListener(snapshot -> {
                    showLoading(false);

                    if (snapshot.exists()) {
                        List<Map<String, Object>> items =
                                (List<Map<String, Object>>) snapshot.get("items");

                        if (items != null) {
                            for (Map<String, Object> item : items) {
                                String name = (String) item.get("name");
                                boolean checked = item.get("checked") != null && (Boolean) item.get("checked");
                                addItemToUI(name, checked, false);
                            }
                            sortList();
                        }
                    }
                })
                .addOnFailureListener(e -> {
                    showLoading(false);
                    Toast.makeText(this, "Failed to load items", Toast.LENGTH_SHORT).show();
                });
    }

    // --------------------------------------------------
    // ADD NEW ITEM
    // --------------------------------------------------

    private void addItem() {
        String text = etNewItem.getText().toString().trim();
        if (text.isEmpty()) {
            Toast.makeText(this, "Please enter an item", Toast.LENGTH_SHORT).show();
            return;
        }
        for (RowItem item : itemRows) {
            String existing = (String) item.checkBox.getTag();
            if (existing.equalsIgnoreCase(text)) {
                Toast.makeText(this, "Item already exists", Toast.LENGTH_SHORT).show();
                return;
            }
        }

        addItemToUI(text, false, true);
        etNewItem.setText("");
    }

    // --------------------------------------------------
    // ADD ROW TO UI
    // --------------------------------------------------

    private void addItemToUI(String itemText, boolean checked, boolean saveToFirebase) {
        // ✅ Create row container
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(24, 16, 24, 16);
        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        rowParams.setMargins(0, 8, 0, 8); // spacing between rows
        row.setLayoutParams(rowParams);
        //row.setBackgroundResource(R.drawable.bg_list_item);
        row.setElevation(4f);

        // ✅ Checkbox
        CheckBox checkBox = new CheckBox(this);
        checkBox.setText(itemText);
        checkBox.setTag(itemText);
        checkBox.setTextSize(18);
        checkBox.setTextColor(Color.parseColor("#212121"));
        checkBox.setChecked(checked);
        checkBox.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        applyStrikethrough(checkBox, checked);

        checkBox.setOnCheckedChangeListener((btn, isChecked) -> {
            applyStrikethrough(checkBox, isChecked);
            sortList();
            saveItemsToFirebase();
        });

        // ✅ Delete button
        TextView deleteBtn = new TextView(this);
        deleteBtn.setText("✕");
        deleteBtn.setTextSize(16);
        deleteBtn.setTextColor(Color.WHITE);
        deleteBtn.setPadding(20, 10, 20, 10);
        deleteBtn.setBackgroundResource(R.drawable.bg_delete_btn);

        deleteBtn.setOnClickListener(v -> {
            itemRows.removeIf(item -> item.row == row);
            sortList();
            saveItemsToFirebase();
        });

        // ✅ Attach checkbox + delete button to row
        row.addView(checkBox);
        row.addView(deleteBtn);

        // ✅ Add row to item list (not to listContainer directly!)
        itemRows.add(new RowItem(row, checkBox));

        // ✅ Let sortList handle adding to UI
        sortList();

        // ✅ Save to Firebase if needed
        if (saveToFirebase) saveItemsToFirebase();
    }

    // --------------------------------------------------
    // STRIKETHROUGH
    // --------------------------------------------------

    private void applyStrikethrough(CheckBox checkBox, boolean isChecked) {
        String raw = (String) checkBox.getTag();

        SpannableString str = new SpannableString(raw);

        if (isChecked) {
            str.setSpan(new StrikethroughSpan(), 0, raw.length(), 0);
        }

        checkBox.setText(str);
    }

    // --------------------------------------------------
    // SORT ITEMS
    // --------------------------------------------------

    private void sortList() {
        listContainer.removeAllViews();

        List<RowItem> unchecked = new ArrayList<>();
        List<RowItem> checked = new ArrayList<>();

        for (RowItem item : itemRows) {
            if (item.checkBox.isChecked()) checked.add(item);
            else unchecked.add(item);
        }

        // Add unchecked items first
        for (RowItem item : unchecked) listContainer.addView(item.row);

        // Add Done header
        if (!checked.isEmpty()) {
            TextView doneHeader = new TextView(this);
            doneHeader.setText("Done");
            doneHeader.setTextSize(14);
            doneHeader.setTypeface(null, Typeface.BOLD_ITALIC);
            doneHeader.setTextColor(Color.parseColor("#757575"));
            doneHeader.setPadding(16, 24, 0, 8);
            listContainer.addView(doneHeader);
        }

        // Add checked items
        for (RowItem item : checked) listContainer.addView(item.row);
    }

    // --------------------------------------------------
    // SAVE TO FIREBASE
    // --------------------------------------------------

    private void saveItemsToFirebase() {
        List<Map<String, Object>> items = new ArrayList<>();

        for (RowItem item : itemRows) {
            Map<String, Object> map = new HashMap<>();
            map.put("name", (String) item.checkBox.getTag());
            map.put("checked", item.checkBox.isChecked());
            items.add(map);
        }

        Map<String, Object> data = new HashMap<>();
        data.put("items", items);

        db.collection("groceryLists").document(userId)
                .set(data)
                .addOnFailureListener(e ->
                        Toast.makeText(this, "Failed to save items", Toast.LENGTH_SHORT).show());
    }

    // --------------------------------------------------
    // LOADING OVERLAY
    // --------------------------------------------------

    private void showLoading(boolean show) {
        loadingOverlay.setVisibility(show ? View.VISIBLE : View.GONE);
    }
}
