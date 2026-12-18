package com.instinct.baby;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.view.View;

/* صور عالية التباين بتتحرك ببطء شديد: مفيش وميض ولا تغيير مفاجئ. */
public class DriftView extends View {

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private long startedAt = System.currentTimeMillis();
    private float dim = 1f;

    public DriftView(Context context) {
        super(context);
        setBackgroundColor(Color.BLACK);
        paint.setStyle(Paint.Style.FILL);
    }

    public void setDim(float value) {
        dim = Math.max(0.05f, Math.min(1f, value));
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;
        float t = (System.currentTimeMillis() - startedAt) / 1000f;
        canvas.drawColor(Color.BLACK);

        float minSide = Math.min(w, h);

        /* دايرة بيضا كبيرة — دورة ٢٦ ثانية. */
        float cx = w * (0.5f + 0.20f * (float) Math.sin(2 * Math.PI * t / 26.0));
        float cy = h * (0.44f + 0.15f * (float) Math.cos(2 * Math.PI * t / 31.0));
        paint.setColor(Color.WHITE);
        paint.setAlpha((int) (232 * dim));
        canvas.drawCircle(cx, cy, minSide * 0.24f, paint);

        /* حلقة رفيعة — دورة ٣٤ ثانية في اتجاه تاني. */
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(minSide * 0.012f);
        paint.setAlpha((int) (170 * dim));
        float rx = w * (0.5f + 0.24f * (float) Math.cos(2 * Math.PI * t / 34.0));
        float ry = h * (0.5f + 0.18f * (float) Math.sin(2 * Math.PI * t / 27.0));
        canvas.drawCircle(rx, ry, minSide * 0.33f, paint);

        /* نقطة حمرا صغيرة — دورة ٤٠ ثانية، حركة أبطأ من الباقي. */
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFFE53935);
        paint.setAlpha((int) (200 * dim));
        float px = w * (0.5f + 0.28f * (float) Math.sin(2 * Math.PI * t / 40.0 + 1.2f));
        float py = h * (0.5f + 0.22f * (float) Math.cos(2 * Math.PI * t / 44.0));
        canvas.drawCircle(px, py, minSide * 0.055f, paint);

        /* نقطة بيضا صغيرة تانية بتتحرك عكس الاتجاه. */
        paint.setColor(Color.WHITE);
        paint.setAlpha((int) (120 * dim));
        float qx = w * (0.5f + 0.26f * (float) Math.cos(2 * Math.PI * t / 47.0 + 2.4f));
        float qy = h * (0.5f + 0.24f * (float) Math.sin(2 * Math.PI * t / 38.0 + 0.6f));
        canvas.drawCircle(qx, qy, minSide * 0.03f, paint);

        postInvalidateDelayed(33);
    }
}
