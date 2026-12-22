package com.xiaomi.settings.kernelmanager.boot

import android.content.Context
import android.util.Log
import com.xiaomi.settings.kernelmanager.data.KernelRepository
import com.xiaomi.settings.kernelmanager.data.WriteResult

private const val TAG = "KernelManager"

object BootApply {
    fun apply(context: Context) {
        val repository = KernelRepository(context)
        if (!repository.applyOnBoot) {
            return
        }
        when (val result = repository.applyStored()) {
            is WriteResult.Success -> Log.i(TAG, "Boot values applied")
            is WriteResult.Failure -> Log.w(TAG, "Boot apply failed: ${result.message}")
        }
    }
}
