package com.example.spaceshootergame;

import android.graphics.Color;

import java.util.LinkedHashMap;
import java.util.Map;

public final class ShipCatalog {
    private ShipCatalog() {}

    public static final String SHIP_SCOUT = "scout";
    public static final String SHIP_BLASTER = "blaster";
    public static final String SHIP_TANK = "tank";

    public static Map<String, Ship> all() {
        // Keep insertion order for store UI
        LinkedHashMap<String, Ship> m = new LinkedHashMap<>();

        // Starter ship
        m.put(SHIP_SCOUT, new Ship(
                SHIP_SCOUT,
                "Scout",
                0,
                Color.rgb(90, 170, 255),
                Color.rgb(210, 245, 255),
                18,
                150,     // faster fire
                60,
                40,
                10_000,  // special cooldown = 10s
                1_400    // special duration
        ));

        m.put(SHIP_BLASTER, new Ship(
                SHIP_BLASTER,
                "Blaster",
                900,
                Color.rgb(255, 120, 90),
                Color.rgb(255, 230, 210),
                30,
                220,
                80,
                50,
                10_000,
                1_200
        ));

        m.put(SHIP_TANK, new Ship(
                SHIP_TANK,
                "Tank",
                1400,
                Color.rgb(110, 255, 150),
                Color.rgb(210, 255, 230),
                22,
                260,
                110,
                70,
                10_000,
                2_200
        ));

        return m;
    }
}

