package com.example.spaceshootergame;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;

public class Bullet {
    public float x, y;
    public float r;
    public float vy;
    public int damage;

    public Bullet(float x, float y, float r, float vy, int damage) {
        this.x = x;
        this.y = y;
        this.r = r;
        this.vy = vy;
        this.damage = damage;
    }

    public RectF rect() {
        return new RectF(x - r, y - r, x + r, y + r);
    }

    public void update(float dt) {
        y += vy * dt;
    }

    public void draw(Canvas c, Paint p) {
        c.drawCircle(x, y, r, p);
    }
}

