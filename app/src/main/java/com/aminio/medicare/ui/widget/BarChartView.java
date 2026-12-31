package com.aminio.medicare.ui.widget;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Minimal dependency-free bar chart drawn on a Canvas. Each bar has a value and a
 * label; the chart auto-scales to the maximum value. Used for adherence / timeseries.
 */
public class BarChartView extends View {

    public static class Bar {
        public final String label;
        public final float value;
        public int color;
        public Bar(String label, float value, int color) { this.label = label; this.value = value; this.color = color; }
    }

    private final List<Bar> bars = new ArrayList<>();
    private final Paint barPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();

    private float topPaddingDp = 8f, bottomLabelDp = 18f;

    public BarChartView(Context ctx) { this(ctx, null); }
    public BarChartView(Context ctx, @Nullable AttributeSet attrs) { this(ctx, attrs, 0); }
    public BarChartView(Context ctx, @Nullable AttributeSet attrs, int defStyle) {
        super(ctx, attrs, defStyle);
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setColor(Color.parseColor("#64748b"));
        gridPaint.setColor(Color.parseColor("#e2e8f0"));
        gridPaint.setStrokeWidth(1f);
    }

    public void setBars(List<Bar> newBars) {
        bars.clear();
        if (newBars != null) bars.addAll(newBars);
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float density = getResources().getDisplayMetrics().density;
        float padTop = topPaddingDp * density;
        float labelH = bottomLabelDp * density;
        float w = getWidth(), h = getHeight();
        float chartBottom = h - labelH;

        float max = 1f;
        for (Bar b : bars) if (b.value > max) max = b.value;

        // baseline
        canvas.drawLine(0, chartBottom, w, chartBottom, gridPaint);

        if (bars.isEmpty()) return;
        float slot = w / bars.size();
        float barW = slot * 0.55f;
        textPaint.setTextSize(11f * density);

        for (int i = 0; i < bars.size(); i++) {
            Bar b = bars.get(i);
            float barH = (chartBottom - padTop) * (b.value / max);
            float left = i * slot + (slot - barW) / 2f;
            float top = chartBottom - barH;
            rect.set(left, top, left + barW, chartBottom);
            barPaint.setColor(b.color);
            canvas.drawRoundRect(rect, 6f * density, 6f * density, barPaint);
            canvas.drawText(b.label, left + barW / 2f, h - 4f * density, textPaint);
        }
    }
}
