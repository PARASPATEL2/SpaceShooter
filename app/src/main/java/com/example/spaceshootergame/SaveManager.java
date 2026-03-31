package com.example.spaceshootergame;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.HashSet;
import java.util.Set;

public final class SaveManager {
    private static final String PREF = "space_shooter_save_v1";

    private static final String KEY_GOLD = "gold";
    private static final String KEY_UNLOCKED = "unlocked_ships";
    private static final String KEY_SELECTED = "selected_ship";
    private static final String KEY_BEST_LEVEL = "best_level";

    private SaveManager() {}

    private static SharedPreferences p(Context c) {
        return c.getSharedPreferences(PREF, Context.MODE_PRIVATE);
    }

    public static int getGold(Context c) {
        return p(c).getInt(KEY_GOLD, 0);
    }

    public static void setGold(Context c, int gold) {
        p(c).edit().putInt(KEY_GOLD, Math.max(0, gold)).apply();
    }

    public static int getBestLevel(Context c) {
        return p(c).getInt(KEY_BEST_LEVEL, 1);
    }

    public static void setBestLevel(Context c, int level) {
        p(c).edit().putInt(KEY_BEST_LEVEL, Math.max(1, level)).apply();
    }

    public static String getSelectedShipId(Context c) {
        return p(c).getString(KEY_SELECTED, ShipCatalog.SHIP_SCOUT);
    }

    public static void setSelectedShipId(Context c, String shipId) {
        p(c).edit().putString(KEY_SELECTED, shipId).apply();
    }

    public static Set<String> getUnlockedShipIds(Context c) {
        Set<String> set = p(c).getStringSet(KEY_UNLOCKED, null);
        if (set == null) {
            HashSet<String> init = new HashSet<>();
            init.add(ShipCatalog.SHIP_SCOUT);
            return init;
        }
        return new HashSet<>(set);
    }

    public static void unlockShip(Context c, String shipId) {
        HashSet<String> unlocked = new HashSet<>(getUnlockedShipIds(c));
        unlocked.add(shipId);
        p(c).edit().putStringSet(KEY_UNLOCKED, unlocked).apply();
    }
}

