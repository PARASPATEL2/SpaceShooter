package com.example.spaceshootergame;

public class Ship {
    public final String id;
    public final String name;
    public final int costGold;

    public final int bodyColor;
    public final int glowColor;

    public final int bulletDamage;
    public final long fireCooldownMs;

    public final int maxAmmo;
    public final int startingAmmo;

    // Special ability (10s cooldown)
    public final long specialCooldownMs;
    public final long specialDurationMs;

    public Ship(
            String id,
            String name,
            int costGold,
            int bodyColor,
            int glowColor,
            int bulletDamage,
            long fireCooldownMs,
            int maxAmmo,
            int startingAmmo,
            long specialCooldownMs,
            long specialDurationMs
    ) {
        this.id = id;
        this.name = name;
        this.costGold = costGold;
        this.bodyColor = bodyColor;
        this.glowColor = glowColor;
        this.bulletDamage = bulletDamage;
        this.fireCooldownMs = fireCooldownMs;
        this.maxAmmo = maxAmmo;
        this.startingAmmo = startingAmmo;
        this.specialCooldownMs = specialCooldownMs;
        this.specialDurationMs = specialDurationMs;
    }
}

