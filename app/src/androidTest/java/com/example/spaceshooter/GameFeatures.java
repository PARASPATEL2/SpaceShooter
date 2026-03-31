package com.example.spaceshooter;

import android.graphics.Canvas;
import android.graphics.Paint;

public class GameFeatures {

    public static int level = 1;
    public static int score = 0;

    public static void increaseScore() {
        score++;
        if(score > 10) level = 2;
        if(score > 25) level = 3;
    }

    public static void drawScore(Canvas canvas, Paint paint) {
        paint.setTextSize(50);
        canvas.drawText("Score: " + score + " Level: " + level, 50, 80, paint);
    }
}
