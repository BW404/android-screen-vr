package com.bw404.screenvr.core

import android.content.Context

/**
 * Single owner of persisted app settings. Encoding/parsing lives in the
 * pure core types ([StereoParams], [PopupRegion]); this object only moves
 * strings to and from SharedPreferences.
 */
object SettingsStore {
    private const val PREFS = "screenvr"
    private const val KEY_PARAMS = "stereo_params"
    private const val KEY_REGION = "popup_region"
    private const val KEY_LAST_URI = "last_uri"
    private const val KEY_LAST_KIND = "last_kind"

    fun loadParams(ctx: Context): StereoParams =
        parseStereoParams(prefs(ctx).getString(KEY_PARAMS, null) ?: StereoParams().encoded())

    fun saveParams(ctx: Context, p: StereoParams) {
        prefs(ctx).edit().putString(KEY_PARAMS, p.encoded()).apply()
    }

    fun loadPopupRegion(ctx: Context): PopupRegion =
        parsePopupRegion(prefs(ctx).getString(KEY_REGION, null) ?: PopupRegion(0f, 0f, 1f, 1f).encoded())

    fun savePopupRegion(ctx: Context, r: PopupRegion) {
        prefs(ctx).edit().putString(KEY_REGION, r.clamped().encoded()).apply()
    }

    fun loadLastMedia(ctx: Context): Pair<String, String>? {
        val uri = prefs(ctx).getString(KEY_LAST_URI, null) ?: return null
        val kind = prefs(ctx).getString(KEY_LAST_KIND, null) ?: return null
        return uri to kind
    }

    fun saveLastMedia(ctx: Context, uri: String, kind: String) {
        prefs(ctx).edit().putString(KEY_LAST_URI, uri).putString(KEY_LAST_KIND, kind).apply()
    }

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
