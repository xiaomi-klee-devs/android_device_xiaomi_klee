package com.android.klee.kernelmanager

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import com.android.klee.kernelmanager.data.CpuCluster
import com.android.klee.kernelmanager.data.GpuInfo
import com.android.klee.kernelmanager.data.KernelDataSource
import com.android.klee.kernelmanager.data.WriteResult
import com.android.klee.kernelmanager.ui.ClickableRow
import com.android.klee.kernelmanager.ui.PreferenceGroup
import com.android.klee.kernelmanager.ui.SliderRow
import com.android.klee.kernelmanager.ui.SwitchRow
import com.android.klee.kernelmanager.ui.ValueRow
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun KernelManagerScreen(
    dataSource: KernelDataSource,
    onBack: () -> Unit,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var message by remember { mutableStateOf<String?>(null) }
    var revision by remember { mutableIntStateOf(0) }
    var resetToken by remember { mutableIntStateOf(0) }
    var applyOnBoot by remember { mutableStateOf(dataSource.applyOnBoot) }
    var showResetDialog by remember { mutableStateOf(false) }
    val hasDefaults = remember(revision) { dataSource.hasDefaults() }
    val tick = rememberVisibleTick()

    LaunchedEffect(message) {
        val text = message ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(text)
        message = null
    }

    fun refresh() {
        revision++
    }

    val generalItems = buildList<@Composable () -> Unit> {
        if (dataSource.clusters.isEmpty() && dataSource.gpu == null) {
            add {
                ValueRow(
                    title = stringResource(R.string.no_interfaces),
                    value = "",
                )
            }
        }
        add {
            SwitchRow(
                title = stringResource(R.string.apply_on_boot),
                checked = applyOnBoot,
                onCheckedChange = { enabled ->
                    applyOnBoot = enabled
                    scope.launch {
                        withContext(Dispatchers.IO) {
                            dataSource.setApplyOnBoot(enabled)
                        }
                        refresh()
                    }
                },
            )
        }
        add {
            ClickableRow(
                title = stringResource(R.string.reset_to_defaults),
                value = "",
                enabled = hasDefaults,
                onClick = { showResetDialog = true },
                supportingText = if (!hasDefaults) {
                    stringResource(R.string.no_defaults)
                } else {
                    null
                },
            )
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            MediumFlexibleTopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                navigationIcon = {
                    FilledTonalIconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back),
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            key(resetToken) {
                dataSource.clusters.forEach { cluster ->
                    CpuClusterGroup(
                        cluster = cluster,
                        dataSource = dataSource,
                        tick = tick,
                        revision = revision,
                        onMessage = { message = it },
                        onRefresh = { refresh() },
                    )
                }

                dataSource.gpu?.let { gpu ->
                    GpuGroup(
                        gpu = gpu,
                        dataSource = dataSource,
                        tick = tick,
                        revision = revision,
                        onMessage = { message = it },
                        onRefresh = { refresh() },
                    )
                }
            }

            PreferenceGroup(
                title = stringResource(R.string.general),
                items = generalItems,
            )
        }
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text(stringResource(R.string.reset_dialog_title)) },
            text = { Text(stringResource(R.string.reset_dialog_text)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showResetDialog = false
                        scope.launch {
                            val result = withContext(Dispatchers.IO) {
                                dataSource.resetToDefaults()
                            }
                            if (result is WriteResult.Failure) {
                                message = result.message
                            }
                            resetToken++
                            refresh()
                        }
                    },
                ) {
                    Text(stringResource(R.string.reset))
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}

@Composable
private fun CpuClusterGroup(
    cluster: CpuCluster,
    dataSource: KernelDataSource,
    tick: Int,
    revision: Int,
    onMessage: (String) -> Unit,
    onRefresh: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val frequencies = cluster.frequencies
    val hasFrequencies = frequencies.size >= 2
    val rangeEnd = (frequencies.size - 1).coerceAtLeast(1).toFloat()
    val sliderSteps = (frequencies.size - 2).coerceAtLeast(0)

    val liveCurrent by produceState<Long?>(null, tick, revision) {
        value = withContext(Dispatchers.IO) { dataSource.readCpuCurrent(cluster) }
    }
    val liveMin by produceState<Long?>(null, revision) {
        value = withContext(Dispatchers.IO) { dataSource.readCpuMin(cluster) }
    }
    val liveMax by produceState<Long?>(null, revision) {
        value = withContext(Dispatchers.IO) { dataSource.readCpuMax(cluster) }
    }
    val liveGovernor by produceState<String?>(null, tick, revision) {
        value = withContext(Dispatchers.IO) { dataSource.readCpuGovernor(cluster) }
    }

    val rememberedRange = remember(cluster.id) {
        val storedMin = dataSource.storedCpuMin(cluster)
        val storedMax = dataSource.storedCpuMax(cluster)
        if (storedMin == null || storedMax == null) {
            null
        } else if (frequencies.isEmpty()) {
            minOf(storedMin, storedMax) to maxOf(storedMin, storedMax)
        } else {
            val min = frequencies.nearestOrNull(storedMin)
            val max = frequencies.nearestOrNull(storedMax)
            if (min == null || max == null) null else minOf(min, max) to maxOf(min, max)
        }
    }
    var selectedMin by remember(cluster.id) { mutableStateOf(rememberedRange?.first) }
    var selectedMax by remember(cluster.id) { mutableStateOf(rememberedRange?.second) }
    var showGovernorDialog by remember { mutableStateOf(false) }

    LaunchedEffect(liveMin, revision) {
        if (selectedMin == null && liveMin != null) selectedMin = liveMin
    }
    LaunchedEffect(liveMax, revision) {
        if (selectedMax == null && liveMax != null) selectedMax = liveMax
    }

    val minFrequency = selectedMin ?: liveMin ?: frequencies.firstOrNull()
    val maxFrequency = selectedMax ?: liveMax ?: frequencies.lastOrNull()
    val minIndex = frequencies.nearestIndex(minFrequency)
    val maxIndex = frequencies.nearestIndex(maxFrequency)
    val safeMinIndex = minIndex.coerceAtMost(maxIndex)
    val safeMaxIndex = maxIndex.coerceAtLeast(safeMinIndex)

    fun commitRange(min: Long, max: Long) {
        val snappedMin = frequencies.nearestOrNull(min) ?: min
        val snappedMax = frequencies.nearestOrNull(max) ?: max
        val low = minOf(snappedMin, snappedMax)
        val high = maxOf(snappedMin, snappedMax)
        scope.launch {
            try {
                val result = withContext(Dispatchers.IO) {
                    dataSource.applyCpuRange(cluster, low, high)
                }
                if (result is WriteResult.Failure) {
                    onMessage(result.message)
                    selectedMin = withContext(Dispatchers.IO) { dataSource.readCpuMin(cluster) }
                    selectedMax = withContext(Dispatchers.IO) { dataSource.readCpuMax(cluster) }
                }
            } finally {
                onRefresh()
            }
        }
    }

    PreferenceGroup(
        title = cluster.label,
        items = listOf<@Composable () -> Unit>(
            {
                ValueRow(
                    title = stringResource(R.string.current_frequency),
                    value = frequencyLabel(liveCurrent),
                )
            },
            {
                SliderRow(
                    title = stringResource(R.string.minimum_frequency),
                    valueText = frequencyLabel(minFrequency),
                    value = safeMinIndex.toFloat(),
                    valueRange = 0f..rangeEnd,
                    steps = sliderSteps,
                    enabled = hasFrequencies,
                    onValueChange = { value ->
                        if (frequencies.isNotEmpty()) {
                            val index = value.roundToInt().coerceIn(0, safeMaxIndex)
                            selectedMin = frequencies[index]
                        }
                    },
                    onValueChangeFinished = {
                        val min = selectedMin ?: liveMin
                        val max = selectedMax ?: liveMax
                        if (min != null && max != null) {
                            commitRange(min, max)
                        }
                    },
                    supportingText = if (!hasFrequencies) {
                        stringResource(R.string.frequency_list_unavailable)
                    } else {
                        null
                    },
                )
            },
            {
                SliderRow(
                    title = stringResource(R.string.maximum_frequency),
                    valueText = frequencyLabel(maxFrequency),
                    value = safeMaxIndex.toFloat(),
                    valueRange = 0f..rangeEnd,
                    steps = sliderSteps,
                    enabled = hasFrequencies,
                    onValueChange = { value ->
                        if (frequencies.isNotEmpty()) {
                            val index = value.roundToInt().coerceIn(safeMinIndex, frequencies.lastIndex)
                            selectedMax = frequencies[index]
                        }
                    },
                    onValueChangeFinished = {
                        val min = selectedMin ?: liveMin
                        val max = selectedMax
                        if (min != null && max != null) {
                            commitRange(min, max)
                        }
                    },
                    supportingText = if (!hasFrequencies) {
                        stringResource(R.string.frequency_list_unavailable)
                    } else {
                        null
                    },
                )
            },
            {
                ClickableRow(
                    title = stringResource(R.string.governor),
                    value = liveGovernor ?: stringResource(R.string.unavailable),
                    enabled = cluster.governors.isNotEmpty(),
                    onClick = { showGovernorDialog = true },
                    supportingText = if (cluster.governors.isEmpty()) {
                        stringResource(R.string.governor_list_unavailable)
                    } else {
                        null
                    },
                )
            },
        ),
    )

    if (showGovernorDialog) {
        GovernorDialog(
            governors = cluster.governors,
            selected = liveGovernor,
            onDismiss = { showGovernorDialog = false },
            onSelect = { governor ->
                showGovernorDialog = false
                scope.launch {
                    val result = withContext(Dispatchers.IO) {
                        dataSource.applyCpuGovernor(cluster, governor)
                    }
                    if (result is WriteResult.Failure) {
                        onMessage(result.message)
                    }
                    onRefresh()
                }
            },
        )
    }
}

@Composable
private fun GpuGroup(
    gpu: GpuInfo,
    dataSource: KernelDataSource,
    tick: Int,
    revision: Int,
    onMessage: (String) -> Unit,
    onRefresh: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val frequencies = gpu.frequencies
    val hasFrequencies = frequencies.size >= 2
    val rangeEnd = (frequencies.size - 1).coerceAtLeast(1).toFloat()
    val sliderSteps = (frequencies.size - 2).coerceAtLeast(0)
    val enabled = gpu.writable && hasFrequencies
    val supportingText = when {
        !gpu.writable -> stringResource(R.string.not_writable)
        !hasFrequencies -> stringResource(R.string.frequency_list_unavailable)
        else -> null
    }

    val liveCurrent by produceState<Long?>(null, tick, revision) {
        value = withContext(Dispatchers.IO) { dataSource.readGpuCurrent(gpu) }
    }
    val liveUsage by produceState<Int?>(null, tick, revision) {
        value = withContext(Dispatchers.IO) { dataSource.readGpuUsage(gpu) }
    }
    val liveMin by produceState<Long?>(null, revision) {
        value = withContext(Dispatchers.IO) { dataSource.readGpuMin(gpu) }
    }
    val liveMax by produceState<Long?>(null, revision) {
        value = withContext(Dispatchers.IO) { dataSource.readGpuMax(gpu) }
    }

    var selectedMin by remember(gpu.node) { mutableStateOf<Long?>(null) }
    var selectedMax by remember(gpu.node) { mutableStateOf<Long?>(null) }

    LaunchedEffect(liveMin, revision) {
        if (selectedMin == null && liveMin != null) selectedMin = liveMin
    }
    LaunchedEffect(liveMax, revision) {
        if (selectedMax == null && liveMax != null) selectedMax = liveMax
    }

    val minFrequency = selectedMin ?: liveMin ?: frequencies.firstOrNull()
    val maxFrequency = selectedMax ?: liveMax ?: frequencies.lastOrNull()
    val minIndex = frequencies.nearestIndex(minFrequency)
    val maxIndex = frequencies.nearestIndex(maxFrequency)
    val safeMinIndex = minIndex.coerceAtMost(maxIndex)
    val safeMaxIndex = maxIndex.coerceAtLeast(safeMinIndex)

    fun commitRange(min: Long, max: Long) {
        val snappedMin = frequencies.nearestOrNull(min) ?: min
        val snappedMax = frequencies.nearestOrNull(max) ?: max
        val low = minOf(snappedMin, snappedMax)
        val high = maxOf(snappedMin, snappedMax)
        scope.launch {
            try {
                val result = withContext(Dispatchers.IO) {
                    dataSource.applyGpuRange(gpu, low, high)
                }
                if (result is WriteResult.Failure) {
                    onMessage(result.message)
                    selectedMin = withContext(Dispatchers.IO) { dataSource.readGpuMin(gpu) }
                    selectedMax = withContext(Dispatchers.IO) { dataSource.readGpuMax(gpu) }
                }
            } finally {
                onRefresh()
            }
        }
    }

    val items = mutableListOf<@Composable () -> Unit>()
    items.add({
        ValueRow(
            title = stringResource(R.string.current_frequency),
            value = frequencyLabel(liveCurrent),
        )
    })
    if (gpu.usagePath != null) {
        items.add({
            ValueRow(
                title = stringResource(R.string.usage),
                value = liveUsage?.let { "$it%" } ?: stringResource(R.string.unavailable),
            )
        })
    }
    items.add({
        SliderRow(
            title = stringResource(R.string.minimum_frequency),
            valueText = frequencyLabel(minFrequency),
            value = safeMinIndex.toFloat(),
            valueRange = 0f..rangeEnd,
            steps = sliderSteps,
            enabled = enabled,
            onValueChange = { value ->
                if (frequencies.isNotEmpty()) {
                    val index = value.roundToInt().coerceIn(0, safeMaxIndex)
                    selectedMin = frequencies[index]
                }
            },
            onValueChangeFinished = {
                val min = selectedMin ?: liveMin
                val max = selectedMax ?: liveMax
                if (min != null && max != null) {
                    commitRange(min, max)
                }
            },
            supportingText = supportingText,
        )
    })
    items.add({
        SliderRow(
            title = stringResource(R.string.maximum_frequency),
            valueText = frequencyLabel(maxFrequency),
            value = safeMaxIndex.toFloat(),
            valueRange = 0f..rangeEnd,
            steps = sliderSteps,
            enabled = enabled,
            onValueChange = { value ->
                if (frequencies.isNotEmpty()) {
                    val index = value.roundToInt().coerceIn(safeMinIndex, frequencies.lastIndex)
                    selectedMax = frequencies[index]
                }
            },
            onValueChangeFinished = {
                val min = selectedMin ?: liveMin
                val max = selectedMax
                if (min != null && max != null) {
                    commitRange(min, max)
                }
            },
            supportingText = supportingText,
        )
    })

    PreferenceGroup(
        title = stringResource(R.string.gpu),
        items = items,
    )
}

@Composable
private fun GovernorDialog(
    governors: List<String>,
    selected: String?,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit,
) {
    var choice by remember(governors, selected) {
        mutableStateOf(selected?.takeIf { it in governors } ?: governors.firstOrNull())
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.governor)) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 400.dp)
                    .verticalScroll(rememberScrollState())
                    .selectableGroup(),
            ) {
                governors.forEach { governor ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .selectable(
                                selected = governor == choice,
                                onClick = { choice = governor },
                                role = Role.RadioButton,
                            )
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = governor == choice,
                            onClick = null,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = governor,
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { choice?.let(onSelect) },
                enabled = choice != null,
            ) {
                Text(stringResource(R.string.set))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
}

@Composable
private fun rememberVisibleTick(periodMillis: Long = 1000L): Int {
    var tick by remember { mutableIntStateOf(0) }
    val inspection = LocalInspectionMode.current
    val scope = rememberCoroutineScope()

    if (!inspection) {
        LifecycleStartEffect(Unit) {
            val job = scope.launch {
                while (isActive) {
                    delay(periodMillis)
                    tick++
                }
            }
            onStopOrDispose { job.cancel() }
        }
    }
    return tick
}

@Composable
private fun frequencyLabel(khz: Long?): String {
    return if (khz == null) {
        stringResource(R.string.unavailable)
    } else {
        formatFrequency(khz)
    }
}

private fun formatFrequency(khz: Long): String {
    return if (khz >= 1_000_000) {
        String.format(Locale.US, "%.2f GHz", khz / 1_000_000.0)
    } else {
        "${khz / 1000} MHz"
    }
}

private fun List<Long>.nearestIndex(value: Long?): Int {
    if (isEmpty() || value == null) return 0
    val exact = indexOf(value)
    if (exact >= 0) return exact

    var bestIndex = 0
    var bestDistance = Long.MAX_VALUE
    forEachIndexed { index, frequency ->
        val distance = abs(frequency - value)
        if (distance < bestDistance) {
            bestIndex = index
            bestDistance = distance
        }
    }
    return bestIndex
}

private fun List<Long>.nearestOrNull(value: Long?): Long? {
    if (isEmpty() || value == null) return null
    return this[nearestIndex(value)]
}
