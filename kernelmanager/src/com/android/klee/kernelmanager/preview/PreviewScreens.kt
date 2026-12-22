package com.android.klee.kernelmanager.preview

import android.content.res.Configuration
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.android.klee.kernelmanager.KernelManagerScreen
import com.android.klee.kernelmanager.ui.ClickableRow
import com.android.klee.kernelmanager.ui.PreferenceGroup
import com.android.klee.kernelmanager.ui.SwitchRow
import com.android.klee.kernelmanager.ui.ValueRow

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PreviewTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    MaterialExpressiveTheme(
        colorScheme = if (dark) darkColorScheme() else lightColorScheme(),
        content = content,
    )
}

@Preview(
    name = "Kernel Manager Light",
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_NO,
    widthDp = 412,
    heightDp = 915,
)
@Preview(
    name = "Kernel Manager Dark",
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
    widthDp = 412,
    heightDp = 915,
)
@Composable
fun KernelManagerScreenPreview() {
    PreviewTheme {
        KernelManagerScreen(
            dataSource = PreviewKernelDataSource(),
            onBack = {},
        )
    }
}

@Preview(
    name = "Preference Group Light",
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_NO,
    widthDp = 412,
)
@Preview(
    name = "Preference Group Dark",
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
    widthDp = 412,
)
@Composable
fun PreferenceGroupPreview() {
    PreviewTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            Column(modifier = Modifier.padding(16.dp)) {
                PreferenceGroup(
                    title = "General",
                    items = listOf(
                        {
                            SwitchRow(
                                title = "Apply on boot",
                                checked = true,
                                onCheckedChange = {},
                            )
                        },
                        {
                            ValueRow(
                                title = "Current frequency",
                                value = "2.60 GHz",
                            )
                        },
                        {
                            ClickableRow(
                                title = "Governor",
                                value = "schedutil",
                                enabled = true,
                                onClick = {},
                            )
                        },
                    ),
                )
            }
        }
    }
}
