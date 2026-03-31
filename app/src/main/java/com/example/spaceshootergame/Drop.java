package com.example.spaceshootergame;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;

public class Drop {
    public enum Type { AMMO, GOLD }

    public final Type type;
    public float x, y;
    public float size;
    public float vy;
    public int amount;

    public Drop(Type type, float x, float y, float size, float vy, int amount) {
        this.type = type;
        this.x = x;
        this.y = y;
        this.size = size;
        this.vy = vy;
        this.amount = amount;
    }

    public RectF rect() {
        return new RectF(x, y, x + size, y + size);
    }

    public void update(float dt) {
        y += vy * dt;
    }

    public void draw(Canvas c, Paint p) {
        if (type == Type.AMMO) {
            p.setColor(0xFF90CAF9);
            c.drawRoundRect(rect(), size * 0.2f, size * 0.2f, p);
            p.setColor(0xFF0D47A1);
            p.setStrokeWidth(Math.max(2f, size * 0.1f));
            p.setStyle(Paint.Style.STROKE);
            c.drawRoundRect(rect(), size * 0.2f, size * 0.2f, p);
            p.setStyle(Paint.Style.FILL);
        } else {
            p.setColor(0xFFFFD54F);
            c.drawOval(rect(), p);
            p.setColor(0xFF6D4C41);
            p.setStrokeWidth(Math.max(2f, size * 0.08f));
            p.setStyle(Paint.Style.STROKE);
            c.drawOval(rect(), p);
            p.setStyle(Paint.Style.FILL);
        }
    }
}

