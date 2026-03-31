package com.example.spaceshootergame;

import android.graphics.Canvas;
import android.graphics.Paint;

public class Particle {
    public float x, y;
    public float vx, vy;
    public float r;
    public float life, maxLife;
    public int color;

    public Particle(float x, float y, float vx, float vy, float r, float maxLife, int color) {
        this.x = x;
        this.y = y;
        this.vx = vx;
        this.vy = vy;
        this.r = r;
        this.maxLife = maxLife;
        this.life = maxLife;
        this.color = color;
    }

    public boolean update(float dt) {
        life -= dt;
        x += vx * dt;
        y += vy * dt;
        vy += 540f * dt; // gravity-ish drift
        return life > 0f;
    }

    public void draw(Canvas c, Paint p) {
        float a = Math.max(0f, Math.min(1f, life / Math.max(0.001f, maxLife)));
        int alpha = (int) (255 * a);
        p.setColor((color & 0x00FFFFFF) | (alpha << 24));
        c.drawCircle(x, y, Math.max(1f, r * (0.6f + 0.6f * a)), p);
    }
}

