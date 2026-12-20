package com.gabrielsantosooficial.figurinhas;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

/**
 * Editor quadrado: arrastar/pinça enquadra a mídia; textos e emojis
 * (Overlay) podem ser arrastados, e a pinça sobre um item muda o
 * tamanho dele. Cantos arredondados, fundo xadrez de transparência.
 */
class CropView extends View {

    private Bitmap bitmap;
    private final Matrix matrix = new Matrix();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final ScaleGestureDetector scaleDetector;
    final List<Overlay> overlays = new ArrayList<>();
    Overlay selected;
    private float lastX, lastY;
    private boolean draggingMedia;
    private Overlay draggingOverlay;

    CropView(Context context) {
        super(context);
        scaleDetector = new ScaleGestureDetector(context,
                new ScaleGestureDetector.SimpleOnScaleGestureListener() {
                    @Override
                    public boolean onScale(ScaleGestureDetector detector) {
                        float factor = detector.getScaleFactor();
                        if (selected != null && draggingOverlay == selected) {
                            selected.size = Math.max(0.04f,
                                    Math.min(0.45f, selected.size * factor));
                        } else {
                            matrix.postScale(factor, factor,
                                    detector.getFocusX(), detector.getFocusY());
                        }
                        invalidate();
                        return true;
                    }
                });
    }

    void setBitmap(Bitmap newBitmap, boolean keepTransform) {
        bitmap = newBitmap;
        if (!keepTransform) resetTransform();
        invalidate();
    }

    Bitmap getBitmap() { return bitmap; }

    void addOverlay(Overlay overlay) {
        overlays.add(overlay);
        selected = overlay;
        invalidate();
    }

    void removeSelected() {
        if (selected != null) {
            overlays.remove(selected);
            selected = null;
            invalidate();
        }
    }

    private void resetTransform() {
        matrix.reset();
        if (bitmap == null || getWidth() == 0) return;
        float scale = Math.max((float) getWidth() / bitmap.getWidth(),
                (float) getHeight() / bitmap.getHeight());
        float dx = (getWidth() - bitmap.getWidth() * scale) / 2f;
        float dy = (getHeight() - bitmap.getHeight() * scale) / 2f;
        matrix.postScale(scale, scale);
        matrix.postTranslate(dx, dy);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (bitmap != null && oldw == 0) resetTransform();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = MeasureSpec.getSize(widthMeasureSpec);
        setMeasuredDimension(width, width);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        Path clip = new Path();
        clip.addRoundRect(new RectF(0, 0, w, w), 36f, 36f, Path.Direction.CW);
        canvas.save();
        canvas.clipPath(clip);
        // xadrez de transparência
        Paint checker = new Paint();
        float cell = w / 12f;
        for (int i = 0; i < 12; i++) {
            for (int j = 0; j < 12; j++) {
                checker.setColor((i + j) % 2 == 0
                        ? Color.parseColor("#F5F5F5") : Color.parseColor("#E0E0E0"));
                canvas.drawRect(i * cell, j * cell, (i + 1) * cell, (j + 1) * cell, checker);
            }
        }
        if (bitmap != null) {
            canvas.drawBitmap(bitmap, matrix, paint);
        } else {
            Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            textPaint.setColor(Color.parseColor("#757575"));
            textPaint.setTextAlign(Paint.Align.CENTER);
            textPaint.setTextSize(38f);
            canvas.drawText("Escolha um vídeo", w / 2f, w / 2f + 50f, textPaint);
        }
        for (Overlay overlay : overlays) {
            overlay.draw(canvas, w);
            if (overlay == selected) {
                Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
                ring.setColor(Color.parseColor("#128C7E"));
                ring.setStyle(Paint.Style.STROKE);
                ring.setStrokeWidth(4f);
                ring.setPathEffect(new android.graphics.DashPathEffect(
                        new float[]{14f, 10f}, 0f));
                float r = Math.max(0.09f, overlay.size * 0.95f) * w;
                canvas.drawCircle(overlay.x * w, overlay.y * w, r, ring);
            }
        }
        canvas.restore();
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        scaleDetector.onTouchEvent(event);
        float w = Math.max(1, getWidth());
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: {
                lastX = event.getX();
                lastY = event.getY();
                float fx = event.getX() / w;
                float fy = event.getY() / w;
                draggingOverlay = null;
                for (int i = overlays.size() - 1; i >= 0; i--) {
                    if (overlays.get(i).hit(fx, fy)) {
                        draggingOverlay = overlays.get(i);
                        selected = draggingOverlay;
                        break;
                    }
                }
                draggingMedia = draggingOverlay == null;
                invalidate();
                break;
            }
            case MotionEvent.ACTION_MOVE:
                if (event.getPointerCount() == 1) {
                    float dx = event.getX() - lastX;
                    float dy = event.getY() - lastY;
                    if (draggingOverlay != null) {
                        draggingOverlay.x = clamp01(draggingOverlay.x + dx / w);
                        draggingOverlay.y = clamp01(draggingOverlay.y + dy / w);
                    } else if (draggingMedia) {
                        matrix.postTranslate(dx, dy);
                    }
                    lastX = event.getX();
                    lastY = event.getY();
                    invalidate();
                }
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                draggingMedia = false;
                draggingOverlay = null;
                performClick();
                break;
            default:
                break;
        }
        return true;
    }

    private static float clamp01(float v) {
        return Math.max(0.02f, Math.min(0.98f, v));
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }

    /** Matriz imagem original -> quadrado 512x512. */
    Matrix getMatrixFor512() {
        Matrix result = new Matrix(matrix);
        float factor = 512f / Math.max(1, getWidth());
        result.postScale(factor, factor);
        return result;
    }
}
