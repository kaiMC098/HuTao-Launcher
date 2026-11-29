package com.hutao.launcher.ui;

import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

import java.util.Locale;

/**
 * Custom HSV + Hex Color Picker inspired by ZalithLauncher 2's ColorPicker module.
 */
public final class HuTaoColorPickerDialog {
    public interface OnColorSelectedListener {
        void onColorSelected(int color);
    }

    private static final int[] QUICK_SWATCHES = new int[]{
            0xFFE84C24, 0xFFD65A31, 0xFFB55D86, 0xFF4F8A93,
            0xFF1E88B5, 0xFF9A9124, 0xFF2A8A44, 0xFF9B59B6
    };

    private HuTaoColorPickerDialog() {}

    public static void show(Context context, int initialColor, OnColorSelectedListener listener) {
        float d = context.getResources().getDisplayMetrics().density;
        int pad = (int) (16 * d);
        int gap = (int) (10 * d);

        final float[] hsv = new float[3];
        Color.colorToHSV(initialColor | 0xFF000000, hsv);
        final int[] currentColor = new int[]{initialColor | 0xFF000000};
        final boolean[] updatingFromSlider = new boolean[]{false};

        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(pad, pad, pad, pad);
        root.setBackgroundColor(Color.parseColor("#240A0D"));

        TextView preview = new TextView(context);
        preview.setGravity(Gravity.CENTER);
        preview.setTextColor(Color.WHITE);
        preview.setTextSize(14f);
        preview.setPadding(pad, (int) (14 * d), pad, (int) (14 * d));
        root.addView(preview);

        // Quick Swatches row
        LinearLayout swatchRow = new LinearLayout(context);
        swatchRow.setOrientation(LinearLayout.HORIZONTAL);
        swatchRow.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams swatchRowLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        swatchRowLp.topMargin = gap;
        root.addView(swatchRow, swatchRowLp);

        SeekBar sbHue = addSlider(root, context, "Sắc độ (Hue)", 360, Math.round(hsv[0]), gap);
        SeekBar sbSat = addSlider(root, context, "Độ bão hòa (Saturation)", 100, Math.round(hsv[1] * 100f), gap);
        SeekBar sbVal = addSlider(root, context, "Độ sáng (Brightness)", 100, Math.round(hsv[2] * 100f), gap);

        TextView hexLabel = new TextView(context);
        hexLabel.setText("Mã màu Hex (#RRGGBB)");
        hexLabel.setTextColor(Color.parseColor("#F5B041"));
        hexLabel.setTextSize(12f);
        LinearLayout.LayoutParams hlLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hlLp.topMargin = gap;
        root.addView(hexLabel, hlLp);

        EditText etHex = new EditText(context);
        etHex.setSingleLine(true);
        etHex.setTextColor(Color.WHITE);
        etHex.setText(String.format(Locale.US, "#%06X", (0xFFFFFF & currentColor[0])));
        root.addView(etHex);

        Runnable refreshPreview = () -> {
            GradientDrawable gd = new GradientDrawable();
            gd.setColor(currentColor[0]);
            gd.setCornerRadius(12f * d);
            preview.setBackground(gd);
            preview.setText(String.format(Locale.US, "Xem trước màu: #%06X", (0xFFFFFF & currentColor[0])));
        };
        refreshPreview.run();

        for (int swColor : QUICK_SWATCHES) {
            View sw = new View(context);
            GradientDrawable swBg = new GradientDrawable();
            swBg.setShape(GradientDrawable.OVAL);
            swBg.setColor(swColor);
            swBg.setStroke((int) (1.5f * d), Color.WHITE);
            sw.setBackground(swBg);
            int sz = (int) (28 * d);
            LinearLayout.LayoutParams swLp = new LinearLayout.LayoutParams(sz, sz);
            swLp.setMargins((int) (4 * d), 0, (int) (4 * d), 0);
            sw.setOnClickListener(v -> {
                currentColor[0] = swColor;
                Color.colorToHSV(swColor, hsv);
                updatingFromSlider[0] = true;
                sbHue.setProgress(Math.round(hsv[0]));
                sbSat.setProgress(Math.round(hsv[1] * 100f));
                sbVal.setProgress(Math.round(hsv[2] * 100f));
                etHex.setText(String.format(Locale.US, "#%06X", (0xFFFFFF & swColor)));
                updatingFromSlider[0] = false;
                refreshPreview.run();
            });
            swatchRow.addView(sw, swLp);
        }

        SeekBar.OnSeekBarChangeListener sliderListener = new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (!fromUser) return;
                hsv[0] = sbHue.getProgress();
                hsv[1] = sbSat.getProgress() / 100f;
                hsv[2] = sbVal.getProgress() / 100f;
                currentColor[0] = Color.HSVToColor(hsv);
                updatingFromSlider[0] = true;
                etHex.setText(String.format(Locale.US, "#%06X", (0xFFFFFF & currentColor[0])));
                updatingFromSlider[0] = false;
                refreshPreview.run();
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        };
        sbHue.setOnSeekBarChangeListener(sliderListener);
        sbSat.setOnSeekBarChangeListener(sliderListener);
        sbVal.setOnSeekBarChangeListener(sliderListener);

        etHex.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override
            public void afterTextChanged(Editable s) {
                if (updatingFromSlider[0]) return;
                String raw = s.toString().trim();
                if (!raw.startsWith("#")) raw = "#" + raw;
                if (raw.length() == 7) {
                    try {
                        int parsed = Color.parseColor(raw);
                        currentColor[0] = parsed | 0xFF000000;
                        Color.colorToHSV(currentColor[0], hsv);
                        sbHue.setProgress(Math.round(hsv[0]));
                        sbSat.setProgress(Math.round(hsv[1] * 100f));
                        sbVal.setProgress(Math.round(hsv[2] * 100f));
                        refreshPreview.run();
                    } catch (IllegalArgumentException ignored) {}
                }
            }
        });

        new AlertDialog.Builder(context)
                .setTitle("Chọn màu chủ đề tùy chỉnh")
                .setView(root)
                .setPositiveButton("Áp dụng màu", (dialog, which) -> {
                    if (listener != null) listener.onColorSelected(currentColor[0]);
                })
                .setNegativeButton("Hủy", null)
                .show();
    }

    private static SeekBar addSlider(LinearLayout root, Context ctx, String label, int max, int progress, int gap) {
        TextView tv = new TextView(ctx);
        tv.setText(label);
        tv.setTextColor(Color.parseColor("#F5B041"));
        tv.setTextSize(12f);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = gap;
        root.addView(tv, lp);

        SeekBar sb = new SeekBar(ctx);
        sb.setMax(max);
        sb.setProgress(Math.max(0, Math.min(max, progress)));
        root.addView(sb);
        return sb;
    }
}
