package com.hutao.launcher.fragments;

import com.hutao.launcher.modloaders.FabriclikeUtils;
import com.hutao.launcher.modloaders.ModloaderListenerProxy;

public class FabricInstallFragment extends FabriclikeInstallFragment {

    public static final String TAG = "FabricInstallFragment";

    public FabricInstallFragment() {
        super(FabriclikeUtils.FABRIC_UTILS, TAG);
    }
}
