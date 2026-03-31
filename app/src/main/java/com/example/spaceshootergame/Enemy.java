package com.example.spaceshootergame;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;

public class Enemy {
    public float x, y;
    public float w, h;
    public float vy;
    public int hp;
    public int maxHp;
    public int goldReward;
    public float touchDamage;

    // A little animation
    public float pulseT = 0f;

    public Enemy(float x, float y, float w, float h, float vy, int hp, int goldReward, float touchDamage) {
        this.x = x;
        this.y = y;
        this.w = w;
        this.h = h;
        this.vy = vy;
        this.hp = hp;
        this.maxHp = hp;
        this.goldReward = goldReward;
        this.touchDamage = touchDamage;
    }

    public RectF rect() {
        return new RectF(x, y, x + w, y + h);
    }

    public void update(float dt) {
        y += vy * dt;
        pulseT += dt;
    }

    public void draw(Canvas c, Paint p, int baseColor, int glowColor) {
        float pulse = 0.5f + 0.5f * (float) Math.sin(pulseT * 6.0f);

        // body
        p.setStyle(Paint.Style.FILL);
        p.setColor(baseColor);
        c.drawRoundRect(rect(), w * 0.22f, w * 0.22f, p);

        // glow stripe
        p.setColor(glowColor);
        float stripeW = Math.max(6f, w * 0.12f);
        c.drawRoundRect(x + w * 0.5f - stripeW * 0.5f, y + h * 0.15f, x + w * 0.5f + stripeW * 0.5f, y + h * (0.45f + 0.25f * pulse), stripeW, stripeW, p);

        // hp bar
        float hpPct = Math.max(0f, Math.min(1f, hp / (float) Math.max(1, maxHp)));
        float barH = Math.max(4f, h * 0.06f);
        p.setColor(0x99000000);
        c.drawRoundRect(x, y - barH * 1.6f, x + w, y - barH * 0.6f, barH, barH, p);
        p.setColor(0xFF00E676);
        c.drawRoundRect(x, y - barH * 1.6f, x + w * hpPct, y - barH * 0.6f, barH, barH, p);
    }
}

