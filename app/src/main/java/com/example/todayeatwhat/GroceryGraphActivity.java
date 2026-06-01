package com.example.todayeatwhat;

import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.icu.util.Calendar;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;

import androidx.appcompat.app.AppCompatActivity;

import com.github.mikephil.charting.charts.LineChart;
import com.github.mikephil.charting.components.XAxis;
import com.github.mikephil.charting.components.YAxis;
import com.github.mikephil.charting.data.*;
import com.github.mikephil.charting.formatter.ValueFormatter;
import com.github.mikephil.charting.highlight.Highlight;
import com.github.mikephil.charting.interfaces.datasets.ILineDataSet;
import com.github.mikephil.charting.listener.OnChartValueSelectedListener;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.*;

import java.text.SimpleDateFormat;
import java.util.*;

public class GroceryGraphActivity extends AppCompatActivity {

    FirebaseFirestore db;
    String userId = FirebaseAuth.getInstance().getUid();
    private Spinner spinnerMonth;
    private LinearLayout itemContainer;
    private LineChart lineChart;
    private TableLayout tableLayout;
    private LinearLayout chartContainer, tableContainer;
    private ImageButton btnToggleView;
    private FloatingActionButton fabAddItem;

    private boolean isGraphView = true;
    private int selectedMonth = -1;
    private List<PriceHistoryItem> allItems = new ArrayList<>();
    private Set<String> selectedItems = new HashSet<>();
    private Map<String, List<PriceHistoryItem>> itemMap = new HashMap<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_grocery_graph);

        spinnerMonth = findViewById(R.id.spinnerMonth);
        itemContainer = findViewById(R.id.itemContainer);
        lineChart = findViewById(R.id.lineChart);
        chartContainer = findViewById(R.id.chartContainer);
        tableContainer = findViewById(R.id.tableContainer);
        tableLayout = findViewById(R.id.tableLayout);
        btnToggleView = findViewById(R.id.btnToggleView);
        fabAddItem = findViewById(R.id.fabAddItem);



        db = FirebaseFirestore.getInstance();

        setupMonthSpinner();
        setupToggle();
        setupChart();

        fabAddItem.setOnClickListener(v -> showAddDialog());

        findViewById(R.id.btnBack).setOnClickListener(v -> {
            startActivity(new Intent(this, FridgeActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK));
            finish();
        });

        loadData();
    }

    // Toggle chart/table
    private void setupToggle() {
        btnToggleView.setOnClickListener(v -> {
            isGraphView = !isGraphView;
            if (isGraphView) {
                chartContainer.setVisibility(View.VISIBLE);
                tableContainer.setVisibility(View.GONE);
                btnToggleView.setImageResource(R.drawable.ic_table);
            } else {
                chartContainer.setVisibility(View.GONE);
                tableContainer.setVisibility(View.VISIBLE);
                btnToggleView.setImageResource(R.drawable.ic_graph);
                refreshTable();
            }
        });
    }

    // Month filter
    private void setupMonthSpinner() {
        String[] months = {
                getString(R.string.all),
                getString(R.string.January),
                getString(R.string.February),
                getString(R.string.March),
                getString(R.string.April),
                getString(R.string.May),
                getString(R.string.June),
                getString(R.string.July),
                getString(R.string.August),
                getString(R.string.September),
                getString(R.string.October),
                getString(R.string.November),
                getString(R.string.December)
        };
        spinnerMonth.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, months));
        spinnerMonth.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> p, View v, int pos, long id) {
                selectedMonth = pos - 1;
                refreshChart();
                if(!isGraphView) refreshTable();
            }
            public void onNothingSelected(AdapterView<?> p) {}
        });
    }

    // Load data from Firestore
    private void loadData() {
        db.collection("priceHistory")
                .whereEqualTo("userId", userId)
                .get()
                .addOnSuccessListener(query -> {
                    allItems.clear();
                    for (QueryDocumentSnapshot doc : query) {
                        try {
                            String id = doc.getId();
                            String name = doc.getString("itemName");
                            Double price = doc.getDouble("price");
                            Object dateObj = doc.get("purchaseDate");
                            long ts = dateObj instanceof Number ? ((Number) dateObj).longValue() :
                                    new SimpleDateFormat("dd/MM/yyyy").parse(dateObj.toString()).getTime();

                            PriceHistoryItem item = new PriceHistoryItem(id, name, price, ts);
                            allItems.add(item);
                        } catch (Exception ignored) {}
                    }
                    buildCheckboxes();
                    refreshChart();
                });
    }

    // Build category checkboxes
    private void buildCheckboxes() {
        itemContainer.removeAllViews();
        selectedItems.clear();
        itemMap.clear();
        Map<String,CheckBox> cbMap = new HashMap<>();

        CheckBox selectAll = new CheckBox(this);
        selectAll.setText(R.string.all);
        selectAll.setChecked(true);
        itemContainer.addView(selectAll);

        for (PriceHistoryItem item : allItems) {
            itemMap.computeIfAbsent(item.itemName, k -> new ArrayList<>()).add(item);

            if(cbMap.containsKey(item.itemName)) continue;
            CheckBox cb = new CheckBox(this);
            cb.setText(item.itemName);
            cb.setChecked(true);
            cbMap.put(item.itemName,cb);
            itemContainer.addView(cb);
            selectedItems.add(item.itemName);

            cb.setOnCheckedChangeListener((buttonView, isChecked) -> {
                if(isChecked) selectedItems.add(cb.getText().toString());
                else selectedItems.remove(cb.getText().toString());
                refreshChart();
                if(!isGraphView) refreshTable();
            });
        }

        selectAll.setOnCheckedChangeListener((buttonView, isChecked) -> {
            selectedItems.clear();
            for(CheckBox cb: cbMap.values()){
                cb.setChecked(isChecked);
                if(isChecked) selectedItems.add(cb.getText().toString());
            }
            refreshChart();
            if(!isGraphView) refreshTable();
        });
    }

    private boolean monthMatches(long ts,int m){
        Calendar c = Calendar.getInstance(); c.setTimeInMillis(ts);
        return c.get(Calendar.MONTH)==m;
    }

    // Refresh chart
    private void refreshChart() {
        ArrayList<ILineDataSet> dataSets = new ArrayList<>();
        int[] colors = {Color.RED, Color.BLUE, Color.GREEN, Color.MAGENTA};
        int i=0;

        for(String itemName : selectedItems){
            List<PriceHistoryItem> list = itemMap.get(itemName);
            if(list == null) continue;

            ArrayList<Entry> entries = new ArrayList<>();
            for(PriceHistoryItem p : list){
                if(selectedMonth==-1 || monthMatches(p.purchaseDate,selectedMonth)){
                    entries.add(new Entry(p.purchaseDate, p.price.floatValue()));
                }
            }

            Collections.sort(entries,(a,b)->Float.compare(a.getX(),b.getX()));

            LineDataSet ds = new LineDataSet(entries, itemName);
            ds.setColor(colors[i%colors.length]);
            ds.setCircleColor(colors[i%colors.length]);
            ds.setLineWidth(2f);
            ds.setCircleRadius(5f);
            ds.setDrawValues(false);
            ds.setMode(LineDataSet.Mode.CUBIC_BEZIER);
            dataSets.add(ds);
            i++;
        }

        LineData lineData = new LineData(dataSets);
        lineChart.setData(lineData);
        lineChart.invalidate();
    }

    // Setup chart
    private void setupChart() {
        lineChart.setTouchEnabled(true);
        lineChart.setDragEnabled(true);
        lineChart.setScaleEnabled(true);
        lineChart.setPinchZoom(true);
        lineChart.setDoubleTapToZoomEnabled(true);

        lineChart.setOnTouchListener((v, event) -> {
            v.getParent().requestDisallowInterceptTouchEvent(true);
            return false;
        });

        lineChart.getAxisRight().setEnabled(false);
        lineChart.getDescription().setEnabled(false);

        XAxis xAxis = lineChart.getXAxis();
        xAxis.setPosition(XAxis.XAxisPosition.BOTTOM);
        xAxis.setValueFormatter(new ValueFormatter() {
            SimpleDateFormat sdf = new SimpleDateFormat("dd/MM");
            @Override
            public String getFormattedValue(float value) {
                return sdf.format(new Date((long) value));
            }
        });

        YAxis yAxis = lineChart.getAxisLeft();
        yAxis.setGranularity(1f);

        lineChart.getViewPortHandler().setMaximumScaleX(5f);
        lineChart.getViewPortHandler().setMaximumScaleY(3f);
        lineChart.getViewPortHandler().setMinimumScaleX(1f);
        lineChart.getViewPortHandler().setMinimumScaleY(1f);

        lineChart.setDragDecelerationEnabled(true);
        lineChart.setDragDecelerationFrictionCoef(0.9f);

        lineChart.setOnChartValueSelectedListener(new OnChartValueSelectedListener() {
            @Override
            public void onValueSelected(Entry e, Highlight h) {
                showBubble(e,h);
            }
            @Override
            public void onNothingSelected() {}
        });
    }

    // Show tooltip bubble
    private void showBubble(Entry e, Highlight h){
        TextView tv = new TextView(this);
        tv.setText(lineChart.getData().getDataSetByIndex(h.getDataSetIndex()).getLabel() +
                "\nRM" + e.getY());
        tv.setTextColor(Color.WHITE);
        tv.setPadding(20, 12, 20, 12);
        tv.setBackgroundResource(R.drawable.bg_green_bubble);

        PopupWindow popup = new PopupWindow(tv,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, true);

        float[] pts = new float[]{e.getX(), e.getY()};
        lineChart.getTransformer(YAxis.AxisDependency.LEFT).pointValuesToPixel(pts);

        tv.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED);
        int popupWidth = tv.getMeasuredWidth();
        int popupHeight = tv.getMeasuredHeight();

        popup.showAtLocation(lineChart, Gravity.NO_GRAVITY,
                (int) pts[0] - popupWidth/2, (int) pts[1] - popupHeight - 20);

        tv.postDelayed(popup::dismiss, 2000);
    }

    // Table view
    private void refreshTable() {
        tableLayout.removeAllViews();
        TableRow header = new TableRow(this);
        String[] titles = {"Item","Price","Date","Actions"};
        for(String t: titles){
            TextView tv = new TextView(this);
            tv.setText(t); tv.setGravity(Gravity.CENTER);
            tv.setTextColor(Color.WHITE); tv.setPadding(12,12,12,12);
            header.addView(tv);
        }
        tableLayout.addView(header);

        for(String itemName : selectedItems){
            List<PriceHistoryItem> list = itemMap.get(itemName);
            if(list == null) continue;

            for(PriceHistoryItem item : list){
                if(selectedMonth==-1 || monthMatches(item.purchaseDate,selectedMonth)){
                    TableRow row = new TableRow(this);
                    TextView tvName = new TextView(this); tvName.setText(item.itemName); tvName.setPadding(10,10,10,10);
                    TextView tvPrice = new TextView(this); tvPrice.setText("RM"+item.price); tvPrice.setPadding(10,10,10,10);
                    TextView tvDate = new TextView(this); tvDate.setText(new SimpleDateFormat("dd/MM/yyyy").format(new Date(item.purchaseDate))); tvDate.setPadding(10,10,10,10);

                    LinearLayout actions = new LinearLayout(this); actions.setOrientation(LinearLayout.HORIZONTAL);
                    ImageButton btnEdit = new ImageButton(this); btnEdit.setImageResource(R.drawable.ic_edit); btnEdit.setBackgroundColor(Color.TRANSPARENT);
                    btnEdit.setOnClickListener(v->showEditDialog(item));
                    ImageButton btnDel = new ImageButton(this); btnDel.setImageResource(R.drawable.ic_delete); btnDel.setBackgroundColor(Color.TRANSPARENT);
                    btnDel.setOnClickListener(v->deleteItem(item));
                    actions.addView(btnEdit); actions.addView(btnDel);

                    row.addView(tvName); row.addView(tvPrice); row.addView(tvDate); row.addView(actions);
                    tableLayout.addView(row);
                }
            }
        }
    }

    // CRUD dialogs
    private void showAddDialog(){ showItemDialog(null); }
    private void showEditDialog(PriceHistoryItem item){ showItemDialog(item); }

    private void showItemDialog(PriceHistoryItem item){
        LinearLayout layout = new LinearLayout(this); layout.setOrientation(LinearLayout.VERTICAL);
        EditText etName = new EditText(this); etName.setHint("Item Name");
        EditText etPrice = new EditText(this); etPrice.setHint("Price"); etPrice.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL);
        EditText etDate = new EditText(this); etDate.setHint("dd/MM/yyyy"); etDate.setText(new SimpleDateFormat("dd/MM/yyyy").format(new Date()));

        if(item!=null){ etName.setText(item.itemName); etPrice.setText(item.price.toString());
            etDate.setText(new SimpleDateFormat("dd/MM/yyyy").format(new Date(item.purchaseDate)));
        }

        layout.addView(etName); layout.addView(etPrice); layout.addView(etDate);

        new AlertDialog.Builder(this)
                .setTitle(item==null?"Add Item":"Edit Item")
                .setView(layout)
                .setPositiveButton("Save",(dialog,which)->{
                    Map<String,Object> data = new HashMap<>();
                    data.put("itemName",etName.getText().toString());
                    data.put("price",Double.parseDouble(etPrice.getText().toString()));
                    try { data.put("purchaseDate", new SimpleDateFormat("dd/MM/yyyy").parse(etDate.getText().toString()).getTime()); } catch(Exception e){}

                    if(item==null){
                        data.put("userId",userId);
                        db.collection("priceHistory").add(data).addOnSuccessListener(docRef->{
                            PriceHistoryItem newItem = new PriceHistoryItem(docRef.getId(), (String)data.get("itemName"), (Double)data.get("price"), (Long)data.get("purchaseDate"));
                            allItems.add(newItem);
                            itemMap.computeIfAbsent(newItem.itemName,k->new ArrayList<>()).add(newItem);
                            buildCheckboxes();
                            refreshChart(); if(!isGraphView) refreshTable();
                        });
                    }else{
                        db.collection("priceHistory").document(item.id).update(data).addOnSuccessListener(a->{
                            item.itemName = (String)data.get("itemName");
                            item.price = (Double)data.get("price");
                            item.purchaseDate = (Long)data.get("purchaseDate");
                            buildCheckboxes();
                            refreshChart(); if(!isGraphView) refreshTable();
                        });
                    }
                }).setNegativeButton("Cancel",null).show();
    }

    private void deleteItem(PriceHistoryItem item){
        db.collection("priceHistory").document(item.id).delete().addOnSuccessListener(a->{
            allItems.remove(item);
            List<PriceHistoryItem> list = itemMap.get(item.itemName);
            if(list!=null) list.remove(item);
            buildCheckboxes();
            refreshChart(); if(!isGraphView) refreshTable();
        });
    }

    static class PriceHistoryItem {
        String id;
        String itemName;
        Double price;
        long purchaseDate;
        PriceHistoryItem(String id,String n,Double p,long d){ this.id=id; this.itemName=n; this.price=p; this.purchaseDate=d;}
    }
}