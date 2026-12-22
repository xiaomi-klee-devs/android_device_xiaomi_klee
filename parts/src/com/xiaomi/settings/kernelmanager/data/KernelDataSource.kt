package com.xiaomi.settings.kernelmanager.data

interface KernelDataSource {
    val clusters: List<CpuCluster>
    val gpu: GpuInfo?
    val applyOnBoot: Boolean

    fun readCpuCurrent(cluster: CpuCluster): Long?
    fun readCpuMin(cluster: CpuCluster): Long?
    fun readCpuMax(cluster: CpuCluster): Long?
    fun readCpuGovernor(cluster: CpuCluster): String?
    fun storedCpuMin(cluster: CpuCluster): Long?
    fun storedCpuMax(cluster: CpuCluster): Long?

    fun readGpuCurrent(gpu: GpuInfo): Long?
    fun readGpuUsage(gpu: GpuInfo): Int?
    fun readGpuMin(gpu: GpuInfo): Long?
    fun readGpuMax(gpu: GpuInfo): Long?

    fun applyCpuRange(cluster: CpuCluster, min: Long, max: Long): WriteResult
    fun applyCpuGovernor(cluster: CpuCluster, governor: String): WriteResult
    fun applyGpuRange(gpu: GpuInfo, min: Long, max: Long): WriteResult

    fun setApplyOnBoot(enabled: Boolean)
    fun resetToDefaults(): WriteResult
    fun hasDefaults(): Boolean
}
