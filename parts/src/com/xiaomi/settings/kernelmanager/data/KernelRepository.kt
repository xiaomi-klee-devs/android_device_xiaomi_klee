package com.xiaomi.settings.kernelmanager.data

import android.content.Context
import android.util.Log

private const val TAG = "KernelManager"

class KernelRepository(context: Context) : KernelDataSource {
    private val prefs = KernelPreferences(context.applicationContext)
    private val config = KernelConfigLoader.load()

    override val clusters: List<CpuCluster> = config.clusters
    override val gpu: GpuInfo? = config.gpu
    override val applyOnBoot: Boolean
        get() = prefs.applyOnBoot

    override fun readCpuCurrent(cluster: CpuCluster): Long? = Sysfs.readLong(cluster.currentPath)

    override fun readCpuMin(cluster: CpuCluster): Long? = Sysfs.readLong(cluster.minPath)

    override fun readCpuMax(cluster: CpuCluster): Long? = Sysfs.readLong(cluster.maxPath)

    override fun readCpuGovernor(cluster: CpuCluster): String? = Sysfs.readText(cluster.governorPath)

    override fun storedCpuMin(cluster: CpuCluster): Long? = prefs.wantCpuMin(cluster.id)

    override fun storedCpuMax(cluster: CpuCluster): Long? = prefs.wantCpuMax(cluster.id)

    override fun readGpuCurrent(gpu: GpuInfo): Long? = Sysfs.readLong(gpu.currentPath)?.div(1000)

    override fun readGpuUsage(gpu: GpuInfo): Int? {
        val path = gpu.usagePath ?: return null
        return Sysfs.readInt(path)?.coerceIn(0, 100)
    }

    override fun readGpuMin(gpu: GpuInfo): Long? = Sysfs.readLong(gpu.minPath)?.div(1000)

    override fun readGpuMax(gpu: GpuInfo): Long? = Sysfs.readLong(gpu.maxPath)?.div(1000)

    override fun applyCpuRange(cluster: CpuCluster, min: Long, max: Long): WriteResult {
        if (min > max) {
            return WriteResult.Failure("Minimum frequency cannot exceed maximum.")
        }
        if (cluster.frequencies.isNotEmpty() && (min !in cluster.frequencies || max !in cluster.frequencies)) {
            return WriteResult.Failure("Selected frequency is not available.")
        }

        captureCpuDefaults(cluster)
        val currentMin = Sysfs.readLong(cluster.minPath)
        val currentMax = Sysfs.readLong(cluster.maxPath)
        val result = applyRange(
            minPath = cluster.minPath,
            maxPath = cluster.maxPath,
            currentMin = currentMin,
            currentMax = currentMax,
            desiredMin = min,
            desiredMax = max,
        )
        if (result == WriteResult.Success) {
            prefs.putWantCpu(cluster.id, min, max)
        }
        return result
    }

    override fun applyCpuGovernor(cluster: CpuCluster, governor: String): WriteResult {
        if (cluster.governors.isNotEmpty() && governor !in cluster.governors) {
            return WriteResult.Failure("Selected governor is not available.")
        }

        captureCpuDefaults(cluster)
        val result = Sysfs.write(cluster.governorPath, governor)
        if (result == WriteResult.Success) {
            prefs.putWantCpuGovernor(cluster.id, governor)
        }
        return result
    }

    override fun applyGpuRange(gpu: GpuInfo, min: Long, max: Long): WriteResult {
        if (min > max) {
            return WriteResult.Failure("Minimum frequency cannot exceed maximum.")
        }
        if (gpu.frequencies.isNotEmpty() && (min !in gpu.frequencies || max !in gpu.frequencies)) {
            return WriteResult.Failure("Selected frequency is not available.")
        }
        if (!gpu.writable) {
            return WriteResult.Failure("GPU frequency is not writable on this kernel.")
        }

        captureGpuDefaults(gpu)
        val currentMin = Sysfs.readLong(gpu.minPath)
        val currentMax = Sysfs.readLong(gpu.maxPath)
        val result = applyRange(
            minPath = gpu.minPath,
            maxPath = gpu.maxPath,
            currentMin = currentMin,
            currentMax = currentMax,
            desiredMin = min * 1000,
            desiredMax = max * 1000,
        )
        if (result == WriteResult.Success) {
            prefs.putWantGpu(min, max)
        }
        return result
    }

    override fun setApplyOnBoot(enabled: Boolean) {
        if (enabled) {
            // Capture the pre-change values before the first boot-time write can replace them.
            clusters.forEach(::captureCpuDefaults)
            gpu?.let(::captureGpuDefaults)

            clusters.forEach { cluster ->
                if (prefs.wantCpuMin(cluster.id) == null || prefs.wantCpuMax(cluster.id) == null) {
                    val min = Sysfs.readLong(cluster.minPath)
                    val max = Sysfs.readLong(cluster.maxPath)
                    if (min != null && max != null) {
                        prefs.putWantCpu(cluster.id, min, max)
                    }
                }
                if (prefs.wantCpuGovernor(cluster.id) == null) {
                    Sysfs.readText(cluster.governorPath)?.let {
                        prefs.putWantCpuGovernor(cluster.id, it)
                    }
                }
            }
            gpu?.let { info ->
                if (prefs.wantGpuMin() == null || prefs.wantGpuMax() == null) {
                    val min = Sysfs.readLong(info.minPath)?.div(1000)
                    val max = Sysfs.readLong(info.maxPath)?.div(1000)
                    if (min != null && max != null) {
                        prefs.putWantGpu(min, max)
                    }
                }
            }
        }
        prefs.applyOnBoot = enabled
    }

    override fun resetToDefaults(): WriteResult {
        var changed = false
        var firstFailure: WriteResult.Failure? = null

        clusters.forEach { cluster ->
            val min = prefs.defaultCpuMin(cluster.id)
            val max = prefs.defaultCpuMax(cluster.id)
            if (min != null && max != null) {
                changed = true
                val result = applyCpuRange(cluster, min, max)
                if (result is WriteResult.Failure && firstFailure == null) {
                    firstFailure = result
                }
            }
            prefs.defaultCpuGovernor(cluster.id)?.let { governor ->
                changed = true
                val result = applyCpuGovernor(cluster, governor)
                if (result is WriteResult.Failure && firstFailure == null) {
                    firstFailure = result
                }
            }
        }

        gpu?.let { info ->
            val min = prefs.defaultGpuMin()
            val max = prefs.defaultGpuMax()
            if (min != null && max != null) {
                changed = true
                val result = applyGpuRange(info, min, max)
                if (result is WriteResult.Failure && firstFailure == null) {
                    firstFailure = result
                }
            }
        }

        if (!changed) {
            return WriteResult.Failure("No defaults captured yet.")
        }
        return firstFailure ?: WriteResult.Success
    }

    override fun hasDefaults(): Boolean = prefs.hasAnyDefaults()

    fun applyStored(): WriteResult {
        if (!prefs.applyOnBoot) {
            return WriteResult.Success
        }

        var firstFailure: WriteResult.Failure? = null

        clusters.forEach { cluster ->
            val min = prefs.wantCpuMin(cluster.id)
            val max = prefs.wantCpuMax(cluster.id)
            if (min != null && max != null) {
                val result = applyCpuRange(cluster, min, max)
                if (result is WriteResult.Failure && firstFailure == null) {
                    firstFailure = result
                }
            }
            prefs.wantCpuGovernor(cluster.id)?.let { governor ->
                val result = applyCpuGovernor(cluster, governor)
                if (result is WriteResult.Failure && firstFailure == null) {
                    firstFailure = result
                }
            }
        }

        gpu?.let { info ->
            val min = prefs.wantGpuMin()
            val max = prefs.wantGpuMax()
            if (min != null && max != null) {
                val result = applyGpuRange(info, min, max)
                if (result is WriteResult.Failure && firstFailure == null) {
                    firstFailure = result
                }
            }
        }

        if (firstFailure == null) {
            Log.i(TAG, "Stored kernel values applied")
        } else {
            Log.w(TAG, "Stored kernel values partially applied: ${firstFailure.message}")
        }
        return firstFailure ?: WriteResult.Success
    }

    private fun captureCpuDefaults(cluster: CpuCluster) {
        prefs.putDefaultCpuIfAbsent(
            id = cluster.id,
            min = Sysfs.readLong(cluster.minPath),
            max = Sysfs.readLong(cluster.maxPath),
            governor = Sysfs.readText(cluster.governorPath),
        )
    }

    private fun captureGpuDefaults(gpu: GpuInfo) {
        prefs.putDefaultGpuIfAbsent(
            min = Sysfs.readLong(gpu.minPath)?.div(1000),
            max = Sysfs.readLong(gpu.maxPath)?.div(1000),
        )
    }

    private fun applyRange(
        minPath: String,
        maxPath: String,
        currentMin: Long?,
        currentMax: Long?,
        desiredMin: Long,
        desiredMax: Long,
    ): WriteResult {
        if (desiredMin > desiredMax) {
            return WriteResult.Failure("Minimum frequency cannot exceed maximum.")
        }

        val writes = mutableListOf<Pair<String, Long>>()

        // Raise the ceiling before raising the floor.
        if (currentMax == null || desiredMax > currentMax) {
            writes += maxPath to desiredMax
        }

        // Move the floor while the ceiling is guaranteed to be high enough.
        if (currentMin == null || desiredMin != currentMin) {
            writes += minPath to desiredMin
        }

        // Lower the ceiling after the floor has been lowered.
        if (currentMax != null && desiredMax != currentMax && writes.none { it.first == maxPath }) {
            writes += maxPath to desiredMax
        }

        for ((path, value) in writes) {
            val result = Sysfs.write(path, value.toString())
            if (result is WriteResult.Failure) {
                return result
            }
        }
        return WriteResult.Success
    }
}
