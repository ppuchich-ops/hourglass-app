package com.hourglass.timetable;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.Handler;
import android.os.Looper;
import android.service.wallpaper.WallpaperService;
import android.view.SurfaceHolder;

import java.io.InputStream;
import java.util.Calendar;

public class HourglassWallpaperService extends WallpaperService {
    public static final String PREFS = "hg_wallpaper_prefs";

    @Override
    public Engine onCreateEngine() {
        return new HourglassEngine();
    }

    private class HourglassEngine extends Engine {
        private final Handler handler = new Handler(Looper.getMainLooper());
        private boolean visible = false;
        private float t = 0f;

        private Bitmap cachedBg = null;
        private String cachedScene = "";
        private Bitmap cachedChar = null;
        private String cachedCharKey = "";

        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float[][] fireflies = new float[][]{
                {0.16f, 0.24f, 0.0f}, {0.82f, 0.20f, 1.3f}, {0.28f, 0.50f, 2.2f},
                {0.76f, 0.44f, 0.8f}, {0.52f, 0.30f, 1.9f}, {0.14f, 0.62f, 2.7f},
                {0.66f, 0.64f, 3.4f}
        };

        private final Runnable drawRunner = new Runnable() {
            @Override
            public void run() {
                drawFrame();
                if (visible) {
                    handler.postDelayed(this, 60L);
                }
            }
        };

        @Override
        public void onVisibilityChanged(boolean visible) {
            this.visible = visible;
            handler.removeCallbacks(drawRunner);
            if (visible) {
                handler.post(drawRunner);
            }
        }

        @Override
        public void onSurfaceDestroyed(SurfaceHolder holder) {
            super.onSurfaceDestroyed(holder);
            visible = false;
            handler.removeCallbacks(drawRunner);
        }

        private Bitmap loadAssetBitmap(String assetPath) {
            try (InputStream is = getApplicationContext().getAssets().open(assetPath)) {
                return BitmapFactory.decodeStream(is);
            } catch (Exception e) {
                return null;
            }
        }

        private void ensureAssets(String sceneId, String charId, boolean isRest) {
            if (!sceneId.equals(cachedScene) || cachedBg == null) {
                String bgFile = "wp/bg_courtyard.jpg";
                if ("window".equals(sceneId)) bgFile = "wp/bg_night.jpg";
                else if ("mountain".equals(sceneId)) bgFile = "wp/bg_mountain.jpg";
                else if ("sakura".equals(sceneId)) bgFile = "wp/bg_sakura.jpg";
                else if ("beach".equals(sceneId)) bgFile = "wp/bg_beach.jpg";
                Bitmap b = loadAssetBitmap(bgFile);
                if (b != null) {
                    cachedBg = b;
                    cachedScene = sceneId;
                }
            }

            String charKey = charId + "_" + (isRest ? "rest" : "act");
            if (!charKey.equals(cachedCharKey) || cachedChar == null) {
                String cf = "wp/char_den.png";
                if ("jiangshi".equals(charId)) cf = "wp/char_jiangshi.png";
                else if ("cat".equals(charId)) cf = "wp/char_cat.png";
                else if ("robot".equals(charId)) cf = "wp/char_robot.png";
                else if (isRest) cf = "wp/char_den_sleep.png";
                Bitmap c = loadAssetBitmap(cf);
                if (c != null) {
                    cachedChar = c;
                    cachedCharKey = charKey;
                }
            }
        }

        private void drawFrame() {
            SurfaceHolder holder = getSurfaceHolder();
            Canvas canvas = null;
            try {
                canvas = holder.lockCanvas();
                if (canvas == null) return;
                int w = canvas.getWidth();
                int h = canvas.getHeight();
                t += 0.06f;

                SharedPreferences sp = getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
                String sceneId = sp.getString("sceneId", "courtyard");
                String charId = sp.getString("charId", "den");
                String title = sp.getString("title", "พักผ่อน");
                String timeRange = sp.getString("timeRange", "00:00 - 23:59");
                boolean isRest = sp.getBoolean("isRest", true);
                float progress = Math.max(0.02f, Math.min(1f, sp.getFloat("progress", 0.35f)));

                ensureAssets(sceneId, charId, isRest);

                // 1. Draw full-bleed backdrop (centerCrop)
                canvas.drawColor(Color.parseColor("#0F172A"));
                if (cachedBg != null) {
                    float scale = Math.max((float) w / cachedBg.getWidth(), (float) h / cachedBg.getHeight());
                    int dw = Math.round(cachedBg.getWidth() * scale);
                    int dh = Math.round(cachedBg.getHeight() * scale);
                    int dx = (w - dw) / 2;
                    int dy = (h - dh) / 2;
                    canvas.drawBitmap(cachedBg, null, new Rect(dx, dy, dx + dw, dy + dh), paint);
                }

                // 2. Soft atmospheric dark gradient overlay
                paint.setShader(new LinearGradient(
                        0, 0, 0, h,
                        new int[]{Color.argb(105, 10, 16, 30), Color.argb(40, 15, 23, 42), Color.argb(165, 8, 12, 24)},
                        new float[]{0f, 0.48f, 1f},
                        Shader.TileMode.CLAMP
                ));
                canvas.drawRect(0, 0, w, h, paint);
                paint.setShader(null);

                // 3. Drifting golden fireflies
                for (float[] f : fireflies) {
                    float fx = w * f[0] + (float) Math.sin(t * 0.7f + f[2]) * 18f;
                    float fy = h * f[1] + (float) Math.cos(t * 0.55f + f[2]) * 24f;
                    float alpha = 0.35f + 0.55f * (float) (0.5 + 0.5 * Math.sin(t * 1.4f + f[2]));
                    float rad = w * 0.022f;
                    paint.setShader(new RadialGradient(
                            fx, fy, rad,
                            Color.argb((int) (alpha * 220), 253, 230, 138),
                            Color.argb(0, 253, 224, 71),
                            Shader.TileMode.CLAMP
                    ));
                    canvas.drawCircle(fx, fy, rad, paint);
                }
                paint.setShader(null);

                // 4. Center 3D Hourglass geometry
                float cx = w * 0.5f;
                float hgH = Math.min(h * 0.32f, w * 0.74f);
                float hgW = hgH * 0.62f;
                float topY = h * 0.46f - hgH * 0.5f;
                float midY = topY + hgH * 0.5f;
                float botY = topY + hgH;

                // Soft warm ambient halo behind hourglass
                paint.setShader(new RadialGradient(
                        cx, midY, hgH * 0.72f,
                        Color.argb(65, isRest ? 56 : 251, isRest ? 189 : 191, isRest ? 248 : 36),
                        Color.TRANSPARENT,
                        Shader.TileMode.CLAMP
                ));
                canvas.drawCircle(cx, midY, hgH * 0.72f, paint);
                paint.setShader(null);

                // Glass bulb paths
                Path topBulb = new Path();
                topBulb.moveTo(cx - hgW * 0.45f, topY + hgH * 0.06f);
                topBulb.lineTo(cx + hgW * 0.45f, topY + hgH * 0.06f);
                topBulb.cubicTo(cx + hgW * 0.45f, topY + hgH * 0.32f, cx + hgW * 0.14f, midY - hgH * 0.05f, cx + hgW * 0.03f, midY);
                topBulb.lineTo(cx - hgW * 0.03f, midY);
                topBulb.cubicTo(cx - hgW * 0.14f, midY - hgH * 0.05f, cx - hgW * 0.45f, topY + hgH * 0.32f, cx - hgW * 0.45f, topY + hgH * 0.06f);
                topBulb.close();

                Path botBulb = new Path();
                botBulb.moveTo(cx - hgW * 0.03f, midY);
                botBulb.lineTo(cx + hgW * 0.03f, midY);
                botBulb.cubicTo(cx + hgW * 0.14f, midY + hgH * 0.05f, cx + hgW * 0.45f, botY - hgH * 0.32f, cx + hgW * 0.45f, botY - hgH * 0.06f);
                botBulb.lineTo(cx - hgW * 0.45f, botY - hgH * 0.06f);
                botBulb.cubicTo(cx - hgW * 0.45f, botY - hgH * 0.32f, cx - hgW * 0.14f, midY + hgH * 0.05f, cx - hgW * 0.03f, midY);
                botBulb.close();

                // Glass fill
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(Color.argb(125, 30, 41, 59));
                canvas.drawPath(topBulb, paint);
                canvas.drawPath(botBulb, paint);

                int sandTopColor = isRest ? Color.parseColor("#67E8F9") : Color.parseColor("#FCD34D");
                int sandBotColor = isRest ? Color.parseColor("#0284C7") : Color.parseColor("#D97706");

                // Top sand clipped
                canvas.save();
                canvas.clipPath(topBulb);
                float topSandStart = topY + hgH * 0.06f + (midY - (topY + hgH * 0.06f)) * progress;
                paint.setShader(new LinearGradient(cx, topSandStart, cx, midY, sandTopColor, sandBotColor, Shader.TileMode.CLAMP));
                canvas.drawRect(cx - hgW * 0.5f, topSandStart, cx + hgW * 0.5f, midY, paint);
                paint.setShader(null);
                canvas.restore();

                // Bottom sand clipped
                canvas.save();
                canvas.clipPath(botBulb);
                float botSandTop = (botY - hgH * 0.06f) - ((botY - hgH * 0.06f) - midY) * progress;
                paint.setShader(new LinearGradient(cx, botSandTop, cx, botY, sandTopColor, sandBotColor, Shader.TileMode.CLAMP));
                canvas.drawRect(cx - hgW * 0.5f, botSandTop, cx + hgW * 0.5f, botY, paint);
                paint.setShader(null);
                canvas.restore();

                // Glass strokes
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(Math.max(3f, hgW * 0.025f));
                paint.setColor(Color.argb(190, 226, 232, 240));
                canvas.drawPath(topBulb, paint);
                canvas.drawPath(botBulb, paint);

                // Brass side pillars
                paint.setStyle(Paint.Style.FILL);
                float pillarW = hgW * 0.048f;
                paint.setColor(Color.parseColor("#D4A359"));
                canvas.drawRoundRect(new RectF(cx - hgW * 0.5f - pillarW * 0.5f, topY + hgH * 0.05f, cx - hgW * 0.5f + pillarW * 0.5f, botY - hgH * 0.05f), 8f, 8f, paint);
                canvas.drawRoundRect(new RectF(cx + hgW * 0.5f - pillarW * 0.5f, topY + hgH * 0.05f, cx + hgW * 0.5f + pillarW * 0.5f, botY - hgH * 0.05f), 8f, 8f, paint);

                // Wood & brass top/bottom caps
                float capH = hgH * 0.068f;
                paint.setColor(Color.parseColor("#4A372A"));
                canvas.drawRoundRect(new RectF(cx - hgW * 0.58f, topY, cx + hgW * 0.58f, topY + capH), 14f, 14f, paint);
                canvas.drawRoundRect(new RectF(cx - hgW * 0.58f, botY - capH, cx + hgW * 0.58f, botY), 14f, 14f, paint);
                paint.setColor(Color.parseColor("#D4A359"));
                canvas.drawRect(cx - hgW * 0.56f, topY + capH - 4f, cx + hgW * 0.56f, topY + capH, paint);
                canvas.drawRect(cx - hgW * 0.56f, botY - capH, cx + hgW * 0.56f, botY - capH + 4f, paint);

                // Center brass neck collar
                canvas.drawRoundRect(new RectF(cx - hgW * 0.075f, midY - hgH * 0.025f, cx + hgW * 0.075f, midY + hgH * 0.025f), 6f, 6f, paint);

                // 5. Animated Character sitting/breathing on top cap!
                if (cachedChar != null) {
                    float bob = (float) Math.sin(t * 1.15f) * 6f;
                    float charSize = hgW * 0.56f;
                    float charLeft = cx - charSize * 0.5f;
                    float charTop = topY - charSize * 0.84f + bob;
                    canvas.drawBitmap(cachedChar, null, new RectF(charLeft, charTop, charLeft + charSize, charTop + charSize), paint);
                }

                // 6. Clean 24h status pill below the hourglass
                Calendar cal = Calendar.getInstance();
                String clockStr = String.format("%02d:%02d", cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE));
                float pillW = w * 0.66f;
                float pillH = h * 0.095f;
                float pillLeft = cx - pillW * 0.5f;
                float pillTop = botY + hgH * 0.08f;

                paint.setStyle(Paint.Style.FILL);
                paint.setColor(Color.argb(145, 10, 16, 30));
                canvas.drawRoundRect(new RectF(pillLeft, pillTop, pillLeft + pillW, pillTop + pillH), 28f, 28f, paint);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(2.5f);
                paint.setColor(Color.argb(175, 229, 169, 76));
                canvas.drawRoundRect(new RectF(pillLeft, pillTop, pillLeft + pillW, pillTop + pillH), 28f, 28f, paint);

                paint.setStyle(Paint.Style.FILL);
                paint.setTextAlign(Paint.Align.CENTER);
                paint.setColor(Color.parseColor("#FEF3C7"));
                paint.setTextSize(pillH * 0.36f);
                canvas.drawText(clockStr + "  ·  " + title, cx, pillTop + pillH * 0.45f, paint);

                paint.setColor(Color.parseColor("#F5B951"));
                paint.setTextSize(pillH * 0.24f);
                canvas.drawText(timeRange, cx, pillTop + pillH * 0.77f, paint);

            } catch (Exception ignored) {
            } finally {
                if (canvas != null) {
                    try {
                        holder.unlockCanvasAndPost(canvas);
                    } catch (Exception ignored) {}
                }
            }
        }
    }
}
