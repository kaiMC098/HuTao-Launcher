package com.hutao.launcher

import android.content.Context
import android.content.SharedPreferences
import com.hutao.launcher.value.MinecraftAccount

object HuTaoProfile {
    private const val PROFILE_PREF = "hutao_profile"
    private const val PROFILE_PREF_FILE = "file"

    @JvmStatic
    fun getPrefs(ctx: Context): SharedPreferences =
        ctx.getSharedPreferences(PROFILE_PREF, Context.MODE_PRIVATE)

    @JvmStatic
    fun getCurrentProfileContent(ctx: Context, profileName: String?): MinecraftAccount? {
        val target = profileName ?: getCurrentProfileName(ctx)
        return MinecraftAccount.load(target)
    }

    @JvmStatic
    fun getCurrentProfileName(ctx: Context): String {
        var name = getPrefs(ctx).getString(PROFILE_PREF_FILE, "") ?: ""
        val accountDir = Tools.DIR_ACCOUNT_NEW
        if (name.isNotEmpty() && accountDir != null && name.startsWith(accountDir) && name.endsWith(".json")) {
            name = name.substring(0, name.length - 5).replace(accountDir, "").replace(".json", "")
            setCurrentProfile(ctx, name)
        }
        return name
    }

    @JvmStatic
    fun setCurrentProfile(ctx: Context, obj: Any?) {
        val pref = getPrefs(ctx).edit()
        try {
            when (obj) {
                is String -> pref.putString(PROFILE_PREF_FILE, obj)
                null -> pref.putString(PROFILE_PREF_FILE, "")
                else -> throw IllegalArgumentException("Profile must be String or null")
            }
        } finally {
            pref.apply()
        }
    }
}
