package com.hutao.launcher.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.Nullable;

import java.util.Random;

/**
 * Lightweight ambient particle renderer inspired by ZalithLauncher 2's FestivalEffectsEngine.
 * Supports Hu Tao Embers/Petals, Fireflies, Snow, Rain, Hearts, and Off.
 */
public class HuTaoAmbientView extends View {
    private static final int PARTICLE_COUNT = 26;

    private static final class Particle {
        float x, y, vx, vy, size, alpha, phase;
        int color;
    }

    private final Particle[] mParticles = new Particle[PARTICLE_COUNT];
    private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path mHeartPath = new Path();
    private final Random mRandom = new Random();

    private String mMode = "hutao_embers";
    private int mPrimaryColor = 0xFFE84C24;
    private int mAccentColor = 0xFFF5B041;
    private boolean mRunning = false;
    private boolean mInitialized = false;
    private long mLastFrameMs = 0L;

    public HuTaoAmbientView(Context context) {
        super(context);
        init();
    }

    public HuTaoAmbientView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public HuTaoAmbientView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        setClickable(false);
        setFocusable(false);
        for (int i = 0; i < PARTICLE_COUNT; i++) {
            mParticles[i] = new Particle();
        }
    }

    public void configure(String mode, int primaryColor, int accentColor) {
        this.mMode = (mode == null) ? "off" : mode;
        this.mPrimaryColor = primaryColor;
        this.mAccentColor = accentColor;
        this.mInitialized = false;
        if ("off".equals(mMode)) {
            mRunning = false;
            setVisibility(GONE);
        } else {
            setVisibility(VISIBLE);
            mRunning = true;
            mLastFrameMs = System.currentTimeMillis();
            invalidate();
        }
    }

    public void setPaused(boolean paused) {
        if ("off".equals(mMode)) {
            mRunning = false;
            return;
        }
        mRunning = !paused;
        if (mRunning) {
            mLastFrameMs = System.currentTimeMillis();
            postInvalidateOnAnimation();
        }
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (w > 0 && h > 0) {
            resetParticles(w, h);
        }
    }

    private void resetParticles(int w, int h) {
        float d = getResources().getDisplayMetrics().density;
        for (Particle p : mParticles) {
            p.x = mRandom.nextFloat() * w;
            p.y = mRandom.nextFloat() * h;
            p.phase = mRandom.nextFloat() * 6.283f;
            assignParticleStyle(p, d);
        }
        mInitialized = true;
    }

    private void assignParticleStyle(Particle p, float d) {
        switch (mMode) {
            case "snow":
                p.vx = (mRandom.nextFloat() - 0.5f) * 18f * d;
                p.vy = (24f + mRandom.nextFloat() * 34f) * d;
                p.size = (2.2f + mRandom.nextFloat() * 3.0f) * d;
                p.alpha = 0.45f + mRandom.nextFloat() * 0.45f;
                p.color = Color.WHITE;
                break;
            case "rain":
                p.vx = -20f * d;
                p.vy = (220f + mRandom.nextFloat() * 140f) * d;
                p.size = (1.5f + mRandom.nextFloat() * 1.2f) * d;
                p.alpha = 0.25f + mRandom.nextFloat() * 0.30f;
                p.color = 0xFFB8E2FF;
                break;
            case "fireflies":
                p.vx = (mRandom.nextFloat() - 0.5f) * 24f * d;
                p.vy = (-12f - mRandom.nextFloat() * 18f) * d;
                p.size = (2.5f + mRandom.nextFloat() * 2.5f) * d;
                p.alpha = 0.55f + mRandom.nextFloat() * 0.40f;
                p.color = 0xFFFFE97D;
                break;
            case "hearts":
                p.vx = (mRandom.nextFloat() - 0.5f) * 16f * d;
                p.vy = (-24f - mRandom.nextFloat() * 26f) * d;
                p.size = (4.5f + mRandom.nextFloat() * 3.5f) * d;
                p.alpha = 0.40f + mRandom.nextFloat() * 0.35f;
                p.color = (mRandom.nextBoolean()) ? 0xFFFF6B8B : mAccentColor;
                break;
            case "hutao_embers":
            default:
                p.vx = (mRandom.nextFloat() - 0.5f) * 22f * d;
                p.vy = (-18f - mRandom.nextFloat() * 28f) * d;
                p.size = (2.4f + mRandom.nextFloat() * 3.0f) * d;
                p.alpha = 0.45f + mRandom.nextFloat() * 0.45f;
                p.color = mRandom.nextFloat() < 0.62f ? mPrimaryColor : mAccentColor;
                break;
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if ("off".equals(mMode)) return;
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        if (!mInitialized) resetParticles(w, h);

        long now = System.currentTimeMillis();
        float dt = Math.min(0.05f, Math.max(0.008f, (now - mLastFrameMs) / 1000f));
        mLastFrameMs = now;
        float d = getResources().getDisplayMetrics().density;

        for (Particle p : mParticles) {
            p.phase += dt * 2.2f;
            float sway = (float) Math.sin(p.phase) * 14f * d;
            p.x += (p.vx + ("rain".equals(mMode) ? 0f : sway)) * dt;
            p.y += p.vy * dt;

            if (p.vy < 0 && p.y < -p.size * 3f) {
                p.y = h + p.size * 2f;
                p.x = mRandom.nextFloat() * w;
            } else if (p.vy > 0 && p.y > h + p.size * 3f) {
                p.y = -p.size * 2f;
                p.x = mRandom.nextFloat() * w;
            }
            if (p.x < -p.size * 4f) p.x = w + p.size * 2f;
            if (p.x > w + p.size * 4f) p.x = -p.size * 2f;

            float pulse = 0.65f + 0.35f * (float) Math.sin(p.phase * 1.4f);
            int a = Math.max(20, Math.min(255, Math.round(p.alpha * pulse * 255f)));
            mPaint.setColor(p.color);
            mPaint.setAlpha(a);

            if ("rain".equals(mMode)) {
                mPaint.setStrokeWidth(p.size);
                canvas.drawLine(p.x, p.y, p.x - 3f * d, p.y + 14f * d, mPaint);
            } else if ("hearts".equals(mMode)) {
                drawMiniHeart(canvas, p.x, p.y, p.size);
            } else {
                // Soft glow halo + bright core
                mPaint.setAlpha(a / 3);
                canvas.drawCircle(p.x, p.y, p.size * 2.1f, mPaint);
                mPaint.setAlpha(a);
                canvas.drawCircle(p.x, p.y, p.size, mPaint);
            }
        }

        if (mRunning) {
            postInvalidateOnAnimation();
        }
    }

    private void drawMiniHeart(Canvas canvas, float cx, float cy, float s) {
        mHeartPath.reset();
        mHeartPath.moveTo(cx, cy + s * 0.6f);
        mHeartPath.cubicTo(cx - s * 1.1f, cy - s * 0.2f, cx - s * 0.6f, cy - s * 1.1f, cx, cy - s * 0.35f);
        mHeartPath.cubicTo(cx + s * 0.6f, cy - s * 1.1f, cx + s * 1.1f, cy - s * 0.2f, cx, cy + s * 0.6f);
        canvas.drawPath(mHeartPath, mPaint);
    }

    @Override
    protected void onDetachedFromWindow() {
        mRunning = false;
        super.onDetachedFromWindow();
    }
}
