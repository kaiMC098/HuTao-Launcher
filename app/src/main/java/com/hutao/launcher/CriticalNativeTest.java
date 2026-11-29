package com.hutao.launcher;

import androidx.annotation.Keep;

import dalvik.annotation.optimization.CriticalNative;

@Keep
public class CriticalNativeTest {
    public static native void testCriticalNative(int arg0, int arg1);
    public static void invokeTest() {
        testCriticalNative(0, 0);
    }
}
