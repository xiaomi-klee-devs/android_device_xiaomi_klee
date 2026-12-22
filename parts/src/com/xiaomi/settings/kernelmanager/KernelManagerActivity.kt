package com.xiaomi.settings.kernelmanager

import android.os.Bundle
import com.android.settingslib.collapsingtoolbar.CollapsingToolbarBaseActivity
import com.android.settingslib.collapsingtoolbar.R as CollapsingToolbarR

class KernelManagerActivity : CollapsingToolbarBaseActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (savedInstanceState == null) {
            supportFragmentManager
                .beginTransaction()
                .replace(CollapsingToolbarR.id.content_frame, KernelManagerFragment(), TAG_KERNEL_MANAGER)
                .commit()
        }
    }

    private companion object {
        const val TAG_KERNEL_MANAGER = "kernel_manager"
    }
}
