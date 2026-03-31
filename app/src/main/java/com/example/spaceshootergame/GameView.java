package com.example.spaceshootergame;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.media.AudioAttributes;
import android.media.SoundPool;
import android.os.SystemClock;
import android.util.Log;
import android.view.MotionEvent;
import android.view.SurfaceHolder;
import android.view.SurfaceView;

import java.util.ArrayList;
import java.util.Map;
import java.util.Random;

public class GameView extends SurfaceView implements Runnable {

    private static final String TAG = "GameView";

    private Thread thread;
    private boolean isPlaying;
    private SurfaceHolder holder;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Random rng = new Random();

    private int screenW = 1;
    private int screenH = 1;

    private Player player;
    private final Map<String, Ship> ships;
    private Ship ship;

    private final ArrayList<Bullet> bullets = new ArrayList<>();
    private final ArrayList<Enemy> enemies = new ArrayList<>();
    private final ArrayList<Drop> drops = new ArrayList<>();
    private final ArrayList<Particle> particles = new ArrayList<>();

    // progression / difficulty
    private int level; // 1..100
    private int requiredKills = 12;
    private int killsThisLevel = 0;

    // economy
    private int gold;

    // firing & special & reload
    private long lastShotMs = 0L;
    private long lastReloadMs = 0L;
    private long lastSpecialMs = -1_000_000L;
    private long specialActiveUntilMs = 0L;

    // spawn pacing
    private long lastSpawnMs = 0L;

    // simple UI state
    private enum State { MENU, PLAYING, STORE, GAME_OVER, YOU_WIN }
    private State state = State.MENU;

    // Buttons
    private RectF btnLeft, btnRight, btnFire, btnSpecial;
    private boolean isLeftPressed, isRightPressed, isFirePressed;

    // Sound
    private SoundPool soundPool;
    private int sndShoot, sndExplode, sndPickup, sndSpecial, sndHit;

    // crash-safe mode: show last error instead of closing app
    private volatile String lastError = null;

    public GameView(Context context) {
        super(context);
        holder = getHolder();
        ships = ShipCatalog.all();
        gold = SaveManager.getGold(context);
        level = clamp(SaveManager.getBestLevel(context));
        ship = ships.get(SaveManager.getSelectedShipId(context));
        if (ship == null) ship = ships.get(ShipCatalog.SHIP_SCOUT);

        initSounds(context);
    }

    private void initSounds(Context context) {
        AudioAttributes attrs = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();
        soundPool = new SoundPool.Builder()
                .setMaxStreams(10)
                .setAudioAttributes(attrs)
                .build();

        // Load synthetic sounds
        sndShoot = SoundGenerator.loadSyntheticSound(context, soundPool, "shoot");
        sndExplode = SoundGenerator.loadSyntheticSound(context, soundPool, "explode");
        sndPickup = SoundGenerator.loadSyntheticSound(context, soundPool, "pickup");
        sndSpecial = SoundGenerator.loadSyntheticSound(context, soundPool, "special");
        sndHit = SoundGenerator.loadSyntheticSound(context, soundPool, "hit");
    }

    private void playSnd(int id) {
        if (id != 0) soundPool.play(id, 0.7f, 0.7f, 1, 0, 1.0f);
    }

    @Override
    public void run() {
        long lastMs = SystemClock.uptimeMillis();
        while (isPlaying) {
            long nowMs = SystemClock.uptimeMillis();
            float dt = Math.min(0.033f, Math.max(0.0001f, (nowMs - lastMs) / 1000f));
            lastMs = nowMs;
            try {
                if (holder == null) holder = getHolder();
                update(nowMs, dt);
                drawFrame();
            } catch (Exception e) {
                lastError = e.getClass().getSimpleName() + ": " + (e.getMessage() == null ? getContext().getString(R.string.error_no_message) : e.getMessage());
                state = State.MENU;
                Log.e(TAG, "Game loop error", e);
                try { Thread.sleep(60); } catch (InterruptedException ignored) {}
            }
        }
    }

    private void ensureInit(long nowMs) {
        if (player != null && screenW > 1 && screenH > 1 && btnLeft != null) return;
        screenW = Math.max(1, getWidth());
        screenH = Math.max(1, getHeight());
        if (screenW <= 1 || screenH <= 1) return;

        player = new Player(screenW, screenH);
        
        // Initialize buttons
        float btnSize = screenW * 0.18f;
        float margin = 40f;
        float bottomY = screenH - margin;
        
        btnLeft = new RectF(margin, bottomY - btnSize, margin + btnSize, bottomY);
        btnRight = new RectF(margin * 2 + btnSize, bottomY - btnSize, margin * 2 + btnSize * 2, bottomY);
        
        btnFire = new RectF(screenW - margin - btnSize, bottomY - btnSize, screenW - margin, bottomY);
        btnSpecial = new RectF(screenW - margin * 2 - btnSize * 2, bottomY - btnSize, screenW - margin * 2 - btnSize, bottomY);

        applyShipToPlayer();
        resetLevel(nowMs, false);
    }

    private void applyShipToPlayer() {
        player.maxAmmo = ship.maxAmmo;
        if (player.ammo <= 0) player.ammo = ship.startingAmmo;
        if (player.ammo > player.maxAmmo) player.ammo = player.maxAmmo;
    }

    private void resetLevel(long nowMs, boolean keepPosition) {
        killsThisLevel = 0;
        requiredKills = 10 + level * 2;
        bullets.clear();
        enemies.clear();
        drops.clear();
        particles.clear();
        lastSpawnMs = nowMs;
        lastShotMs = nowMs;
        lastReloadMs = nowMs;
        lastSpecialMs = -1_000_000L;
        specialActiveUntilMs = 0L;
        if (!keepPosition && player != null) {
            player.x = (screenW - player.w) * 0.5f;
            player.y = (screenH - player.h) * 0.65f; 
        }
    }

    private void startGame(long nowMs) {
        ensureInit(nowMs);
        if (player == null) {
            state = State.MENU;
            return;
        }
        state = State.PLAYING;
        player.lives = 3;
        player.maxHp = 200;
        player.hp = player.maxHp;
        player.invulnerableUntilMs = 0L;
        applyShipToPlayer();
        resetLevel(nowMs, false);
    }

    private void update(long nowMs, float dt) {
        ensureInit(nowMs);
        if (player == null) return;

        if (state != State.PLAYING) {
            for (int i = particles.size() - 1; i >= 0; i--) {
                if (!particles.get(i).update(dt)) particles.remove(i);
            }
            return;
        }

        // Auto reload
        if (player.ammo < player.maxAmmo && nowMs - lastShotMs > 1200) {
            if (nowMs - lastReloadMs > 400) {
                player.ammo++;
                lastReloadMs = nowMs;
            }
        }

        // Movement from buttons
        float moveSpeed = screenW * 0.85f; 
        if (isLeftPressed) player.x -= moveSpeed * dt;
        if (isRightPressed) player.x += moveSpeed * dt;
        player.clampToScreen(screenW, screenH);

        // Firing from button
        if (isFirePressed) {
            tryShoot(nowMs);
        }

        boolean specialActive = nowMs < specialActiveUntilMs;

        maybeSpawnEnemy(nowMs);

        for (int i = bullets.size() - 1; i >= 0; i--) {
            Bullet b = bullets.get(i);
            b.update(dt);
            if (b.y + b.r < -50) bullets.remove(i);
        }

        for (int i = enemies.size() - 1; i >= 0; i--) {
            Enemy e = enemies.get(i);
            e.update(dt);
            if (e.y > screenH + 120) enemies.remove(i);
        }

        for (int bi = bullets.size() - 1; bi >= 0; bi--) {
            Bullet b = bullets.get(bi);
            RectF br = b.rect();
            boolean hit = false;
            for (int ei = enemies.size() - 1; ei >= 0; ei--) {
                Enemy e = enemies.get(ei);
                if (RectF.intersects(br, e.rect())) {
                    int dmg = b.damage;
                    if (specialActive) dmg = (int) (dmg * 1.6f);
                    e.hp -= dmg;
                    hit = true;
                    playSnd(sndHit);
                    spawnHitParticles(b.x, b.y);
                    if (e.hp <= 0) {
                        enemies.remove(ei);
                        onEnemyKilled(e);
                    }
                    break;
                }
            }
            if (hit) bullets.remove(bi);
        }

        if (nowMs >= player.invulnerableUntilMs) {
            RectF pr = player.rect();
            for (int ei = enemies.size() - 1; ei >= 0; ei--) {
                Enemy e = enemies.get(ei);
                if (RectF.intersects(pr, e.rect())) {
                    enemies.remove(ei);
                    damagePlayer(nowMs, (int) Math.max(10, e.touchDamage));
                    spawnExplosion(e.x + e.w * 0.5f, e.y + e.h * 0.5f, 18, 0xFFFF8A80);
                }
            }
        }

        RectF pr = player.rect();
        for (int i = drops.size() - 1; i >= 0; i--) {
            Drop d = drops.get(i);
            d.update(dt);
            if (d.y > screenH + 80) {
                drops.remove(i);
                continue;
            }
            if (RectF.intersects(pr, d.rect())) {
                playSnd(sndPickup);
                if (d.type == Drop.Type.AMMO) {
                    player.ammo = Math.min(player.maxAmmo, player.ammo + d.amount);
                } else {
                    gold += d.amount;
                    SaveManager.setGold(getContext(), gold);
                }
                drops.remove(i);
            }
        }

        for (int i = particles.size() - 1; i >= 0; i--) {
            if (!particles.get(i).update(dt)) particles.remove(i);
        }

        if (killsThisLevel >= requiredKills) {
            level++;
            if (level > 100) {
                state = State.YOU_WIN;
                SaveManager.setBestLevel(getContext(), 100);
            } else {
                int best = Math.max(SaveManager.getBestLevel(getContext()), level);
                SaveManager.setBestLevel(getContext(), best);
                state = State.STORE;
                resetLevel(nowMs, true);
            }
        }
    }

    private void drawFrame() {
        if (!holder.getSurface().isValid()) return;

        Canvas canvas = holder.lockCanvas();
        if (canvas == null) return;
        screenW = Math.max(1, getWidth());
        screenH = Math.max(1, getHeight());
        long nowMs = SystemClock.uptimeMillis();

        canvas.drawRGB(6, 8, 14);
        drawStars(canvas, nowMs);

        Context ctx = getContext();
        switch (state) {
            case MENU -> {
                drawLogo(canvas, screenH * 0.22f);
                drawCenteredText(canvas, ctx.getString(R.string.menu_title), screenH * 0.32f, 54f, 0xFFFFFFFF);
                drawCenteredText(canvas, ctx.getString(R.string.menu_tap_to_start), screenH * 0.42f, 32f, 0xFFE0E0E0);
                drawCenteredText(canvas, ctx.getString(R.string.label_gold, gold), screenH * 0.52f, 24f, 0xFFFFD54F);
                String shipName = (ship == null ? ctx.getString(R.string.unknown_ship) : ship.name);
                drawCenteredText(canvas, ctx.getString(R.string.label_ship, shipName), screenH * 0.60f, 24f, 0xFFB3E5FC);
                drawCenteredText(canvas, ctx.getString(R.string.menu_store_hint), screenH * 0.68f, 20f, 0xFFB0BEC5);
                if (lastError != null) {
                    drawCenteredText(canvas, ctx.getString(R.string.label_last_error), screenH * 0.78f, 18f, 0xFFFF8A80);
                    drawCenteredText(canvas, lastError, screenH * 0.82f, 18f, 0xFFFFCCBC);
                    drawCenteredText(canvas, ctx.getString(R.string.error_screenshot_hint), screenH * 0.88f, 18f, 0xFFB0BEC5);
                }
            }
            case PLAYING -> {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(0xFFFFF59D);
                for (Bullet b : bullets) b.draw(canvas, paint);
                for (Enemy e : enemies) e.draw(canvas, paint, 0xFFEF5350, 0xFFFFCDD2);
                for (Drop d : drops) d.draw(canvas, paint);
                for (Particle part : particles) part.draw(canvas, paint);
                if (player != null) {
                    player.draw(canvas, paint, nowMs, ship);
                    drawHud(canvas);
                    drawButtons(canvas);
                } else {
                    drawCenteredText(canvas, ctx.getString(R.string.loading), screenH * 0.52f, 28f, 0xFFE0E0E0);
                }
            }
            case STORE -> {
                drawCenteredText(canvas, ctx.getString(R.string.store_title), screenH * 0.18f, 34f, 0xFFFFFFFF);
                drawCenteredText(canvas, ctx.getString(R.string.store_level_info, level, requiredKills), screenH * 0.24f, 20f, 0xFFB0BEC5);
                drawCenteredText(canvas, ctx.getString(R.string.label_gold, gold), screenH * 0.30f, 24f, 0xFFFFD54F);
                drawStore(canvas);
                drawCenteredText(canvas, ctx.getString(R.string.store_continue_hint), screenH * 0.92f, 20f, 0xFFE0E0E0);
            }
            case GAME_OVER -> {
                drawCenteredText(canvas, ctx.getString(R.string.game_over_title), screenH * 0.36f, 48f, 0xFFFFFFFF);
                drawCenteredText(canvas, ctx.getString(R.string.game_over_tap_to_retry), screenH * 0.48f, 28f, 0xFFE0E0E0);
                drawCenteredText(canvas, ctx.getString(R.string.label_gold, gold), screenH * 0.58f, 22f, 0xFFFFD54F);
            }
            case YOU_WIN -> {
                drawCenteredText(canvas, ctx.getString(R.string.you_win_title), screenH * 0.36f, 52f, 0xFFFFFFFF);
                drawCenteredText(canvas, ctx.getString(R.string.you_win_message), screenH * 0.48f, 26f, 0xFFE0E0E0);
                drawCenteredText(canvas, ctx.getString(R.string.you_win_tap_to_play_again), screenH * 0.60f, 22f, 0xFFB3E5FC);
            }
        }

        holder.unlockCanvasAndPost(canvas);
    }

    private void drawButtons(Canvas c) {
        paint.setStyle(Paint.Style.FILL);
        
        // Left
        paint.setColor(isLeftPressed ? 0xAA888888 : 0x44888888);
        c.drawRoundRect(btnLeft, 10, 10, paint);
        
        // Right
        paint.setColor(isRightPressed ? 0xAA888888 : 0x44888888);
        c.drawRoundRect(btnRight, 10, 10, paint);
        
        // Fire
        paint.setColor(isFirePressed ? 0xAAFF0000 : 0x44FF0000);
        c.drawRoundRect(btnFire, 10, 10, paint);
        
        // Special
        long cdTotal = ship.specialCooldownMs;
        long cdLeft = Math.max(0L, (lastSpecialMs + cdTotal) - SystemClock.uptimeMillis());
        paint.setColor(cdLeft <= 0 ? 0xAA42A5F5 : 0x4478909C);
        c.drawRoundRect(btnSpecial, 10, 10, paint);
        
        // Labels
        paint.setColor(Color.WHITE);
        paint.setTextSize(32f);
        paint.setTextAlign(Paint.Align.CENTER);
        c.drawText("<", btnLeft.centerX(), btnLeft.centerY() + 10, paint);
        c.drawText(">", btnRight.centerX(), btnRight.centerY() + 10, paint);
        c.drawText("FIRE", btnFire.centerX(), btnFire.centerY() + 10, paint);
        c.drawText("S", btnSpecial.centerX(), btnSpecial.centerY() + 10, paint);
    }

    private void drawLogo(Canvas canvas, float centerY) {
        float cx = screenW * 0.5f;
        float size = screenW * 0.15f;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFF81D4FA);
        Path logo = new Path();
        logo.moveTo(cx, centerY - size);
        logo.lineTo(cx + size, centerY + size * 0.5f);
        logo.lineTo(cx, centerY + size * 0.2f);
        logo.lineTo(cx - size, centerY + size * 0.5f);
        logo.close();
        canvas.drawPath(logo, paint);
        paint.setColor(0xFFE1F5FE);
        canvas.drawCircle(cx, centerY - size * 0.2f, size * 0.25f, paint);
    }

    private void drawHud(Canvas c) {
        float pad = 24f;
        Context ctx = getContext();

        // 1. Level & Gold Info (Top Row)
        paint.setTextAlign(Paint.Align.LEFT);
        paint.setTextSize(30f);
        paint.setFakeBoldText(true);
        paint.setColor(0xFFECEFF1);
        c.drawText(ctx.getString(R.string.hud_level_kills, level, killsThisLevel, requiredKills), pad, 50f, paint);

        paint.setTextAlign(Paint.Align.RIGHT);
        paint.setColor(0xFFFFD54F);
        c.drawText(ctx.getString(R.string.label_gold, gold), screenW - pad, 50f, paint);

        // 2. HP Bar (Prominent)
        float barW = screenW * 0.4f;
        float barH = 20f;
        float y = 75f;
        drawProgressBar(c, pad, y, barW, barH, player.hp / (float) player.maxHp, 0xFF66BB6A, "HP");

        // 3. Ammo Bar (Highly Readable)
        float ammoPct = player.ammo / (float) player.maxAmmo;
        drawProgressBar(c, screenW - pad - barW, y, barW, barH, ammoPct, 0xFFFFA726, "AMMO");

        paint.setFakeBoldText(false);
    }

    private void drawProgressBar(Canvas c, float x, float y, float w, float h, float pct, int color, String label) {
        pct = Math.max(0, Math.min(1, pct));
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0x66000000);
        c.drawRoundRect(x, y, x + w, y + h, 6f, 6f, paint);
        paint.setColor(color);
        c.drawRoundRect(x, y, x + w * pct, y + h, 6f, 6f, paint);

        paint.setTextSize(18f);
        paint.setColor(Color.WHITE);
        paint.setTextAlign(Paint.Align.CENTER);
        c.drawText(label, x + w / 2f, y + h - 4f, paint);
    }

    private void drawStore(Canvas c) {
        float left = 40f;
        float top = screenH * 0.36f;
        float rowH = Math.max(84f, screenH * 0.10f);

        Context ctx = getContext();
        ArrayList<Ship> list = new ArrayList<>(ships.values());
        for (int i = 0; i < list.size(); i++) {
            Ship s = list.get(i);
            float y = top + i * rowH;

            boolean unlocked = SaveManager.getUnlockedShipIds(getContext()).contains(s.id);
            boolean selected = ship != null && ship.id.equals(s.id);

            paint.setColor(selected ? 0x3329B6F6 : 0x22000000);
            c.drawRoundRect(left, y, screenW - left, y + rowH * 0.88f, 18f, 18f, paint);

            paint.setTextAlign(Paint.Align.LEFT);
            paint.setTextSize(26f);
            paint.setColor(0xFFFFFFFF);
            c.drawText(s.name, left + 22f, y + rowH * 0.44f, paint);

            paint.setTextSize(20f);
            paint.setColor(0xFFB0BEC5);
            c.drawText(ctx.getString(R.string.ship_stats, s.bulletDamage, (1000 / Math.max(1, s.fireCooldownMs)), s.maxAmmo), left + 22f, y + rowH * 0.70f, paint);

            paint.setTextAlign(Paint.Align.RIGHT);
            if (unlocked) {
                paint.setColor(selected ? 0xFF81C784 : 0xFFB3E5FC);
                c.drawText(selected ? ctx.getString(R.string.ship_selected) : ctx.getString(R.string.ship_tap_to_select), screenW - left - 22f, y + rowH * 0.52f, paint);
            } else {
                paint.setColor(gold >= s.costGold ? 0xFFFFD54F : 0xFFFF8A80);
                c.drawText(ctx.getString(R.string.ship_buy, s.costGold), screenW - left - 22f, y + rowH * 0.52f, paint);
            }
        }
    }

    private void maybeSpawnEnemy(long nowMs) {
        long minDelay = Math.max(240L, 920L - level * 7L);
        if (nowMs - lastSpawnMs < minDelay) return;
        lastSpawnMs = nowMs;

        float w = Math.max(54f, screenW * (0.10f + rng.nextFloat() * 0.06f));
        float h = w * (0.85f + rng.nextFloat() * 0.45f);
        float x = rng.nextFloat() * (screenW - w);
        float y = -h - 30;

        float speed = (screenH * (0.22f + level * 0.0042f)) * (0.85f + rng.nextFloat() * 0.5f);
        int hp = 32 + level * 4 + rng.nextInt(18);
        int goldReward = 8 + (level / 2);
        float touchDmg = 22 + level * 1.3f;

        enemies.add(new Enemy(x, y, w, h, speed, hp, goldReward, touchDmg));
    }

    private void onEnemyKilled(Enemy e) {
        killsThisLevel++;
        gold += e.goldReward;
        SaveManager.setGold(getContext(), gold);

        playSnd(sndExplode);
        spawnExplosion(e.x + e.w * 0.5f, e.y + e.h * 0.5f, 26, 0xFFFFD180);

        if (rng.nextFloat() < 0.24f) {
            int add = 10 + rng.nextInt(18);
            drops.add(new Drop(Drop.Type.AMMO, e.x + e.w * 0.35f, e.y + e.h * 0.35f, Math.max(34f, e.w * 0.32f), screenH * 0.18f, add));
        } else if (rng.nextFloat() < 0.12f) {
            int add = 20 + rng.nextInt(30);
            drops.add(new Drop(Drop.Type.GOLD, e.x + e.w * 0.42f, e.y + e.h * 0.35f, Math.max(30f, e.w * 0.28f), screenH * 0.16f, add));
        }
    }

    private void tryShoot(long nowMs) {
        if (player.ammo <= 0) return;
        if (nowMs - lastShotMs < ship.fireCooldownMs) return;

        lastShotMs = nowMs;
        player.ammo--;
        playSnd(sndShoot);

        float cx = player.x + player.w * 0.5f;
        float y = player.y + player.h * 0.18f;

        boolean specialActive = nowMs < specialActiveUntilMs;
        if (specialActive) {
            spawnBullet(cx, y, -screenH * 1.05f, ship.bulletDamage);
            spawnBullet(cx - player.w * 0.16f, y + 10, -screenH * 0.98f, ship.bulletDamage);
            spawnBullet(cx + player.w * 0.16f, y + 10, -screenH * 0.98f, ship.bulletDamage);
        } else {
            spawnBullet(cx, y, -screenH * 1.05f, ship.bulletDamage);
        }
    }

    private void spawnBullet(float x, float y, float vy, int damage) {
        float r = Math.max(6f, screenW * 0.008f);
        bullets.add(new Bullet(x, y, r, vy, damage));
    }

    private void damagePlayer(long nowMs, int dmg) {
        player.hp -= dmg;
        playSnd(sndHit);
        if (player.hp <= 0) {
            player.lives--;
            playSnd(sndExplode);
            if (player.lives <= 0) {
                state = State.GAME_OVER;
                return;
            }
            player.hp = player.maxHp;
            player.invulnerableUntilMs = nowMs + 2000;
            spawnExplosion(player.x + player.w * 0.5f, player.y + player.h * 0.6f, 32, 0xFFB39DDB);
        } else {
            player.invulnerableUntilMs = nowMs + 600;
        }
    }

    private void spawnExplosion(float x, float y, int count, int color) {
        for (int i = 0; i < count; i++) {
            float a = (float) (rng.nextFloat() * Math.PI * 2);
            float sp = 180 + rng.nextFloat() * 680;
            float vx = (float) Math.cos(a) * sp;
            float vy = (float) Math.sin(a) * sp;
            float r = 3f + rng.nextFloat() * 7f;
            float life = 0.25f + rng.nextFloat() * 0.55f;
            particles.add(new Particle(x, y, vx, vy, r, life, color));
        }
    }

    private void spawnHitParticles(float x, float y) {
        for (int i = 0; i < 3; i++) {
            float vx = -60 + rng.nextFloat() * 120;
            float vy = -180 + rng.nextFloat() * 120;
            float r = 2f + rng.nextFloat() * 3f;
            float life = 0.12f + rng.nextFloat() * 0.18f;
            particles.add(new Particle(x, y, vx, vy, r, life, -2659));
        }
    }

    private void drawStars(Canvas c, long nowMs) {
        int layers = 3;
        for (int l = 0; l < layers; l++) {
            float sp = (18f + l * 26f) * ((nowMs % 10_000) / 1000f);
            int count = 42 + l * 26;
            int col = (l == 0) ? 0x66FFFFFF : (l == 1 ? 0x44B3E5FC : 0x33E1BEE7);
            paint.setColor(col);
            for (int i = 0; i < count; i++) {
                float sx = (i * 97 + l * 31) % screenW;
                float sy0 = (i * 151 + l * 73) % screenH;
                float sy = (sy0 + sp * (1 + l * 0.7f)) % screenH;
                c.drawCircle(sx, sy, 1.2f + l * 0.6f, paint);
            }
        }
    }

    private void drawCenteredText(Canvas c, String text, float y, float sizePx, int color) {
        paint.setColor(color);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTextSize(sizePx);
        c.drawText(text, screenW * 0.5f, y, paint);
    }

    private static int clamp(int v) {
        return Math.max(1, Math.min(100, v));
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        long nowMs = SystemClock.uptimeMillis();
        ensureInit(nowMs);

        int action = event.getActionMasked();
        int pointerCount = event.getPointerCount();

        if (state != State.PLAYING) {
            if (action == MotionEvent.ACTION_DOWN) {
                if (state == State.MENU) {
                    startGame(nowMs);
                } else if (state == State.GAME_OVER || state == State.YOU_WIN) {
                    state = State.MENU;
                } else if (state == State.STORE) {
                    if (event.getY() > screenH * 0.86f) {
                        state = State.PLAYING;
                    } else {
                        handleStoreTap(event.getX(), event.getY());
                    }
                }
            }
            performClick();
            return true;
        }

        // Re-evaluate button states based on all active pointers
        isLeftPressed = false;
        isRightPressed = false;
        isFirePressed = false;

        for (int i = 0; i < pointerCount; i++) {
            // Skip pointers that are going up
            if ((action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_POINTER_UP) 
                 && i == event.getActionIndex()) continue;

            float x = event.getX(i);
            float y = event.getY(i);

            if (btnLeft.contains(x, y)) isLeftPressed = true;
            if (btnRight.contains(x, y)) isRightPressed = true;
            if (btnFire.contains(x, y)) isFirePressed = true;
            
            if (btnSpecial.contains(x, y)) {
                // Only trigger special on the actual "press" event
                if ((action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN) 
                    && i == event.getActionIndex()) {
                    trySpecial(nowMs);
                }
            }
        }
        
        if (action == MotionEvent.ACTION_UP) performClick();

        return true;
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }

    private void trySpecial(long nowMs) {
        if (player == null) return;
        if (nowMs - lastSpecialMs < ship.specialCooldownMs) return;
        playSnd(sndSpecial);
        lastSpecialMs = nowMs;
        specialActiveUntilMs = nowMs + ship.specialDurationMs;
        spawnExplosion(player.x + player.w * 0.5f, player.y + player.h * 0.55f, 22, 0xFF82B1FF);
    }

    private void handleStoreTap(float x, float y) {
        float left = 40f;
        float top = screenH * 0.36f;
        float rowH = Math.max(84f, screenH * 0.10f);
        float right = screenW - left;

        if (x < left || x > right) return;

        int idx = (int) ((y - top) / rowH);
        ArrayList<Ship> list = new ArrayList<>(ships.values());
        if (idx < 0 || idx >= list.size()) return;

        Ship s = list.get(idx);
        boolean unlocked = SaveManager.getUnlockedShipIds(getContext()).contains(s.id);

        if (!unlocked) {
            if (gold >= s.costGold) {
                gold -= s.costGold;
                SaveManager.setGold(getContext(), gold);
                SaveManager.unlockShip(getContext(), s.id);
                ship = s;
                SaveManager.setSelectedShipId(getContext(), ship.id);
                applyShipToPlayer();
                playSnd(sndPickup);
            }
        } else {
            ship = s;
            SaveManager.setSelectedShipId(getContext(), ship.id);
            applyShipToPlayer();
            playSnd(sndPickup);
        }
    }

    public void resume() {
        isPlaying = true;
        if (thread == null || !thread.isAlive()) {
            thread = new Thread(this);
            thread.start();
        }
    }

    public void pause() {
        isPlaying = false;
        try {
            if (thread != null) thread.join();
        } catch (InterruptedException e) {
            Log.e(TAG, "Interrupted pausing game thread", e);
        }
    }
}
