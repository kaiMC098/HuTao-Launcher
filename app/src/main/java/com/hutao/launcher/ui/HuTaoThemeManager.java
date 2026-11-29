package com.hutao.launcher.ui;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.RenderEffect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.net.Uri;
import android.os.Build;
import android.util.Log;
import android.view.View;
import android.widget.ImageView;

import androidx.core.graphics.ColorUtils;

import com.hutao.launcher.R;
import com.hutao.launcher.prefs.LauncherPreferences;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;

/**
 * Unified ZalithLauncher 2-style Appearance & Hu Tao Theme Engine.
 * Supports 8 built-in palettes (HuTao Crimson + 7 Zalith2 ColorThemes), custom Hex color,
 * custom background image with blur & dim overlay, glassmorphic card opacity, corner radius,
 * ambient particle effects, fullscreen mode, and page swap animations.
 */
public final class HuTaoThemeManager {
    private static final String TAG = "HuTaoThemeManager";
    private static final String CUSTOM_BG_FILENAME = "hutao_custom_bg.jpg";

    public static final String KEY_COLOR_THEME = "hutao_ui_color_theme";
    public static final String KEY_CUSTOM_COLOR = "hutao_ui_custom_color";
    public static final String KEY_BG_OPACITY = "hutao_ui_bg_opacity";
    public static final String KEY_BG_BLUR = "hutao_ui_bg_blur";
    public static final String KEY_CARD_OPACITY = "hutao_ui_card_opacity";
    public static final String KEY_CORNER_STYLE = "hutao_ui_corner_style";
    public static final String KEY_AMBIENT_EFFECT = "hutao_ui_ambient_effect";
    public static final String KEY_FULLSCREEN = "hutao_ui_fullscreen";
    public static final String KEY_SWAP_ANIM = "hutao_ui_swap_anim";
    public static final String KEY_WELCOME_TEXT = "hutao_ui_welcome_text";
    public static final String KEY_SHOW_STATUS_CHIPS = "hutao_ui_show_chips";
    public static final String KEY_SHOW_MEMORY_CARD = "hutao_ui_show_memory";
    public static final String KEY_SHOW_RUST_BAR = "hutao_ui_show_rust_bar";

    public static final String THEME_HUTAO = "hutao_crimson";
    public static final String THEME_EMBERMIRE = "embermire";
    public static final String THEME_VELVET_ROSE = "velvet_rose";
    public static final String THEME_MISTWAVE = "mistwave";
    public static final String THEME_GLACIER = "glacier";
    public static final String THEME_VERDANT_FIELD = "verdant_field";
    public static final String THEME_URBAN_ASH = "urban_ash";
    public static final String THEME_VERDANT_DAWN = "verdant_dawn";
    public static final String THEME_CUSTOM = "custom";

    public static final class Palette {
        public final int primary;
        public final int primaryDark;
        public final int accent;
        public final int bgStart;
        public final int bgEnd;
        public final int cardBase;
        public final int topBarBase;
        public final int border;

        public Palette(int primary, int primaryDark, int accent, int bgStart, int bgEnd, int cardBase, int topBarBase, int border) {
            this.primary = primary;
            this.primaryDark = primaryDark;
            this.accent = accent;
            this.bgStart = bgStart;
            this.bgEnd = bgEnd;
            this.cardBase = cardBase;
            this.topBarBase = topBarBase;
            this.border = border;
        }
    }

    private static Bitmap sCachedBgBitmap;
    private static long sCachedBgModTime = -1L;

    private HuTaoThemeManager() {}

    private static SharedPreferences prefs(Context ctx) {
        if (LauncherPreferences.DEFAULT_PREF != null) return LauncherPreferences.DEFAULT_PREF;
        return ctx.getSharedPreferences("hutao_extract", Context.MODE_PRIVATE);
    }

    public static String getThemeId(Context ctx) {
        return prefs(ctx).getString(KEY_COLOR_THEME, THEME_HUTAO);
    }

    public static int getCustomColor(Context ctx) {
        return prefs(ctx).getInt(KEY_CUSTOM_COLOR, 0xFFE84C24);
    }

    public static int getBgDimOpacity(Context ctx) {
        return Math.max(0, Math.min(95, prefs(ctx).getInt(KEY_BG_OPACITY, 42)));
    }

    public static int getBgBlurRadius(Context ctx) {
        return Math.max(0, Math.min(25, prefs(ctx).getInt(KEY_BG_BLUR, 0)));
    }

    public static int getCardOpacity(Context ctx) {
        return Math.max(35, Math.min(100, prefs(ctx).getInt(KEY_CARD_OPACITY, 82)));
    }

    public static String getCornerStyle(Context ctx) {
        return prefs(ctx).getString(KEY_CORNER_STYLE, "zalith");
    }

    public static float getCornerRadiusPx(Context ctx) {
        float dp;
        String style = getCornerStyle(ctx);
        if ("compact".equals(style)) dp = 8f;
        else if ("soft".equals(style)) dp = 20f;
        else dp = 14f;
        return dp * ctx.getResources().getDisplayMetrics().density;
    }

    public static String getAmbientEffect(Context ctx) {
        return prefs(ctx).getString(KEY_AMBIENT_EFFECT, "hutao_embers");
    }

    public static boolean isFullscreenEnabled(Context ctx) {
        return prefs(ctx).getBoolean(KEY_FULLSCREEN, false);
    }

    public static boolean isSwapAnimEnabled(Context ctx) {
        return prefs(ctx).getBoolean(KEY_SWAP_ANIM, true);
    }

    public static String getWelcomeText(Context ctx) {
        String s = prefs(ctx).getString(KEY_WELCOME_TEXT, "Welcome back, Traveler!");
        return (s == null || s.trim().isEmpty()) ? "Welcome back, Traveler!" : s.trim();
    }

    public static boolean showStatusChips(Context ctx) {
        return prefs(ctx).getBoolean(KEY_SHOW_STATUS_CHIPS, true);
    }

    public static boolean showMemoryCard(Context ctx) {
        return prefs(ctx).getBoolean(KEY_SHOW_MEMORY_CARD, true);
    }

    public static boolean showRustBar(Context ctx) {
        return prefs(ctx).getBoolean(KEY_SHOW_RUST_BAR, true);
    }

    public static Palette getPalette(Context ctx) {
        String id = getThemeId(ctx);
        switch (id) {
            case THEME_EMBERMIRE:
                return new Palette(0xFFD65A31, 0xFFA63A17, 0xFFFE9A72, 0xFF3E140B, 0xFF1F0905, 0xFF2B100A, 0xFF47180E, 0xFF7A3220);
            case THEME_VELVET_ROSE:
                return new Palette(0xFFB55D86, 0xFF723D57, 0xFFFFB2D4, 0xFF361426, 0xFF1B0913, 0xFF270E1B, 0xFF42182F, 0xFF753B59);
            case THEME_MISTWAVE:
                return new Palette(0xFF4F8A93, 0xFF33595E, 0xFF9BE0EA, 0xFF12282B, 0xFF0A1618, 0xFF132427, 0xFF1A3337, 0xFF38656C);
            case THEME_GLACIER:
                return new Palette(0xFF1E88B5, 0xFF006684, 0xFF7AD7FF, 0xFF0C2333, 0xFF06131D, 0xFF0F2130, 0xFF143045, 0xFF2B6080);
            case THEME_VERDANT_FIELD:
                return new Palette(0xFF9A9124, 0xFF676014, 0xFFEFE58B, 0xFF2B280D, 0xFF161407, 0xFF23200B, 0xFF363110, 0xFF6B6326);
            case THEME_URBAN_ASH:
                return new Palette(0xFF7D7D82, 0xFF525256, 0xFFD2D2D8, 0xFF242428, 0xFF121215, 0xFF1E1E22, 0xFF2D2D33, 0xFF56565E);
            case THEME_VERDANT_DAWN:
                return new Palette(0xFF2A8A44, 0xFF145926, 0xFF8BE8A2, 0xFF0D2B16, 0xFF07160B, 0xFF102416, 0xFF163820, 0xFF2F6E42);
            case THEME_CUSTOM:
                return buildCustomPalette(getCustomColor(ctx));
            case THEME_HUTAO:
            default:
                return new Palette(0xFFE84C24, 0xFFC23614, 0xFFF5B041, 0xFF471115, 0xFF210709, 0xFF2B0C0E, 0xFF4D1318, 0xFF6D282D);
        }
    }

    private static Palette buildCustomPalette(int seedColor) {
        int opaqueSeed = seedColor | 0xFF000000;
        float[] hsl = new float[3];
        ColorUtils.colorToHSL(opaqueSeed, hsl);
        int primary = ColorUtils.HSLToColor(new float[]{hsl[0], Math.max(0.45f, hsl[1]), Math.max(0.42f, Math.min(0.60f, hsl[2]))});
        int primaryDark = ColorUtils.HSLToColor(new float[]{hsl[0], Math.max(0.45f, hsl[1]), Math.max(0.28f, hsl[2] * 0.72f)});
        int accent = ColorUtils.HSLToColor(new float[]{(hsl[0] + 24f) % 360f, Math.min(0.95f, hsl[1] + 0.15f), 0.68f});
        int bgStart = ColorUtils.HSLToColor(new float[]{hsl[0], Math.min(0.60f, hsl[1] * 0.75f), 0.15f});
        int bgEnd = ColorUtils.HSLToColor(new float[]{hsl[0], Math.min(0.55f, hsl[1] * 0.65f), 0.07f});
        int cardBase = ColorUtils.HSLToColor(new float[]{hsl[0], Math.min(0.55f, hsl[1] * 0.68f), 0.11f});
        int topBarBase = ColorUtils.HSLToColor(new float[]{hsl[0], Math.min(0.58f, hsl[1] * 0.72f), 0.17f});
        int border = ColorUtils.HSLToColor(new float[]{hsl[0], Math.min(0.55f, hsl[1] * 0.65f), 0.30f});
        return new Palette(primary, primaryDark, accent, bgStart, bgEnd, cardBase, topBarBase, border);
    }

    public static int withAlphaPct(int color, int opacityPct) {
        int alpha = Math.round((Math.max(0, Math.min(100, opacityPct)) / 100f) * 255f);
        return ColorUtils.setAlphaComponent(color, alpha);
    }

    public static Drawable createPrimaryButtonDrawable(Context ctx) {
        Palette p = getPalette(ctx);
        float radius = getCornerRadiusPx(ctx);
        int strokePx = Math.max(1, (int) (ctx.getResources().getDisplayMetrics().density));

        GradientDrawable normal = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{p.primary, p.primaryDark}
        );
        normal.setCornerRadius(radius);
        normal.setStroke(strokePx, ColorUtils.setAlphaComponent(p.accent, 140));

        GradientDrawable pressed = new GradientDrawable();
        pressed.setColor(p.primaryDark);
        pressed.setCornerRadius(radius);
        pressed.setStroke(strokePx, p.accent);

        GradientDrawable disabled = new GradientDrawable();
        disabled.setColor(withAlphaPct(p.cardBase, 75));
        disabled.setCornerRadius(radius);

        StateListDrawable sld = new StateListDrawable();
        sld.addState(new int[]{android.R.attr.state_pressed}, pressed);
        sld.addState(new int[]{-android.R.attr.state_enabled}, disabled);
        sld.addState(new int[]{}, normal);
        return sld;
    }

    public static Drawable createGlassCardDrawable(Context ctx, boolean interactive) {
        Palette p = getPalette(ctx);
        int opacity = getCardOpacity(ctx);
        float radius = getCornerRadiusPx(ctx);
        int strokePx = Math.max(1, (int) (ctx.getResources().getDisplayMetrics().density));

        GradientDrawable normal = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{
                        withAlphaPct(ColorUtils.blendARGB(p.cardBase, Color.WHITE, 0.05f), opacity),
                        withAlphaPct(p.cardBase, Math.min(100, opacity + 6))
                }
        );
        normal.setCornerRadius(radius);
        normal.setStroke(strokePx, ColorUtils.setAlphaComponent(p.border, 210));

        if (!interactive) return normal;

        GradientDrawable pressed = new GradientDrawable();
        pressed.setColor(withAlphaPct(ColorUtils.blendARGB(p.cardBase, p.primary, 0.30f), Math.min(100, opacity + 12)));
        pressed.setCornerRadius(radius);
        pressed.setStroke(strokePx, p.primary);

        StateListDrawable sld = new StateListDrawable();
        sld.addState(new int[]{android.R.attr.state_pressed}, pressed);
        sld.addState(new int[]{}, normal);
        return sld;
    }

    public static Drawable createTopBarDrawable(Context ctx) {
        Palette p = getPalette(ctx);
        int opacity = Math.min(100, getCardOpacity(ctx) + 8);
        float r = getCornerRadiusPx(ctx);
        int strokePx = Math.max(1, (int) (ctx.getResources().getDisplayMetrics().density));

        GradientDrawable gd = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{withAlphaPct(p.topBarBase, opacity), withAlphaPct(p.cardBase, opacity)}
        );
        gd.setCornerRadii(new float[]{0f, 0f, 0f, 0f, r, r, r, r});
        gd.setStroke(strokePx, ColorUtils.setAlphaComponent(p.border, 220));
        return gd;
    }

    public static Drawable createStatusChipDrawable(Context ctx) {
        Palette p = getPalette(ctx);
        float r = 12f * ctx.getResources().getDisplayMetrics().density;
        int strokePx = Math.max(1, (int) (ctx.getResources().getDisplayMetrics().density));
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(ColorUtils.setAlphaComponent(p.cardBase, 205));
        gd.setCornerRadius(r);
        gd.setStroke(strokePx, ColorUtils.setAlphaComponent(p.accent, 175));
        return gd;
    }

    public static Drawable createPillDrawable(Context ctx) {
        Palette p = getPalette(ctx);
        float r = 20f * ctx.getResources().getDisplayMetrics().density;
        int strokePx = Math.max(1, (int) (ctx.getResources().getDisplayMetrics().density));
        GradientDrawable normal = new GradientDrawable();
        normal.setColor(withAlphaPct(p.topBarBase, Math.min(100, getCardOpacity(ctx) + 4)));
        normal.setCornerRadius(r);
        normal.setStroke(strokePx, ColorUtils.setAlphaComponent(p.border, 225));

        GradientDrawable pressed = new GradientDrawable();
        pressed.setColor(withAlphaPct(p.primary, 65));
        pressed.setCornerRadius(r);
        pressed.setStroke(strokePx, p.accent);

        StateListDrawable sld = new StateListDrawable();
        sld.addState(new int[]{android.R.attr.state_pressed}, pressed);
        sld.addState(new int[]{}, normal);
        return sld;
    }

    public static Drawable createBadgeDrawable(Context ctx) {
        Palette p = getPalette(ctx);
        float r = 6f * ctx.getResources().getDisplayMetrics().density;
        GradientDrawable gd = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{p.primary, p.accent}
        );
        gd.setCornerRadius(r);
        return gd;
    }

    public static Drawable createInputFieldDrawable(Context ctx) {
        Palette p = getPalette(ctx);
        float r = Math.max(8f * ctx.getResources().getDisplayMetrics().density, getCornerRadiusPx(ctx) * 0.72f);
        int strokePx = Math.max(1, (int) (ctx.getResources().getDisplayMetrics().density));
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(withAlphaPct(p.bgEnd, Math.min(100, getCardOpacity(ctx) + 10)));
        gd.setCornerRadius(r);
        gd.setStroke(strokePx, p.border);
        return gd;
    }

    public static Drawable createSidebarDrawable(Context ctx) {
        Palette p = getPalette(ctx);
        int opacity = Math.min(100, getCardOpacity(ctx) + 12);
        float r = getCornerRadiusPx(ctx);
        int strokePx = Math.max(1, (int) (ctx.getResources().getDisplayMetrics().density));
        GradientDrawable gd = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{withAlphaPct(p.topBarBase, opacity), withAlphaPct(p.bgEnd, opacity)}
        );
        gd.setCornerRadii(new float[]{0f, 0f, r, r, r, r, 0f, 0f});
        gd.setStroke(strokePx, ColorUtils.setAlphaComponent(p.border, 220));
        return gd;
    }

    public static Drawable createNavItemDrawable(Context ctx, boolean selected) {
        Palette p = getPalette(ctx);
        float r = Math.max(10f * ctx.getResources().getDisplayMetrics().density, getCornerRadiusPx(ctx) * 0.78f);
        int strokePx = Math.max(1, (int) (ctx.getResources().getDisplayMetrics().density));
        if (selected) {
            GradientDrawable gd = new GradientDrawable(
                    GradientDrawable.Orientation.LEFT_RIGHT,
                    new int[]{
                            ColorUtils.setAlphaComponent(p.primary, 225),
                            ColorUtils.setAlphaComponent(p.primaryDark, 190)
                    }
            );
            gd.setCornerRadius(r);
            gd.setStroke(strokePx, ColorUtils.setAlphaComponent(p.accent, 210));
            return gd;
        }
        GradientDrawable normal = new GradientDrawable();
        normal.setColor(Color.TRANSPARENT);
        normal.setCornerRadius(r);

        GradientDrawable pressed = new GradientDrawable();
        pressed.setColor(withAlphaPct(p.primary, 28));
        pressed.setCornerRadius(r);
        pressed.setStroke(strokePx, ColorUtils.setAlphaComponent(p.border, 180));

        StateListDrawable sld = new StateListDrawable();
        sld.addState(new int[]{android.R.attr.state_pressed}, pressed);
        sld.addState(new int[]{}, normal);
        return sld;
    }

    public static Drawable createHeroScrimDrawable(Context ctx) {
        Palette p = getPalette(ctx);
        return new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{
                        Color.TRANSPARENT,
                        ColorUtils.setAlphaComponent(p.bgEnd, 90),
                        ColorUtils.setAlphaComponent(p.bgEnd, 235)
                }
        );
    }

    public static Drawable createPlayButtonDrawable(Context ctx) {
        Palette p = getPalette(ctx);
        float radius = getCornerRadiusPx(ctx);
        int strokePx = Math.max(1, (int) (1.5f * ctx.getResources().getDisplayMetrics().density));

        GradientDrawable normal = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{
                        ColorUtils.blendARGB(p.primary, p.accent, 0.14f),
                        p.primary,
                        p.primaryDark
                }
        );
        normal.setCornerRadius(radius);
        normal.setStroke(strokePx, ColorUtils.setAlphaComponent(p.accent, 210));

        GradientDrawable pressed = new GradientDrawable();
        pressed.setColor(p.primaryDark);
        pressed.setCornerRadius(radius);
        pressed.setStroke(strokePx, p.accent);

        StateListDrawable sld = new StateListDrawable();
        sld.addState(new int[]{android.R.attr.state_pressed}, pressed);
        sld.addState(new int[]{}, normal);
        return sld;
    }

    public static File getCustomBackgroundFile(Context ctx) {
        return new File(ctx.getFilesDir(), CUSTOM_BG_FILENAME);
    }

    public static boolean hasCustomBackground(Context ctx) {
        File f = getCustomBackgroundFile(ctx);
        return f.isFile() && f.length() > 0;
    }

    public static boolean saveCustomBackground(Context ctx, Uri uri) {
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            try (InputStream is = ctx.getContentResolver().openInputStream(uri)) {
                if (is == null) return false;
                BitmapFactory.decodeStream(is, null, bounds);
            }

            int maxDim = 1920;
            int sample = 1;
            int w = bounds.outWidth;
            int h = bounds.outHeight;
            while (w / sample > maxDim || h / sample > maxDim) {
                sample *= 2;
            }

            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = sample;
            Bitmap decoded;
            try (InputStream is = ctx.getContentResolver().openInputStream(uri)) {
                if (is == null) return false;
                decoded = BitmapFactory.decodeStream(is, null, opts);
            }
            if (decoded == null) return false;

            File outFile = getCustomBackgroundFile(ctx);
            try (FileOutputStream fos = new FileOutputStream(outFile)) {
                decoded.compress(Bitmap.CompressFormat.JPEG, 90, fos);
            }
            decoded.recycle();
            sCachedBgBitmap = null;
            sCachedBgModTime = -1L;
            return true;
        } catch (Throwable e) {
            Log.e(TAG, "Failed to import custom background", e);
            return false;
        }
    }

    public static void clearCustomBackground(Context ctx) {
        File f = getCustomBackgroundFile(ctx);
        if (f.exists()) f.delete();
        sCachedBgBitmap = null;
        sCachedBgModTime = -1L;
    }

    public static void resetAllAppearance(Context ctx) {
        clearCustomBackground(ctx);
        prefs(ctx).edit()
                .putString(KEY_COLOR_THEME, THEME_HUTAO)
                .putInt(KEY_CUSTOM_COLOR, 0xFFE84C24)
                .putInt(KEY_BG_OPACITY, 42)
                .putInt(KEY_BG_BLUR, 0)
                .putInt(KEY_CARD_OPACITY, 82)
                .putString(KEY_CORNER_STYLE, "zalith")
                .putString(KEY_AMBIENT_EFFECT, "hutao_embers")
                .putBoolean(KEY_FULLSCREEN, false)
                .putBoolean(KEY_SWAP_ANIM, true)
                .putString(KEY_WELCOME_TEXT, "Welcome back, Traveler!")
                .putBoolean(KEY_SHOW_STATUS_CHIPS, true)
                .putBoolean(KEY_SHOW_MEMORY_CARD, true)
                .putBoolean(KEY_SHOW_RUST_BAR, true)
                .apply();
    }

    public static void applyRootBackground(Context ctx, ImageView bgImage, View dimOverlay, HuTaoAmbientView ambientView) {
        Palette p = getPalette(ctx);
        int dimPct = getBgDimOpacity(ctx);
        int blurRadius = getBgBlurRadius(ctx);

        if (bgImage != null) {
            File customBg = getCustomBackgroundFile(ctx);
            if (customBg.isFile() && customBg.length() > 0) {
                long mod = customBg.lastModified();
                if (sCachedBgBitmap == null || sCachedBgBitmap.isRecycled() || sCachedBgModTime != mod) {
                    sCachedBgBitmap = BitmapFactory.decodeFile(customBg.getAbsolutePath());
                    sCachedBgModTime = mod;
                }
                if (sCachedBgBitmap != null) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        bgImage.setImageBitmap(sCachedBgBitmap);
                        if (blurRadius > 0) {
                            bgImage.setRenderEffect(RenderEffect.createBlurEffect(
                                    blurRadius, blurRadius, Shader.TileMode.CLAMP));
                        } else {
                            bgImage.setRenderEffect(null);
                        }
                    } else if (blurRadius > 0) {
                        bgImage.setImageBitmap(fastDownscaleBlur(sCachedBgBitmap, blurRadius));
                    } else {
                        bgImage.setImageBitmap(sCachedBgBitmap);
                    }
                    bgImage.setScaleType(ImageView.ScaleType.CENTER_CROP);
                }
            } else {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    bgImage.setRenderEffect(null);
                }
                GradientDrawable grad = new GradientDrawable(
                        GradientDrawable.Orientation.TL_BR,
                        new int[]{p.bgStart, ColorUtils.blendARGB(p.bgStart, p.bgEnd, 0.52f), p.bgEnd}
                );
                bgImage.setImageDrawable(grad);
                bgImage.setScaleType(ImageView.ScaleType.FIT_XY);
            }
        }

        if (dimOverlay != null) {
            boolean hasCustom = hasCustomBackground(ctx);
            int effectiveDim = hasCustom ? dimPct : Math.min(25, dimPct / 3);
            dimOverlay.setBackgroundColor(withAlphaPct(p.bgEnd, effectiveDim));
        }

        if (ambientView != null) {
            ambientView.configure(getAmbientEffect(ctx), p.primary, p.accent);
        }
    }

    private static Bitmap fastDownscaleBlur(Bitmap src, int radius) {
        int scale = Math.max(2, Math.min(16, radius / 2 + 2));
        int sw = Math.max(16, src.getWidth() / scale);
        int sh = Math.max(16, src.getHeight() / scale);
        Bitmap small = Bitmap.createScaledBitmap(src, sw, sh, true);
        return Bitmap.createScaledBitmap(small, src.getWidth(), src.getHeight(), true);
    }
}
