package com.hutao.launcher.widgets.mcgui;

import android.content.Context;
import android.util.AttributeSet;
import android.util.TypedValue;

import androidx.core.content.res.ResourcesCompat;

import com.hutao.launcher.R;
import com.hutao.launcher.ui.HuTaoThemeManager;

public class MineButton extends androidx.appcompat.widget.AppCompatButton {

    public MineButton(Context ctx) {
        this(ctx, null);
    }

    public MineButton(Context ctx, AttributeSet attrs) {
        super(ctx, attrs);
        init();
    }

    public void init() {
        setTypeface(ResourcesCompat.getFont(getContext(), R.font.noto_sans_bold));
        setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimensionPixelSize(R.dimen._13ssp));
        refreshTheme();
    }

    public void refreshTheme() {
        try {
            setBackground(HuTaoThemeManager.createPrimaryButtonDrawable(getContext()));
        } catch (Throwable ignored) {
            setBackground(ResourcesCompat.getDrawable(getResources(), R.drawable.mine_button_background, null));
        }
    }
}
