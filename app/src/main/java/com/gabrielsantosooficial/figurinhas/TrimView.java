package com.gabrielsantosooficial.figurinhas;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

import java.util.List;

/**
 * Editor de trecho: faixa de miniaturas do vídeo com duas alças
 * arrastáveis (início/fim), janela máxima de 10 segundos.
 */
class TrimView extends View {

    interface Listener {
        void onTrimChanged(long startMs, long endMs, boolean finished);
    }

    private long durationMs = 1000;
    private long startMs = 0;
    private long endMs = 1000;
    private List<Bitmap> thumbs;
    private Listener listener;
    private int dragging; // 1 início, 2 fim, 3 janela

    TrimView(Context context) {
        super(context);
    }

    void setListener(Listener listener) { this.listener = listener; }

    void setVideo(long durationMs, List<Bitmap> thumbs) {
        this.durationMs = Math.max(1000, durationMs);
        this.thumbs = thumbs;
        this.startMs = 0;
        this.endMs = Math.min(this.durationMs, 5000);
        invalidate();
        notifyListener(false);
    }

    /** Ajuste fino/programatico do trecho (botoes 3s/5s/10s e +/-). */
    void setRange(long newStartMs, long newEndMs) {
        startMs = Math.max(0, Math.min(newStartMs, durationMs - 500));
        endMs = Math.max(startMs + 500, Math.min(newEndMs, durationMs));
        if (endMs - startMs > 10000) endMs = startMs + 10000;
        invalidate();
        notifyListener(true);
    }

    void setWindowLength(long lengthMs) {
        long length = Math.max(500, Math.min(10000, lengthMs));
        long start = startMs;
        if (start + length > durationMs) start = Math.max(0, durationMs - length);
        setRange(start, start + length);
    }

    long getDurationMs() { return durationMs; }

    long getStartMs() { return startMs; }
    long getEndMs() { return endMs; }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = MeasureSpec.getSize(widthMeasureSpec);
        setMeasuredDimension(width, (int) (width * 0.24f));
    }

    private float xFor(long ms) {
        return getWidth() * (ms / (float) durationMs);
    }

    private long msFor(float x) {
        return Math.max(0, Math.min(durationMs, (long) (durationMs * x / getWidth())));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        RectF track = new RectF(0, 8, w, h - 8);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(Color.parseColor("#EBEBEB"));
        canvas.drawRoundRect(track, 18f, 18f, paint);
        if (thumbs != null && !thumbs.isEmpty()) {
            float cellW = w / thumbs.size();
            for (int i = 0; i < thumbs.size(); i++) {
                Bitmap thumb = thumbs.get(i);
                if (thumb == null) continue;
                Rect src = new Rect(0, 0, thumb.getWidth(), thumb.getHeight());
                RectF dst = new RectF(i * cellW, 8, (i + 1) * cellW, h - 8);
                canvas.drawBitmap(thumb, src, dst, paint);
            }
        }
        float sx = xFor(startMs);
        float ex = xFor(endMs);
        // escurece fora da janela
        paint.setColor(Color.parseColor("#99000000"));
        canvas.drawRect(0, 8, sx, h - 8, paint);
        canvas.drawRect(ex, 8, w, h - 8, paint);
        // janela
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(6f);
        paint.setColor(Color.parseColor("#A45BFF"));
        canvas.drawRoundRect(new RectF(sx, 8, ex, h - 8), 18f, 18f, paint);
        paint.setStyle(Paint.Style.FILL);
        // alças
        drawHandle(canvas, sx, h);
        drawHandle(canvas, ex, h);
        // duração
        paint.setColor(Color.WHITE);
        paint.setTextSize(34f);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setFakeBoldText(true);
        String label = String.format(java.util.Locale.US, "%.1fs", (endMs - startMs) / 1000f);
        canvas.drawText(label, (sx + ex) / 2f, h / 2f + 12f, paint);
    }

    private void drawHandle(Canvas canvas, float x, float h) {
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(Color.parseColor("#128C7E"));
        float handleW = 26f;
        canvas.drawRoundRect(new RectF(x - handleW / 2f, 0, x + handleW / 2f, h),
                13f, 13f, paint);
        paint.setColor(Color.WHITE);
        paint.setStrokeWidth(5f);
        canvas.drawLine(x - 5f, h / 2f - 18f, x - 5f, h / 2f + 18f, paint);
        canvas.drawLine(x + 5f, h / 2f - 18f, x + 5f, h / 2f + 18f, paint);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        float x = event.getX();
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: {
                float sx = xFor(startMs);
                float ex = xFor(endMs);
                float threshold = getWidth() * 0.09f;
                if (Math.abs(x - sx) < threshold) dragging = 1;
                else if (Math.abs(x - ex) < threshold) dragging = 2;
                else if (x > sx && x < ex) dragging = 3;
                else dragging = x < sx ? 1 : 2;
                move(x);
                break;
            }
            case MotionEvent.ACTION_MOVE:
                move(x);
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                dragging = 0;
                notifyListener(true);
                performClick();
                break;
            default:
                break;
        }
        return true;
    }

    private float lastWindowX;

    private void move(float x) {
        long ms = msFor(x);
        if (dragging == 1) {
            startMs = Math.min(ms, endMs - 500);
            if (endMs - startMs > 10000) endMs = startMs + 10000;
        } else if (dragging == 2) {
            endMs = Math.max(ms, startMs + 500);
            if (endMs - startMs > 10000) startMs = endMs - 10000;
        } else if (dragging == 3) {
            long delta = msFor(x) - msFor(lastWindowX);
            long length = endMs - startMs;
            startMs = Math.max(0, Math.min(durationMs - length, startMs + delta));
            endMs = startMs + length;
        }
        lastWindowX = x;
        startMs = Math.max(0, startMs);
        endMs = Math.min(durationMs, endMs);
        invalidate();
        notifyListener(false);
    }

    private void notifyListener(boolean finished) {
        if (listener != null) listener.onTrimChanged(startMs, endMs, finished);
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }
}
