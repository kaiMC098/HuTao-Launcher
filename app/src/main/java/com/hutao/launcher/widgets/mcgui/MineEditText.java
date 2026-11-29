package com.hutao.launcher.widgets.mcgui;

import android.content.Context;
import android.util.AttributeSet;

import com.hutao.launcher.ui.HuTaoThemeManager;

public class MineEditText extends androidx.appcompat.widget.AppCompatEditText {
    public MineEditText(Context ctx) {
        super(ctx);
        init();
    }

    public MineEditText(Context ctx, AttributeSet attrs) {
        super(ctx, attrs);
        init();
    }

    public void init() {
        int padH = (int) (12 * getResources().getDisplayMetrics().density);
        int padV = (int) (8 * getResources().getDisplayMetrics().density);
        setPadding(padH, padV, padH, padV);
        try {
            setBackground(HuTaoThemeManager.createInputFieldDrawable(getContext()));
        } catch (Throwable ignored) {}
    }
}
