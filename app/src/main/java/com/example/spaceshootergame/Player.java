package com.example.spaceshootergame;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;

public class Player {

    public float x, y;
    public float w, h;

    public int maxHp = 200;
    public int hp = 200;
    public int lives = 3;

    public int ammo;
    public int maxAmmo;

    public long invulnerableUntilMs = 0L;

    public Player(int screenW, int screenH) {
        w = Math.max(72f, screenW * 0.12f);
        h = w * 1.15f;
        x = (screenW - w) * 0.5f;
        y = (screenH - h) * 0.78f;
    }

    public RectF rect() {
        return new RectF(x, y, x + w, y + h);
    }

    public void clampToScreen(int screenW, int screenH) {
        if (x < 0) x = 0;
        if (x + w > screenW) x = screenW - w;
        if (y < 0) y = 0;
        if (y + h > screenH) y = screenH - h;
    }

    public void draw(Canvas c, Paint p, long nowMs, Ship ship) {
        boolean invuln = nowMs < invulnerableUntilMs;

        int body = ship.bodyColor;
        int glow = ship.glowColor;

        if (invuln) {
            // blink while invulnerable
            if (((nowMs / 120) % 2) == 0) return;
        }

        float cx = x + w * 0.5f;
        float top = y;
        float bottom = y + h;

        // body (simple triangle ship)
        p.setStyle(Paint.Style.FILL);
        p.setColor(body);
        c.drawPath(ShipPaths.playerBody(cx, top, bottom, w), p);

        // cockpit/glow
        p.setColor(glow);
        c.drawCircle(cx, y + h * 0.48f, Math.max(6f, w * 0.10f), p);
    }
}

