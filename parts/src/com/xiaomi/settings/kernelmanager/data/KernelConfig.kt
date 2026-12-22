package com.xiaomi.settings.kernelmanager.data

import android.util.Log
import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import java.io.File
import java.io.FileInputStream

private const val TAG = "KernelManager"

data class CpuCluster(
    val id: String,
    val label: String,
    val cpuIds: String,
    val node: String,
    val minPath: String,
    val maxPath: String,
    val governorPath: String,
    val currentPath: String,
    val availableFrequenciesPath: String,
    val availableGovernorsPath: String,
    val frequencies: List<Long>,
    val governors: List<String>,
)

data class GpuInfo(
    val node: String,
    val currentPath: String,
    val usagePath: String?,
    val minPath: String,
    val maxPath: String,
    val frequencies: List<Long>,
    val writable: Boolean,
)

data class KernelConfig(
    val clusters: List<CpuCluster>,
    val gpu: GpuInfo?,
)

object KernelConfigLoader {
    private val configPaths = listOf(
        "/vendor/etc/ax_kernel_manager.xml",
        "/etc/ax_kernel_manager.xml",
    )

    fun load(): KernelConfig {
        val configFile = configPaths.map(::File).firstOrNull { it.isFile }
        if (configFile != null) {
            try {
                val parsed = parse(configFile)
                if (parsed.clusters.isNotEmpty() || parsed.gpu != null) {
                    return parsed
                }
                Log.w(TAG, "Config ${configFile.path} did not define any interfaces")
            } catch (e: Exception) {
                Log.w(TAG, "Failed to parse ${configFile.path}", e)
            }
        }
        return discover()
    }

    private fun parse(file: File): KernelConfig {
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)

        val clusters = mutableListOf<CpuCluster>()
        var gpu: GpuInfo? = null
        var cpuIndex = 0

        FileInputStream(file).use { input ->
            parser.setInput(input, "utf-8")
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG) {
                    when (parser.name) {
                        "cpu" -> parseCpu(parser, cpuIndex++)?.let(clusters::add)
                        "gpu" -> gpu = parseGpu(parser)
                    }
                }
                event = parser.next()
            }
        }

        return KernelConfig(
            clusters = clusters.sortedBy { it.cpuIds.firstCpuNumber() },
            gpu = gpu,
        )
    }

    private fun parseCpu(parser: XmlPullParser, index: Int): CpuCluster? {
        val node = parser.getAttributeValue(null, "node")?.trim()?.trimEnd('/') ?: return null
        if (!isSafeSysfsPath(node)) return null

        val id = parser.getAttributeValue(null, "id")?.trim().orEmpty()
            .ifEmpty { "cluster$index" }
        val cpuIds = parser.getAttributeValue(null, "cpuIds")?.trim().orEmpty()
        val label = parser.getAttributeValue(null, "group")?.trim().orEmpty()
            .ifEmpty { if (cpuIds.isNotEmpty()) "CPU $cpuIds" else "Cluster ${index + 1}" }

        val minPath = pathAttribute(parser, "minNode") ?: "$node/scaling_min_freq"
        val maxPath = pathAttribute(parser, "maxNode") ?: "$node/scaling_max_freq"
        val governorPath = pathAttribute(parser, "governorNode") ?: "$node/scaling_governor"
        val currentPath = pathAttribute(parser, "curFreqPath") ?: "$node/scaling_cur_freq"
        val availableFrequenciesPath = pathAttribute(parser, "availablePath")
            ?: "$node/scaling_available_frequencies"
        val availableGovernorsPath = pathAttribute(parser, "governorAvailablePath")
            ?: "$node/scaling_available_governors"

        return CpuCluster(
            id = id,
            label = label,
            cpuIds = cpuIds,
            node = node,
            minPath = minPath,
            maxPath = maxPath,
            governorPath = governorPath,
            currentPath = currentPath,
            availableFrequenciesPath = availableFrequenciesPath,
            availableGovernorsPath = availableGovernorsPath,
            frequencies = readFrequencyList(availableFrequenciesPath),
            governors = readStringList(availableGovernorsPath),
        )
    }

    private fun parseGpu(parser: XmlPullParser): GpuInfo? {
        val node = parser.getAttributeValue(null, "node")?.trim()?.trimEnd('/') ?: return null
        if (!isSafeSysfsPath(node)) return null

        val currentNode = parser.getAttributeValue(null, "currentNode")?.trim()
            ?.takeIf(::isSafeSysfsPath)
            ?: "$node/cur_freq"
        val usageNode = parser.getAttributeValue(null, "usageNode")?.trim()
            ?.takeIf(::isSafeSysfsPath)
        val minPath = pathAttribute(parser, "minNode") ?: "$node/min_freq"
        val maxPath = pathAttribute(parser, "maxNode") ?: "$node/max_freq"
        val availablePath = pathAttribute(parser, "availablePath")
            ?: "$node/available_frequencies"
        val multiplier = parser.getAttributeValue(null, "frequencyMultiplier")
            ?.trim()?.toLongOrNull()?.takeIf { it > 0 } ?: 1L

        val configValues = parser.getAttributeValue(null, "values")
            ?.split(',')
            ?.mapNotNull { it.trim().toLongOrNull() }
            ?.filter { it > 0 }
            ?.map { it * multiplier / 1000 }
            ?.filter { it > 0 }
            ?.distinct()
            ?.sorted()
            .orEmpty()

        val kernelValues = readFrequencyList(availablePath)
            .map { it / 1000 }
            .filter { it > 0 }
            .distinct()
            .sorted()

        return GpuInfo(
            node = node,
            currentPath = currentNode,
            usagePath = usageNode,
            minPath = minPath,
            maxPath = maxPath,
            frequencies = kernelValues.ifEmpty { configValues },
            writable = Sysfs.isWritable(minPath) && Sysfs.isWritable(maxPath),
        )
    }

    private fun discover(): KernelConfig {
        val clusters = discoverCpu()
        val gpu = discoverGpu()
        Log.i(TAG, "Discovered ${clusters.size} CPU clusters, GPU=${gpu != null}")
        return KernelConfig(clusters = clusters, gpu = gpu)
    }

    private fun discoverCpu(): List<CpuCluster> {
        val root = File("/sys/devices/system/cpu/cpufreq")
        val policies = root.listFiles { file ->
            file.isDirectory && file.name.matches(Regex("policy\\d+"))
        }?.sortedBy {
            it.name.removePrefix("policy").toIntOrNull() ?: Int.MAX_VALUE
        } ?: return emptyList()

        return policies.mapNotNull { dir ->
            val node = dir.absolutePath
            val minPath = "$node/scaling_min_freq"
            val maxPath = "$node/scaling_max_freq"
            if (!File(minPath).exists() || !File(maxPath).exists()) {
                return@mapNotNull null
            }

            val cpuIds = Sysfs.readText("$node/related_cpus")
                ?: Sysfs.readText("$node/affected_cpus")
                ?: ""
            val label = if (cpuIds.isNotEmpty()) {
                "CPU ${formatCpuIds(cpuIds)}"
            } else {
                "Cluster ${dir.name.removePrefix("policy")}"
            }

            CpuCluster(
                id = dir.name,
                label = label,
                cpuIds = cpuIds,
                node = node,
                minPath = minPath,
                maxPath = maxPath,
                governorPath = "$node/scaling_governor",
                currentPath = "$node/scaling_cur_freq",
                availableFrequenciesPath = "$node/scaling_available_frequencies",
                availableGovernorsPath = "$node/scaling_available_governors",
                frequencies = readFrequencyList("$node/scaling_available_frequencies"),
                governors = readStringList("$node/scaling_available_governors"),
            )
        }
    }

    private fun discoverGpu(): GpuInfo? {
        // Enumerating /sys/class/devfreq depends on how the vendor labels that
        // directory, so also try the known Mali paths directly. The direct
        // paths are the ones covered by the device sepolicy.
        val candidates = buildList {
            File("/sys/class/devfreq").listFiles()
                ?.filter { it.isDirectory }
                ?.let(::addAll)
            add(File("/sys/class/devfreq/13000000.mali"))
            add(File("/sys/devices/platform/soc/13000000.mali/devfreq/13000000.mali"))
            add(File("/sys/devices/platform/13000000.mali/devfreq/13000000.mali"))
        }.distinctBy { it.absolutePath }

        val gpuDir = candidates.firstOrNull { dir ->
            val node = dir.absolutePath
            val name = Sysfs.readText("$node/name") ?: dir.name
            (name.contains("mali", ignoreCase = true) || name.contains("gpu", ignoreCase = true)) &&
                File("$node/min_freq").exists() &&
                File("$node/max_freq").exists()
        } ?: return null

        val node = gpuDir.absolutePath
        val usagePath = listOf(
            "/sys/module/ged/parameters/gpu_loading",
            "/sys/kernel/ged/hal/gpu_loading",
        ).firstOrNull { File(it).exists() }

        return GpuInfo(
            node = node,
            currentPath = "$node/cur_freq",
            usagePath = usagePath,
            minPath = "$node/min_freq",
            maxPath = "$node/max_freq",
            frequencies = readFrequencyList("$node/available_frequencies")
                .map { it / 1000 }
                .filter { it > 0 }
                .distinct()
                .sorted(),
            writable = Sysfs.isWritable("$node/min_freq") && Sysfs.isWritable("$node/max_freq"),
        )
    }

    private fun readFrequencyList(path: String): List<Long> {
        return Sysfs.readText(path)
            ?.split(Regex("\\s+"))
            ?.mapNotNull { it.toLongOrNull() }
            ?.filter { it > 0 }
            ?.distinct()
            ?.sorted()
            .orEmpty()
    }

    private fun readStringList(path: String): List<String> {
        return Sysfs.readText(path)
            ?.split(Regex("\\s+"))
            ?.filter { it.isNotEmpty() }
            .orEmpty()
    }

    private fun isSafeSysfsPath(path: String): Boolean {
        return path.startsWith("/sys/") && !path.contains("..") && !path.contains('\u0000')
    }

    private fun pathAttribute(parser: XmlPullParser, name: String): String? {
        return parser.getAttributeValue(null, name)?.trim()?.takeIf(::isSafeSysfsPath)
    }

    private fun formatCpuIds(raw: String): String {
        val ids = raw.split(Regex("[\\s,]+"))
            .mapNotNull { it.toIntOrNull() }
            .distinct()
            .sorted()
        if (ids.isEmpty()) return raw

        val ranges = mutableListOf<String>()
        var start = ids.first()
        var previous = start
        for (id in ids.drop(1)) {
            if (id == previous + 1) {
                previous = id
                continue
            }
            ranges += if (start == previous) "$start" else "$start-$previous"
            start = id
            previous = id
        }
        ranges += if (start == previous) "$start" else "$start-$previous"
        return ranges.joinToString(",")
    }
}

private fun String.firstCpuNumber(): Int {
    return split(Regex("[^0-9]+"))
        .firstOrNull { it.isNotEmpty() }
        ?.toIntOrNull()
        ?: Int.MAX_VALUE
}
