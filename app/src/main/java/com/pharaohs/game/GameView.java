package com.pharaohs.game;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.view.MotionEvent;
import android.view.SurfaceHolder;
import android.view.SurfaceView;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.Random;

public class GameView extends SurfaceView implements SurfaceHolder.Callback {

    private GameThread thread;
    private Paint paint;
    private Random random;

    // Player (Pharaoh)
    private float playerX, playerY, playerW, playerH;
    private float playerVelY = 0;
    private boolean onGround = false;
    private boolean jumping = false;

    // Game objects
    private ArrayList<Rect> coins = new ArrayList<>();
    private ArrayList<Rect> traps = new ArrayList<>();
    private ArrayList<Rect> platforms = new ArrayList<>();

    // Game state
    private int score = 0;
    private boolean gameOver = false;
    private long lastCoinTime = 0;
    private long lastTrapTime = 0;
    private long lastPlatformTime = 0;
    private float scrollX = 0;

    // Screen
    private int screenW, screenH;

    public GameView(Context context) {
        super(context);
        getHolder().addCallback(this);
        setFocusable(true);

        paint = new Paint();
        paint.setAntiAlias(true);
        random = new Random();
    }

    @Override
    public void surfaceCreated(SurfaceHolder holder) {
        screenW = getWidth();
        screenH = getHeight();
        if (screenW == 0) screenW = 1080;
        if (screenH == 0) screenH = 1920;

        initGame();
        thread = new GameThread(getHolder(), this);
        thread.setRunning(true);
        thread.start();
    }

    @Override
    public void surfaceChanged(SurfaceHolder holder, int format, int width, int height) {
        screenW = width;
        screenH = height;
    }

    @Override
    public void surfaceDestroyed(SurfaceHolder holder) {
        boolean retry = true;
        while (retry) {
            try {
                thread.setRunning(false);
                thread.join();
                retry = false;
            } catch (InterruptedException e) {
                e.printStackTrace();
            }
        }
    }

    public void resume() {
        if (thread != null) thread.setRunning(true);
    }

    public void pause() {
        if (thread != null) thread.setRunning(false);
    }

    private void initGame() {
        playerW = screenW * 0.08f;
        playerH = screenH * 0.12f;
        playerX = screenW * 0.15f;
        playerY = screenH * 0.6f - playerH;
        playerVelY = 0;
        onGround = false;
        jumping = false;
        score = 0;
        gameOver = false;
        coins.clear();
        traps.clear();
        platforms.clear();
        scrollX = 0;
        lastCoinTime = System.currentTimeMillis();
        lastTrapTime = System.currentTimeMillis();
        lastPlatformTime = System.currentTimeMillis();

        // Ground platform
        platforms.add(new Rect(0, (int)(screenH * 0.6f), screenW, screenH));
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (event.getAction() == MotionEvent.ACTION_DOWN) {
            if (gameOver) {
                initGame();
                return true;
            }
            if (!jumping && onGround) {
                jumping = true;
                onGround = false;
                playerVelY = -screenH * 0.012f;
            }
        }
        return true;
    }

    public void update() {
        if (gameOver) return;

        long now = System.currentTimeMillis();

        // Player physics
        playerVelY += screenH * 0.0015f; // gravity
        playerY += playerVelY;

        // Ground collision
        float groundY = screenH * 0.6f - playerH;
        if (playerY > groundY) {
            playerY = groundY;
            playerVelY = 0;
            onGround = true;
            jumping = false;
        }

        // Scroll world
        scrollX += 8;

        // Spawn platforms
        if (now - lastPlatformTime > 1500) {
            float px = screenW + random.nextInt(300);
            float py = screenH * (0.45f + random.nextFloat() * 0.15f);
            float pw = screenW * 0.15f + random.nextInt((int)(screenW * 0.1f));
            platforms.add(new Rect((int)px, (int)py, (int)(px + pw), (int)(py + 20)));
            lastPlatformTime = now;
        }

        // Spawn coins
        if (now - lastCoinTime > 900) {
            float cx = screenW + random.nextInt(200);
            float cy = screenH * (0.35f + random.nextFloat() * 0.25f);
            float size = screenW * 0.04f;
            coins.add(new Rect((int)cx, (int)cy, (int)(cx + size), (int)(cy + size)));
            lastCoinTime = now;
        }

        // Spawn traps
        if (now - lastTrapTime > 1400) {
            float tx = screenW + random.nextInt(300);
            float ty = screenH * 0.6f - screenH * 0.08f;
            float tw = screenW * 0.06f;
            traps.add(new Rect((int)tx, (int)ty, (int)(tx + tw), (int)(ty + screenH * 0.08f)));
            lastTrapTime = now;
        }

        // Update coins
        Iterator<Rect> itCoin = coins.iterator();
        while (itCoin.hasNext()) {
            Rect c = itCoin.next();
            c.left -= 8;
            c.right -= 8;
            if (c.right < 0) itCoin.remove();
            else if (intersects(playerX, playerY, playerW, playerH, c)) {
                score += 10;
                itCoin.remove();
            }
        }

        // Update traps
        Iterator<Rect> itTrap = traps.iterator();
        while (itTrap.hasNext()) {
            Rect t = itTrap.next();
            t.left -= 8;
            t.right -= 8;
            if (t.right < 0) itTrap.remove();
            else if (intersects(playerX, playerY, playerW, playerH, t)) {
                gameOver = true;
            }
        }

        // Update platforms (simple collision)
        Iterator<Rect> itPlt = platforms.iterator();
        while (itPlt.hasNext()) {
            Rect p = itPlt.next();
            p.left -= 8;
            p.right -= 8;
            if (p.right < 0) itPlt.remove();
        }

        // Remove far platforms
        if (platforms.size() > 20) platforms.remove(0);
    }

    private boolean intersects(float x, float y, float w, float h, Rect r) {
        return x < r.right && x + w > r.left && y < r.bottom && y + h > r.top;
    }

    @Override
    public void draw(Canvas canvas) {
        super.draw(canvas);
        if (canvas == null) return;

        // Background
        canvas.drawColor(Color.parseColor("#87CEEB"));
        canvas.drawRect(0, screenH * 0.6f, screenW, screenH, paint);

        paint.setColor(Color.parseColor("#F4A460"));
        canvas.drawRect(0, screenH * 0.6f, screenW, screenH, paint);

        // Draw platforms
        paint.setColor(Color.parseColor("#8B4513"));
        for (Rect p : platforms) {
            canvas.drawRect(p, paint);
        }

        // Draw coins
        paint.setColor(Color.parseColor("#FFD700"));
        for (Rect c : coins) {
            canvas.drawOval(c, paint);
        }

        // Draw traps
        paint.setColor(Color.parseColor("#DC143C"));
        for (Rect t : traps) {
            canvas.drawRect(t, paint);
            // spike detail
            paint.setColor(Color.BLACK);
            canvas.drawLine(t.left, t.bottom, t.left + t.width()/2, t.top, paint);
            canvas.drawLine(t.left + t.width()/2, t.top, t.right, t.bottom, paint);
            paint.setColor(Color.parseColor("#DC143C"));
        }

        // Draw Player (Pharaoh)
        paint.setColor(Color.parseColor("#1E90FF"));
        canvas.drawRect(playerX, playerY, playerX + playerW, playerY + playerH * 0.3f, paint); // headdress
        paint.setColor(Color.parseColor("#FFD700"));
        canvas.drawRect(playerX, playerY + playerH * 0.3f, playerX + playerW, playerY + playerH, paint); // body
        paint.setColor(Color.BLACK);
        canvas.drawRect(playerX + playerW * 0.2f, playerY + playerH * 0.4f, playerX + playerW * 0.35f, playerY + playerH * 0.55f, paint); // eye
        canvas.drawRect(playerX + playerW * 0.65f, playerY + playerH * 0.4f, playerX + playerW * 0.8f, playerY + playerH * 0.55f, paint); // eye

        // UI
        paint.setColor(Color.WHITE);
        paint.setTextSize(screenH * 0.05f);
        paint.setShadowLayer(3, 3, 3, Color.BLACK);
        canvas.drawText("النقاط: " + score, screenW * 0.05f, screenH * 0.1f, paint);

        if (gameOver) {
            paint.setTextSize(screenH * 0.12f);
            canvas.drawText("انتهت اللعبة", screenW * 0.25f, screenH * 0.4f, paint);
            paint.setTextSize(screenH * 0.06f);
            canvas.drawText("اضغط لإعادة البدء", screenW * 0.25f, screenH * 0.55f, paint);
        }
    }

    private class GameThread extends Thread {
        private SurfaceHolder surfaceHolder;
        private GameView gameView;
        private boolean running = false;

        public GameThread(SurfaceHolder surfaceHolder, GameView gameView) {
            this.surfaceHolder = surfaceHolder;
            this.gameView = gameView;
        }

        public void setRunning(boolean running) {
            this.running = running;
        }

        @Override
        public void run() {
            Canvas canvas;
            long lastTime = System.nanoTime();
            final double NS_PER_UPDATE = 1_000_000_000.0 / 60.0;

            while (running) {
                long now = System.nanoTime();
                double delta = (now - lastTime) / NS_PER_UPDATE;
                lastTime = now;

                while (delta >= 1) {
                    update();
                    delta--;
                }

                canvas = null;
                try {
                    canvas = surfaceHolder.lockCanvas();
                    if (canvas != null) {
                        synchronized (surfaceHolder) {
                            draw(canvas);
                        }
                    }
                } finally {
                    if (canvas != null) {
                        try {
                            surfaceHolder.unlockCanvasAndPost(canvas);
                        } catch (Exception e) {
                            e.printStackTrace();
                        }
                    }
                }
            }
        }
    }
}
