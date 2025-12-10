package com.example.todayeatwhat;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;

import java.util.List;

public class LuckyWheelView extends View {

    private List<String> items;
    private Paint paint;
    private int rotationAngle = 0;

    public LuckyWheelView(Context context) {
        super(context);
        init();
    }

    public LuckyWheelView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public LuckyWheelView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setTextSize(40);
    }

    // 设置转盘选项
    public void setItems(List<String> items) {
        this.items = items;
        invalidate();
    }

    // 设置旋转角度
    public void setRotationAngle(int angle) {
        this.rotationAngle = angle;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        int width = getWidth();
        int height = getHeight();
        int radius = Math.min(width, height) / 2 - 50;
        canvas.translate(width / 2f, height / 2f);
        canvas.rotate(rotationAngle);

        if (items == null || items.isEmpty()) {
            // 没有选项时，全灰色
            paint.setColor(Color.LTGRAY);
            canvas.drawCircle(0, 0, radius, paint);
            paint.setColor(Color.BLACK);
            paint.setTextAlign(Paint.Align.CENTER);
            canvas.drawText("暂无食物", 0, 0, paint);
            return;
        }

        int itemCount = items.size();
        float sweepAngle = 360f / itemCount;

        int[] colors = {
                Color.parseColor("#FFCDD2"), // 红
                Color.parseColor("#F8BBD0"), // 粉
                Color.parseColor("#E1BEE7"), // 紫
                Color.parseColor("#D1C4E9"), // 深紫
                Color.parseColor("#C5CAE9"), // 蓝
                Color.parseColor("#BBDEFB"), // 浅蓝
                Color.parseColor("#B3E5FC"), // 蓝青
                Color.parseColor("#B2EBF2"), // 青
                Color.parseColor("#B2DFDB"), // 浅绿
                Color.parseColor("#C8E6C9")  // 绿色
        };

        for (int i = 0; i < itemCount; i++) {
            // 扇区颜色循环
            paint.setColor(colors[i % colors.length]);

            canvas.drawArc(-radius, -radius, radius, radius, i * sweepAngle, sweepAngle, true, paint);

            // 绘制文字
            paint.setColor(Color.BLACK);
            float textAngle = i * sweepAngle + sweepAngle / 2;
            double rad = Math.toRadians(textAngle);
            float x = (float) (radius / 1.5 * Math.cos(rad));
            float y = (float) (radius / 1.5 * Math.sin(rad));
            canvas.drawText(items.get(i), x, y, paint);
        }

    }
}
