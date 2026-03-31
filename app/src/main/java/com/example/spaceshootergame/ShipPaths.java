package com.example.spaceshootergame;

import android.graphics.Path;

public final class ShipPaths {
    private ShipPaths() {}

    public static Path playerBody(float cx, float top, float bottom, float w) {
        float half = w * 0.5f;
        float left = cx - half;
        float right = cx + half;
        float midY = top + (bottom - top) * 0.62f;

        Path path = new Path();
        path.moveTo(cx, top);                 // nose
        path.lineTo(right, midY);             // right wing
        path.lineTo(cx + w * 0.20f, bottom);  // right tail
        path.lineTo(cx - w * 0.20f, bottom);  // left tail
        path.lineTo(left, midY);              // left wing
        path.close();
        return path;
    }
}

