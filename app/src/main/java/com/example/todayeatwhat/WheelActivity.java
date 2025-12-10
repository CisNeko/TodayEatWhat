package com.example.todayeatwhat;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import android.animation.Animator;
import android.animation.ObjectAnimator;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.Toast;

import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class WheelActivity extends AppCompatActivity {

    EditText edtFood;
    Button btnSpin;
    LuckyWheelView luckyWheel;

    List<String> foodList;
    FirebaseFirestore db;
    Random random = new Random();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_wheel);

        edtFood = findViewById(R.id.edtFood);
        btnSpin = findViewById(R.id.btnSpin);
        luckyWheel = findViewById(R.id.luckyWheel);

        foodList = new ArrayList<>();
        db = FirebaseFirestore.getInstance();

        ImageButton btnBack = findViewById(R.id.btnBack);
        btnBack.setOnClickListener(v -> finish());

        // 初始转盘显示（灰色）
        luckyWheel.setItems(foodList);

        // 加载 Firebase 食谱
        //loadRecipesFromFirebase();

        edtFood.addTextChangedListener(new android.text.TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}

            @Override
            public void afterTextChanged(android.text.Editable s) {
                updateWheelItems(s.toString());
            }
        });


        // 点击转盘旋转
        btnSpin.setOnClickListener(v -> {
            // 1. 获取 EditText 文本
            String input = edtFood.getText().toString().trim();
            if (TextUtils.isEmpty(input)) {
                Toast.makeText(this, getString(R.string.must_enter_wheel_item), Toast.LENGTH_SHORT).show();
                return;
            }

            // 2. 按行分割，每行一个选项
            String[] items = input.split("\\r?\\n"); // 支持 Windows/Linux 换行
            foodList.clear();
            for (String item : items) {
                item = item.trim();
                if (!item.isEmpty()) {
                    foodList.add(item);
                }
            }

            if (foodList.isEmpty()) {
                Toast.makeText(this, getString(R.string.must_choose_wheel_item), Toast.LENGTH_SHORT).show();
                return;
            }

            // 3. 更新转盘
            luckyWheel.setItems(foodList);

            // 4. 开始旋转
            spinWheel();
        });

        findViewById(R.id.luckyWheel).setOnClickListener(v -> spinWheel());
    }

    /*private void loadRecipesFromFirebase() {
        db.collection("recipes")
                .get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    for (QueryDocumentSnapshot doc : queryDocumentSnapshots) {
                        String name = doc.getString("Name"); // Firestore 字段首字母大写
                        if (name != null) {
                            foodList.add(name);
                        }
                    }
                    luckyWheel.setItems(foodList); // 更新转盘
                    Toast.makeText(this, "已加载 " + foodList.size() + " 个食谱", Toast.LENGTH_SHORT).show();
                })
                .addOnFailureListener(e ->
                        Toast.makeText(this, "加载食谱失败: " + e.getMessage(), Toast.LENGTH_SHORT).show()
                );
    }*/

    private void spinWheel() {
        boolean hasOption = !foodList.isEmpty();
        int itemsCount = hasOption ? foodList.size() : 0; // 没有选项不转
        int index = hasOption ? random.nextInt(itemsCount) : 0;
        String result = hasOption ? foodList.get(index) : "no option";

        float degreesPerItem = 360f / itemsCount;

        // 随机圈数 + 小数
        double randomCircles = 5 + random.nextDouble() * 4; // 5~9圈
        float targetDegree = (float)(randomCircles * 360 + index * degreesPerItem);

        if(hasOption) {
            ObjectAnimator animator = ObjectAnimator.ofFloat(findViewById(R.id.luckyWheel),
                    "rotation", 0f, targetDegree);
            animator.setDuration(4000); // 4秒动画
            animator.setInterpolator(new DecelerateInterpolator()); // 减速动画

            animator.addListener(new Animator.AnimatorListener() {
                @Override public void onAnimationStart(Animator animation) {}
                @Override public void onAnimationEnd(Animator animation) {
                    if (hasOption) {
                        new AlertDialog.Builder(WheelActivity.this)
                                .setTitle(getString(R.string.spin_title))
                                .setMessage(getString(R.string.tv_spin_result) + result)
                                .setPositiveButton(getString(R.string.bt_spin_result), null)
                                .show();
                    }
                }
                @Override public void onAnimationCancel(Animator animation) {}
                @Override public void onAnimationRepeat(Animator animation) {}
            });

            animator.start();
        }
    }

    private void updateWheelItems(String input) {
        foodList.clear();
        if (!input.isEmpty()) {
            String[] lines = input.split("\\r?\\n"); // 按行分割
            for (String line : lines) {
                line = line.trim();
                if (!line.isEmpty()) {
                    foodList.add(line);
                }
            }
        }

        // 更新转盘
        luckyWheel.setItems(foodList);
    }

}
