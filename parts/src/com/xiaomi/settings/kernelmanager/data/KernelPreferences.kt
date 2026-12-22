package com.xiaomi.settings.kernelmanager.data

import android.content.Context
import android.content.SharedPreferences

class KernelPreferences(context: Context) {
    private val prefs: SharedPreferences = context.createDeviceProtectedStorageContext()
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var applyOnBoot: Boolean
        get() = prefs.getBoolean(KEY_APPLY_ON_BOOT, false)
        set(value) {
            prefs.edit().putBoolean(KEY_APPLY_ON_BOOT, value).apply()
        }

    fun wantCpuMin(id: String): Long? = readLong("want_min_$id")

    fun wantCpuMax(id: String): Long? = readLong("want_max_$id")

    fun wantCpuGovernor(id: String): String? = prefs.getString("want_gov_$id", null)

    fun putWantCpu(id: String, min: Long, max: Long) {
        prefs.edit()
            .putLong("want_min_$id", min)
            .putLong("want_max_$id", max)
            .commit()
    }

    fun putWantCpuGovernor(id: String, governor: String) {
        prefs.edit().putString("want_gov_$id", governor).apply()
    }

    fun wantGpuMin(): Long? = readLong(KEY_WANT_GPU_MIN)

    fun wantGpuMax(): Long? = readLong(KEY_WANT_GPU_MAX)

    fun putWantGpu(min: Long, max: Long) {
        prefs.edit()
            .putLong(KEY_WANT_GPU_MIN, min)
            .putLong(KEY_WANT_GPU_MAX, max)
            .apply()
    }

    fun defaultCpuMin(id: String): Long? = readLong("default_min_$id")

    fun defaultCpuMax(id: String): Long? = readLong("default_max_$id")

    fun defaultCpuGovernor(id: String): String? = prefs.getString("default_gov_$id", null)

    fun putDefaultCpuIfAbsent(id: String, min: Long?, max: Long?, governor: String?) {
        val editor = prefs.edit()
        if (min != null && !prefs.contains("default_min_$id")) {
            editor.putLong("default_min_$id", min)
        }
        if (max != null && !prefs.contains("default_max_$id")) {
            editor.putLong("default_max_$id", max)
        }
        if (governor != null && !prefs.contains("default_gov_$id")) {
            editor.putString("default_gov_$id", governor)
        }
        editor.apply()
    }

    fun defaultGpuMin(): Long? = readLong(KEY_DEFAULT_GPU_MIN)

    fun defaultGpuMax(): Long? = readLong(KEY_DEFAULT_GPU_MAX)

    fun putDefaultGpuIfAbsent(min: Long?, max: Long?) {
        val editor = prefs.edit()
        if (min != null && !prefs.contains(KEY_DEFAULT_GPU_MIN)) {
            editor.putLong(KEY_DEFAULT_GPU_MIN, min)
        }
        if (max != null && !prefs.contains(KEY_DEFAULT_GPU_MAX)) {
            editor.putLong(KEY_DEFAULT_GPU_MAX, max)
        }
        editor.apply()
    }

    fun hasAnyDefaults(): Boolean {
        return prefs.all.keys.any { it.startsWith("default_") }
    }

    private fun readLong(key: String): Long? {
        val value = prefs.getLong(key, Long.MIN_VALUE)
        return if (value == Long.MIN_VALUE) null else value
    }

    private companion object {
        const val PREFS_NAME = "kernel_manager"
        const val KEY_APPLY_ON_BOOT = "apply_on_boot"
        const val KEY_WANT_GPU_MIN = "want_gpu_min"
        const val KEY_WANT_GPU_MAX = "want_gpu_max"
        const val KEY_DEFAULT_GPU_MIN = "default_gpu_min"
        const val KEY_DEFAULT_GPU_MAX = "default_gpu_max"
    }
}
