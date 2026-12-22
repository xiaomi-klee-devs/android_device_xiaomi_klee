package com.android.klee.kernelmanager.preview

import com.android.klee.kernelmanager.data.CpuCluster
import com.android.klee.kernelmanager.data.GpuInfo
import com.android.klee.kernelmanager.data.KernelDataSource
import com.android.klee.kernelmanager.data.WriteResult

class PreviewKernelDataSource : KernelDataSource {
    override val clusters = listOf(
        CpuCluster(
            id = "little",
            label = "Little CPU",
            cpuIds = "0-3",
            node = "/sys/preview/policy0",
            minPath = "/sys/preview/policy0/scaling_min_freq",
            maxPath = "/sys/preview/policy0/scaling_max_freq",
            governorPath = "/sys/preview/policy0/scaling_governor",
            currentPath = "/sys/preview/policy0/scaling_cur_freq",
            availableFrequenciesPath = "/sys/preview/policy0/scaling_available_frequencies",
            availableGovernorsPath = "/sys/preview/policy0/scaling_available_governors",
            frequencies = listOf(260000, 520000, 780000, 1040000, 1300000, 1560000, 1820000, 2080000),
            governors = listOf("schedutil", "performance", "powersave"),
        ),
        CpuCluster(
            id = "mid",
            label = "Mid CPU",
            cpuIds = "4-6",
            node = "/sys/preview/policy4",
            minPath = "/sys/preview/policy4/scaling_min_freq",
            maxPath = "/sys/preview/policy4/scaling_max_freq",
            governorPath = "/sys/preview/policy4/scaling_governor",
            currentPath = "/sys/preview/policy4/scaling_cur_freq",
            availableFrequenciesPath = "/sys/preview/policy4/scaling_available_frequencies",
            availableGovernorsPath = "/sys/preview/policy4/scaling_available_governors",
            frequencies = listOf(520000, 780000, 1040000, 1300000, 1560000, 1820000, 2080000, 2340000),
            governors = listOf("schedutil", "performance", "powersave"),
        ),
        CpuCluster(
            id = "big",
            label = "Big CPU",
            cpuIds = "7",
            node = "/sys/preview/policy7",
            minPath = "/sys/preview/policy7/scaling_min_freq",
            maxPath = "/sys/preview/policy7/scaling_max_freq",
            governorPath = "/sys/preview/policy7/scaling_governor",
            currentPath = "/sys/preview/policy7/scaling_cur_freq",
            availableFrequenciesPath = "/sys/preview/policy7/scaling_available_frequencies",
            availableGovernorsPath = "/sys/preview/policy7/scaling_available_governors",
            frequencies = listOf(780000, 1040000, 1300000, 1560000, 1820000, 2080000, 2340000, 2600000),
            governors = listOf("schedutil", "performance", "powersave"),
        ),
    )

    override val gpu = GpuInfo(
        node = "/sys/preview/mali",
        currentPath = "/sys/preview/mali/cur_freq",
        usagePath = "/sys/preview/gpu_loading",
        minPath = "/sys/preview/mali/min_freq",
        maxPath = "/sys/preview/mali/max_freq",
        frequencies = listOf(260000, 390000, 520000, 650000, 780000, 910000, 1040000, 1170000, 1300000),
        writable = true,
    )

    private var applyOnBootValue = true

    override val applyOnBoot: Boolean
        get() = applyOnBootValue

    override fun readCpuCurrent(cluster: CpuCluster): Long? = when (cluster.id) {
        "little" -> 1040000
        "mid" -> 1560000
        else -> 1820000
    }

    override fun readCpuMin(cluster: CpuCluster): Long? = cluster.frequencies.first()

    override fun readCpuMax(cluster: CpuCluster): Long? = cluster.frequencies.last()

    override fun readCpuGovernor(cluster: CpuCluster): String = "schedutil"

    override fun storedCpuMin(cluster: CpuCluster): Long? = null

    override fun storedCpuMax(cluster: CpuCluster): Long? = null

    override fun readGpuCurrent(gpu: GpuInfo): Long = 780000

    override fun readGpuUsage(gpu: GpuInfo): Int = 42

    override fun readGpuMin(gpu: GpuInfo): Long = gpu.frequencies.first()

    override fun readGpuMax(gpu: GpuInfo): Long = gpu.frequencies.last()

    override fun applyCpuRange(cluster: CpuCluster, min: Long, max: Long): WriteResult =
        WriteResult.Success

    override fun applyCpuGovernor(cluster: CpuCluster, governor: String): WriteResult =
        WriteResult.Success

    override fun applyGpuRange(gpu: GpuInfo, min: Long, max: Long): WriteResult =
        WriteResult.Success

    override fun setApplyOnBoot(enabled: Boolean) {
        applyOnBootValue = enabled
    }

    override fun resetToDefaults(): WriteResult = WriteResult.Success

    override fun hasDefaults(): Boolean = true
}
