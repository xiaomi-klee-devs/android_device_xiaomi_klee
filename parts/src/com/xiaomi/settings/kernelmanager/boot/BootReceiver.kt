package com.xiaomi.settings.kernelmanager.boot

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log

private const val TAG = "KernelManager"

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_LOCKED_BOOT_COMPLETED -> {
                // Wait for BOOT_COMPLETED so the power HAL and thermal services are up.
                Log.i(TAG, "Locked boot completed; deferring stored values")
            }

            Intent.ACTION_BOOT_COMPLETED -> {
                val pendingResult = goAsync()
                val appContext = context.applicationContext
                Thread({
                    try {
                        // BOOT_COMPLETED is sent after sys.boot_completed. This short
                        // delay clears the power HAL's own boot-time property writes
                        // while staying inside the goAsync() deadline.
                        Thread.sleep(BOOT_APPLY_DELAY_MS)
                        BootApply.apply(appContext)
                    } catch (e: InterruptedException) {
                        Thread.currentThread().interrupt()
                    } catch (e: Exception) {
                        Log.w(TAG, "Boot apply crashed", e)
                    } finally {
                        pendingResult.finish()
                    }
                }, "KernelManagerBoot").start()
            }
        }
    }

    private companion object {
        const val BOOT_APPLY_DELAY_MS = 5_000L
    }
}
