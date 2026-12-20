package com.gabrielsantosooficial.figurinhas;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;

/** Texto ou emoji sobre a figurinha. Coordenadas em fração do quadrado (0..1). */
final class Overlay {
    String text;
    float x = 0.5f;        // centro, fração da largura
    float y = 0.82f;       // centro, fração da altura
    float size = 0.11f;    // altura da fonte, fração do quadrado
    float rotation = 0f;   // graus
    int color = Color.WHITE;
    boolean emoji;

    Overlay(String text, boolean emoji) {
        this.text = text;
        this.emoji = emoji;
    }

    void draw(Canvas canvas, float squarePx) {
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setTypeface(Typeface.DEFAULT_BOLD);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTextSize(size * squarePx);
        canvas.save();
        canvas.rotate(rotation, x * squarePx, y * squarePx);
        float baseline = y * squarePx - (paint.descent() + paint.ascent()) / 2f;
        if (!emoji) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(size * squarePx * 0.16f);
            paint.setStrokeJoin(Paint.Join.ROUND);
            paint.setColor(Color.BLACK);
            canvas.drawText(text, x * squarePx, baseline, paint);
            paint.setStyle(Paint.Style.FILL);
        }
        paint.setColor(color);
        canvas.drawText(text, x * squarePx, baseline, paint);
        canvas.restore();
    }

    boolean hit(float fx, float fy) {
        float dx = fx - x;
        float dy = fy - y;
        float radius = Math.max(0.09f, size * 0.9f);
        return dx * dx + dy * dy <= radius * radius * 2.2f;
    }
}
