package com.android.klee.kernelmanager

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.remember
import com.android.klee.kernelmanager.data.KernelRepository

class KernelManagerActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val repository = remember { KernelRepository(applicationContext) }
            KernelManagerTheme {
                KernelManagerScreen(
                    dataSource = repository,
                    onBack = { finish() },
                )
            }
        }
    }
}
