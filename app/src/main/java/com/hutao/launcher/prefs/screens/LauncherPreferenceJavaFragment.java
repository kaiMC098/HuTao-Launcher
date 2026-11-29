package com.hutao.launcher.prefs.screens;

import static com.hutao.launcher.Architecture.is32BitsDevice;
import static com.hutao.launcher.Tools.getTotalDeviceMemory;

import android.os.Bundle;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.preference.EditTextPreference;

import com.hutao.launcher.R;
import com.hutao.launcher.Tools;
import com.hutao.launcher.contracts.OpenDocumentWithExtension;
import com.hutao.launcher.multirt.MultiRTConfigDialog;
import com.hutao.launcher.prefs.CustomSeekBarPreference;
import com.hutao.launcher.prefs.LauncherPreferences;

public class LauncherPreferenceJavaFragment extends LauncherPreferenceFragment {
    private MultiRTConfigDialog mDialogScreen;
    private final ActivityResultLauncher<Object> mVmInstallLauncher =
            registerForActivityResult(new OpenDocumentWithExtension("xz"), (data)->{
                if(data != null) Tools.installRuntimeFromUri(getContext(), data);
            });

    @Override
    public void onCreatePreferences(Bundle b, String str) {
        int ramAllocation = LauncherPreferences.PREF_RAM_ALLOCATION;
        // Triggers a write for some reason
        addPreferencesFromResource(R.xml.pref_java);

        CustomSeekBarPreference memorySeekbar = requirePreference("allocation",
                CustomSeekBarPreference.class);

        int maxRAM;
        int deviceRam = getTotalDeviceMemory(memorySeekbar.getContext());

        if(is32BitsDevice() || deviceRam < 2048) maxRAM = Math.min(1024, deviceRam);
        else maxRAM = deviceRam - (deviceRam < 3064 ? 800 : 1024); //To have a minimum for the device to breathe

        memorySeekbar.setMaxKeepIncrement(maxRAM);
        memorySeekbar.setValue(ramAllocation);
        memorySeekbar.setSuffix(" MB");

        EditTextPreference editJVMArgs = findPreference("javaArgs");
        if (editJVMArgs != null) {
            editJVMArgs.setOnBindEditTextListener(TextView::setSingleLine);
        }

        requirePreference("install_jre").setOnPreferenceClickListener(preference->{
            openMultiRTDialog();
            return true;
        });

        requirePreference("smart_ram_suggest").setOnPreferenceClickListener(preference -> {
            int bestRam = LauncherPreferences.findBestRAMAllocation(requireContext());
            bestRam = Math.min(bestRam, maxRAM);
            memorySeekbar.setValue(bestRam);
            LauncherPreferences.PREF_RAM_ALLOCATION = bestRam;
            if (LauncherPreferences.DEFAULT_PREF != null) {
                LauncherPreferences.DEFAULT_PREF.edit().putInt("allocation", bestRam).apply();
            }
            Toast.makeText(requireContext(), "Đã đặt RAM tối ưu: " + bestRam + " MB", Toast.LENGTH_SHORT).show();
            return true;
        });
    }

    private void openMultiRTDialog() {
        if (mDialogScreen == null) {
            mDialogScreen = new MultiRTConfigDialog();
            mDialogScreen.prepare(getContext(), mVmInstallLauncher);
        }
        mDialogScreen.show();
    }
}
