package com.hutao.launcher.prefs.screens;

import android.app.Activity;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.preference.Preference;

import com.hutao.launcher.LauncherActivity;
import com.hutao.launcher.R;
import com.hutao.launcher.prefs.CustomSeekBarPreference;
import com.hutao.launcher.prefs.LauncherPreferences;
import com.hutao.launcher.ui.HuTaoColorPickerDialog;
import com.hutao.launcher.ui.HuTaoThemeManager;

public class LauncherPreferenceAppearanceFragment extends LauncherPreferenceFragment {

    private final ActivityResultLauncher<String> mPickBgLauncher =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri == null || getContext() == null) return;
                boolean ok = HuTaoThemeManager.saveCustomBackground(getContext(), uri);
                if (ok) {
                    Toast.makeText(getContext(), "Đã cập nhật ảnh nền tùy chỉnh!", Toast.LENGTH_SHORT).show();
                    notifyActivityThemeChanged();
                } else {
                    Toast.makeText(getContext(), "Không thể đọc tệp ảnh đã chọn.", Toast.LENGTH_SHORT).show();
                }
            });

    @Override
    public void onCreatePreferences(Bundle b, String str) {
        addPreferencesFromResource(R.xml.pref_appearance);

        CustomSeekBarPreference blurBar = requirePreference(HuTaoThemeManager.KEY_BG_BLUR, CustomSeekBarPreference.class);
        blurBar.setSuffix(" px");
        blurBar.setValue(HuTaoThemeManager.getBgBlurRadius(requireContext()));

        CustomSeekBarPreference dimBar = requirePreference(HuTaoThemeManager.KEY_BG_OPACITY, CustomSeekBarPreference.class);
        dimBar.setSuffix(" %");
        dimBar.setValue(HuTaoThemeManager.getBgDimOpacity(requireContext()));

        CustomSeekBarPreference cardBar = requirePreference(HuTaoThemeManager.KEY_CARD_OPACITY, CustomSeekBarPreference.class);
        cardBar.setSuffix(" %");
        cardBar.setValue(HuTaoThemeManager.getCardOpacity(requireContext()));

        requirePreference("hutao_ui_pick_custom_color").setOnPreferenceClickListener(p -> {
            HuTaoColorPickerDialog.show(requireContext(), HuTaoThemeManager.getCustomColor(requireContext()), selectedColor -> {
                if (LauncherPreferences.DEFAULT_PREF != null) {
                    LauncherPreferences.DEFAULT_PREF.edit()
                            .putString(HuTaoThemeManager.KEY_COLOR_THEME, HuTaoThemeManager.THEME_CUSTOM)
                            .putInt(HuTaoThemeManager.KEY_CUSTOM_COLOR, selectedColor)
                            .apply();
                }
                Toast.makeText(requireContext(), "Đã áp dụng màu chủ đề tùy chỉnh!", Toast.LENGTH_SHORT).show();
                notifyActivityThemeChanged();
            });
            return true;
        });

        requirePreference("hutao_ui_pick_background").setOnPreferenceClickListener(p -> {
            mPickBgLauncher.launch("image/*");
            return true;
        });

        requirePreference("hutao_ui_clear_background").setOnPreferenceClickListener(p -> {
            HuTaoThemeManager.clearCustomBackground(requireContext());
            Toast.makeText(requireContext(), "Đã xóa ảnh nền tùy chỉnh.", Toast.LENGTH_SHORT).show();
            notifyActivityThemeChanged();
            return true;
        });

        requirePreference("hutao_ui_reset_all").setOnPreferenceClickListener(p -> {
            HuTaoThemeManager.resetAllAppearance(requireContext());
            Toast.makeText(requireContext(), "Đã khôi phục giao diện mặc định HuTao!", Toast.LENGTH_SHORT).show();
            notifyActivityThemeChanged();
            setPreferenceScreen(null);
            onCreatePreferences(null, null);
            return true;
        });
    }

    @Override
    public void onSharedPreferenceChanged(SharedPreferences p, String s) {
        super.onSharedPreferenceChanged(p, s);
        if (HuTaoThemeManager.KEY_COLOR_THEME.equals(s)
                && HuTaoThemeManager.THEME_CUSTOM.equals(HuTaoThemeManager.getThemeId(requireContext()))) {
            Preference customPref = findPreference("hutao_ui_pick_custom_color");
            if (customPref != null) customPref.performClick();
        }
        notifyActivityThemeChanged();
    }

    private void notifyActivityThemeChanged() {
        Activity act = getActivity();
        if (act instanceof LauncherActivity) {
            ((LauncherActivity) act).refreshLauncherTheme();
        }
    }
}
