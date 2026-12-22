package com.xiaomi.settings.kernelmanager

import android.app.AlertDialog
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.preference.ListPreference
import androidx.preference.Preference
import androidx.preference.PreferenceCategory
import androidx.preference.PreferenceScreen
import com.android.settingslib.widget.MainSwitchPreference
import com.android.settingslib.widget.SettingsBasePreferenceFragment
import com.android.settingslib.widget.SliderPreference
import com.google.android.material.slider.LabelFormatter
import com.xiaomi.settings.R
import com.xiaomi.settings.kernelmanager.data.CpuCluster
import com.xiaomi.settings.kernelmanager.data.GpuInfo
import com.xiaomi.settings.kernelmanager.data.KernelRepository
import com.xiaomi.settings.kernelmanager.data.WriteResult
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.math.abs
import kotlin.math.roundToInt

class KernelManagerFragment : SettingsBasePreferenceFragment() {

    private lateinit var repository: KernelRepository
    private val mainHandler = Handler(Looper.getMainLooper())
    private val ioExecutor = Executors.newSingleThreadExecutor()
    private val cpuHolders = mutableListOf<CpuHolder>()
    private var gpuHolder: GpuHolder? = null
    private var applyOnBootPref: MainSwitchPreference? = null
    private var resetPref: Preference? = null

    private val pollRunnable = object : Runnable {
        override fun run() {
            if (!isAdded) return
            refreshKernelState()
            mainHandler.postDelayed(this, POLL_INTERVAL_MS)
        }
    }

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        repository = KernelRepository(requireContext())
        val context = requireContext()
        setPreferencesFromResource(R.xml.kernel_manager_preferences, rootKey)
        val screen = preferenceManager.preferenceScreen ?: return

        repository.clusters.forEach { cluster -> buildCpuCluster(screen, cluster) }
        repository.gpu?.let { gpu -> buildGpu(screen, gpu) }

        val general = PreferenceCategory(context).apply {
            key = "kernel_general"
            title = getString(R.string.general)
            isPersistent = false
        }
        screen.addPreference(general)

        if (repository.clusters.isEmpty() && repository.gpu == null) {
            general.addPreference(
                Preference(context).apply {
                    key = "kernel_no_interfaces"
                    title = getString(R.string.no_interfaces)
                    isSelectable = false
                    isPersistent = false
                }
            )
        }

        applyOnBootPref = findPreference<MainSwitchPreference>("kernel_apply_on_boot")
        applyOnBootPref?.apply {
            isPersistent = false
            isChecked = repository.applyOnBoot
            setOnPreferenceChangeListener { _, newValue ->
                val enabled = newValue as Boolean
                ioExecutor.execute {
                    repository.setApplyOnBoot(enabled)
                    mainHandler.post {
                        if (!isAdded) return@post
                        updateResetPreference()
                    }
                }
                true
            }
        }

        resetPref = Preference(context).apply {
            key = "kernel_reset"
            title = getString(R.string.reset_to_defaults)
            isPersistent = false
            setOnPreferenceClickListener {
                if (!repository.hasDefaults()) return@setOnPreferenceClickListener true
                AlertDialog.Builder(requireContext())
                    .setTitle(R.string.reset_dialog_title)
                    .setMessage(R.string.reset_dialog_text)
                    .setPositiveButton(R.string.reset) { _, _ -> resetToDefaults() }
                    .setNegativeButton(R.string.cancel, null)
                    .show()
                true
            }
        }.also {
            general.addPreference(it)
            updateResetPreference()
        }
    }

    override fun onResume() {
        super.onResume()
        mainHandler.removeCallbacks(pollRunnable)
        mainHandler.post(pollRunnable)
    }

    override fun onPause() {
        mainHandler.removeCallbacks(pollRunnable)
        super.onPause()
    }

    override fun onDestroy() {
        mainHandler.removeCallbacksAndMessages(null)
        ioExecutor.shutdown()
        super.onDestroy()
    }

    private fun buildCpuCluster(screen: PreferenceScreen, cluster: CpuCluster) {
        val context = requireContext()
        val category = PreferenceCategory(context).apply {
            key = "cpu_${cluster.id}"
            title = cluster.label
            isPersistent = false
        }
        screen.addPreference(category)

        val currentPref = Preference(context).apply {
            key = "cpu_${cluster.id}_current"
            title = getString(R.string.current_frequency)
            isSelectable = false
            isPersistent = false
            summary = frequencyLabel(repository.readCpuCurrent(cluster))
        }
        category.addPreference(currentPref)

        val frequencies = cluster.frequencies
        val hasFrequencies = frequencies.size >= 2
        val sliderMax = (frequencies.size - 1).coerceAtLeast(1)
        val storedMin = repository.storedCpuMin(cluster)
        val storedMax = repository.storedCpuMax(cluster)
        val liveMin = repository.readCpuMin(cluster)
        val liveMax = repository.readCpuMax(cluster)
        val initialMin = if (storedMin != null && storedMax != null) storedMin else liveMin
        val initialMax = if (storedMin != null && storedMax != null) storedMax else liveMax

        val minPref = SliderPreference(context).apply {
            key = "cpu_${cluster.id}_min"
            title = getString(R.string.minimum_frequency)
            isPersistent = false
            isEnabled = hasFrequencies
            setMin(0)
            setMax(sliderMax)
            sliderIncrement = 1
            setTickVisible(false)
            setLabelFormater(LabelFormatter { value ->
                val index = value.roundToInt()
                if (index in frequencies.indices) formatFrequency(frequencies[index]) else ""
            })
            summary = if (hasFrequencies) {
                getString(R.string.unavailable)
            } else {
                getString(R.string.frequency_list_unavailable)
            }
        }

        val maxPref = SliderPreference(context).apply {
            key = "cpu_${cluster.id}_max"
            title = getString(R.string.maximum_frequency)
            isPersistent = false
            isEnabled = hasFrequencies
            setMin(0)
            setMax(sliderMax)
            sliderIncrement = 1
            setTickVisible(false)
            setLabelFormater(LabelFormatter { value ->
                val index = value.roundToInt()
                if (index in frequencies.indices) formatFrequency(frequencies[index]) else ""
            })
            summary = if (hasFrequencies) {
                getString(R.string.unavailable)
            } else {
                getString(R.string.frequency_list_unavailable)
            }
        }

        val governorPref = ListPreference(context).apply {
            key = "cpu_${cluster.id}_governor"
            title = getString(R.string.governor)
            isPersistent = false
            entries = cluster.governors.toTypedArray()
            entryValues = cluster.governors.toTypedArray()
            isEnabled = cluster.governors.isNotEmpty()
            summary = if (cluster.governors.isEmpty()) {
                getString(R.string.governor_list_unavailable)
            } else {
                getString(R.string.unavailable)
            }
        }

        val holder = CpuHolder(
            cluster = cluster,
            currentPref = currentPref,
            minPref = minPref,
            maxPref = maxPref,
            governorPref = governorPref,
        )
        cpuHolders.add(holder)

        minPref.setOnPreferenceChangeListener { _, newValue ->
            onCpuMinChanged(holder, newValue)
        }
        maxPref.setOnPreferenceChangeListener { _, newValue ->
            onCpuMaxChanged(holder, newValue)
        }
        governorPref.setOnPreferenceChangeListener { _, newValue ->
            onCpuGovernorChanged(holder, newValue)
        }

        category.addPreference(minPref)
        category.addPreference(maxPref)
        category.addPreference(governorPref)

        syncCpuControls(
            holder = holder,
            minKhz = initialMin,
            maxKhz = initialMax,
            governor = repository.readCpuGovernor(cluster),
        )
    }

    private fun buildGpu(screen: PreferenceScreen, gpu: GpuInfo) {
        val context = requireContext()
        val category = PreferenceCategory(context).apply {
            key = "gpu"
            title = getString(R.string.gpu)
            isPersistent = false
        }
        screen.addPreference(category)

        val currentPref = Preference(context).apply {
            key = "gpu_current"
            title = getString(R.string.current_frequency)
            isSelectable = false
            isPersistent = false
            summary = frequencyLabel(repository.readGpuCurrent(gpu))
        }
        category.addPreference(currentPref)

        val usagePref = gpu.usagePath?.let {
            Preference(context).apply {
                key = "gpu_usage"
                title = getString(R.string.usage)
                isSelectable = false
                isPersistent = false
                summary = repository.readGpuUsage(gpu)?.let { usage -> "$usage%" }
                    ?: getString(R.string.unavailable)
            }
        }?.also { category.addPreference(it) }

        val frequencies = gpu.frequencies
        val hasFrequencies = frequencies.size >= 2
        val controlsEnabled = gpu.writable && hasFrequencies
        val supportingText = when {
            !gpu.writable -> getString(R.string.not_writable)
            !hasFrequencies -> getString(R.string.frequency_list_unavailable)
            else -> null
        }
        val sliderMax = (frequencies.size - 1).coerceAtLeast(1)
        val initialMin = repository.readGpuMin(gpu)
        val initialMax = repository.readGpuMax(gpu)

        val minPref = SliderPreference(context).apply {
            key = "gpu_min"
            title = getString(R.string.minimum_frequency)
            isPersistent = false
            isEnabled = controlsEnabled
            setMin(0)
            setMax(sliderMax)
            sliderIncrement = 1
            setTickVisible(false)
            setLabelFormater(LabelFormatter { value ->
                val index = value.roundToInt()
                if (index in frequencies.indices) formatFrequency(frequencies[index]) else ""
            })
            summary = supportingText ?: getString(R.string.unavailable)
        }

        val maxPref = SliderPreference(context).apply {
            key = "gpu_max"
            title = getString(R.string.maximum_frequency)
            isPersistent = false
            isEnabled = controlsEnabled
            setMin(0)
            setMax(sliderMax)
            sliderIncrement = 1
            setTickVisible(false)
            setLabelFormater(LabelFormatter { value ->
                val index = value.roundToInt()
                if (index in frequencies.indices) formatFrequency(frequencies[index]) else ""
            })
            summary = supportingText ?: getString(R.string.unavailable)
        }

        val holder = GpuHolder(
            gpu = gpu,
            currentPref = currentPref,
            usagePref = usagePref,
            minPref = minPref,
            maxPref = maxPref,
            supportingText = supportingText,
        )
        gpuHolder = holder

        minPref.setOnPreferenceChangeListener { _, newValue ->
            onGpuMinChanged(holder, newValue)
        }
        maxPref.setOnPreferenceChangeListener { _, newValue ->
            onGpuMaxChanged(holder, newValue)
        }

        category.addPreference(minPref)
        category.addPreference(maxPref)

        syncGpuControls(holder, initialMin, initialMax)
    }

    private fun syncCpuControls(
        holder: CpuHolder,
        minKhz: Long?,
        maxKhz: Long?,
        governor: String?,
    ) {
        val frequencies = holder.cluster.frequencies
        if (frequencies.size >= 2) {
            var minIndex = nearestIndex(frequencies, minKhz ?: frequencies.first())
            var maxIndex = nearestIndex(frequencies, maxKhz ?: frequencies.last())
            if (minIndex > maxIndex) {
                val temp = minIndex
                minIndex = maxIndex
                maxIndex = temp
            }
            holder.minPref.value = minIndex
            holder.maxPref.value = maxIndex
            holder.minPref.summary = formatFrequency(frequencies[minIndex])
            holder.maxPref.summary = formatFrequency(frequencies[maxIndex])
        } else {
            holder.minPref.summary = getString(R.string.frequency_list_unavailable)
            holder.maxPref.summary = getString(R.string.frequency_list_unavailable)
        }

        if (!governor.isNullOrEmpty()) {
            holder.governorPref.value = governor
            holder.governorPref.summary = governor
        } else if (holder.cluster.governors.isEmpty()) {
            holder.governorPref.summary = getString(R.string.governor_list_unavailable)
        } else if (holder.governorPref.value.isNullOrEmpty()) {
            holder.governorPref.summary = getString(R.string.unavailable)
        }
    }

    private fun syncGpuControls(holder: GpuHolder, minKhz: Long?, maxKhz: Long?) {
        val frequencies = holder.gpu.frequencies
        if (frequencies.size >= 2) {
            var minIndex = nearestIndex(frequencies, minKhz ?: frequencies.first())
            var maxIndex = nearestIndex(frequencies, maxKhz ?: frequencies.last())
            if (minIndex > maxIndex) {
                val temp = minIndex
                minIndex = maxIndex
                maxIndex = temp
            }
            holder.minPref.value = minIndex
            holder.maxPref.value = maxIndex
            holder.minPref.summary = holder.supportingText
                ?: formatFrequency(frequencies[minIndex])
            holder.maxPref.summary = holder.supportingText
                ?: formatFrequency(frequencies[maxIndex])
        } else {
            val text = holder.supportingText
                ?: getString(R.string.frequency_list_unavailable)
            holder.minPref.summary = text
            holder.maxPref.summary = text
        }
    }

    private fun onCpuMinChanged(holder: CpuHolder, newValue: Any?): Boolean {
        val frequencies = holder.cluster.frequencies
        if (frequencies.size < 2) return false
        val newIndex = (newValue as? Int)?.coerceIn(0, frequencies.lastIndex) ?: return false
        val maxIndex = holder.maxPref.value.coerceIn(0, frequencies.lastIndex)
        val min = frequencies[newIndex]
        val max = frequencies[maxIndex]
        if (min > max) {
            toast(getString(R.string.frequency_range_error))
            return false
        }
        holder.minPref.summary = formatFrequency(min)
        commitCpuRange(holder, min, max)
        return true
    }

    private fun onCpuMaxChanged(holder: CpuHolder, newValue: Any?): Boolean {
        val frequencies = holder.cluster.frequencies
        if (frequencies.size < 2) return false
        val newIndex = (newValue as? Int)?.coerceIn(0, frequencies.lastIndex) ?: return false
        val minIndex = holder.minPref.value.coerceIn(0, frequencies.lastIndex)
        val min = frequencies[minIndex]
        val max = frequencies[newIndex]
        if (max < min) {
            toast(getString(R.string.frequency_range_error))
            return false
        }
        holder.maxPref.summary = formatFrequency(max)
        commitCpuRange(holder, min, max)
        return true
    }

    private fun onCpuGovernorChanged(holder: CpuHolder, newValue: Any?): Boolean {
        val governor = newValue as? String ?: return false
        holder.governorPref.summary = governor
        ioExecutor.execute {
            val result = repository.applyCpuGovernor(holder.cluster, governor)
            mainHandler.post {
                if (!isAdded) return@post
                if (result is WriteResult.Failure) {
                    toast(result.message)
                    refreshKernelState(reloadControls = true)
                } else {
                    updateResetPreference()
                }
            }
        }
        return true
    }

    private fun commitCpuRange(holder: CpuHolder, min: Long, max: Long) {
        ioExecutor.execute {
            val result = repository.applyCpuRange(holder.cluster, min, max)
            mainHandler.post {
                if (!isAdded) return@post
                if (result is WriteResult.Failure) {
                    toast(result.message)
                    refreshKernelState(reloadControls = true)
                } else {
                    updateResetPreference()
                }
            }
        }
    }

    private fun onGpuMinChanged(holder: GpuHolder, newValue: Any?): Boolean {
        val frequencies = holder.gpu.frequencies
        if (!holder.gpu.writable || frequencies.size < 2) return false
        val newIndex = (newValue as? Int)?.coerceIn(0, frequencies.lastIndex) ?: return false
        val maxIndex = holder.maxPref.value.coerceIn(0, frequencies.lastIndex)
        val min = frequencies[newIndex]
        val max = frequencies[maxIndex]
        if (min > max) {
            toast(getString(R.string.frequency_range_error))
            return false
        }
        if (holder.supportingText == null) holder.minPref.summary = formatFrequency(min)
        commitGpuRange(holder, min, max)
        return true
    }

    private fun onGpuMaxChanged(holder: GpuHolder, newValue: Any?): Boolean {
        val frequencies = holder.gpu.frequencies
        if (!holder.gpu.writable || frequencies.size < 2) return false
        val newIndex = (newValue as? Int)?.coerceIn(0, frequencies.lastIndex) ?: return false
        val minIndex = holder.minPref.value.coerceIn(0, frequencies.lastIndex)
        val min = frequencies[minIndex]
        val max = frequencies[newIndex]
        if (max < min) {
            toast(getString(R.string.frequency_range_error))
            return false
        }
        if (holder.supportingText == null) holder.maxPref.summary = formatFrequency(max)
        commitGpuRange(holder, min, max)
        return true
    }

    private fun commitGpuRange(holder: GpuHolder, min: Long, max: Long) {
        ioExecutor.execute {
            val result = repository.applyGpuRange(holder.gpu, min, max)
            mainHandler.post {
                if (!isAdded) return@post
                if (result is WriteResult.Failure) {
                    toast(result.message)
                    refreshKernelState(reloadControls = true)
                } else {
                    updateResetPreference()
                }
            }
        }
    }

    private fun refreshKernelState(reloadControls: Boolean = false) {
        if (!::repository.isInitialized) return
        val clusters = cpuHolders.map { it.cluster }
        val gpu = gpuHolder?.gpu
        ioExecutor.execute {
            val cpuReads = clusters.associate { cluster ->
                cluster.id to CpuRead(
                    current = repository.readCpuCurrent(cluster),
                    min = if (reloadControls) repository.readCpuMin(cluster) else null,
                    max = if (reloadControls) repository.readCpuMax(cluster) else null,
                    governor = if (reloadControls) repository.readCpuGovernor(cluster) else null,
                )
            }
            val gpuRead = gpu?.let { info ->
                GpuRead(
                    current = repository.readGpuCurrent(info),
                    usage = repository.readGpuUsage(info),
                    min = if (reloadControls) repository.readGpuMin(info) else null,
                    max = if (reloadControls) repository.readGpuMax(info) else null,
                )
            }
            mainHandler.post {
                if (!isAdded) return@post
                cpuHolders.forEach { holder ->
                    val read = cpuReads[holder.cluster.id] ?: return@forEach
                    holder.currentPref.summary = frequencyLabel(read.current)
                    if (reloadControls) {
                        syncCpuControls(holder, read.min, read.max, read.governor)
                    }
                }
                gpuHolder?.let { holder ->
                    val read = gpuRead ?: return@let
                    holder.currentPref.summary = frequencyLabel(read.current)
                    holder.usagePref?.summary = read.usage?.let { usage -> "$usage%" }
                        ?: getString(R.string.unavailable)
                    if (reloadControls) {
                        syncGpuControls(holder, read.min, read.max)
                    }
                }
            }
        }
    }

    private fun resetToDefaults() {
        ioExecutor.execute {
            val result = repository.resetToDefaults()
            mainHandler.post {
                if (!isAdded) return@post
                if (result is WriteResult.Failure) {
                    toast(result.message)
                }
                refreshKernelState(reloadControls = true)
                updateResetPreference()
            }
        }
    }

    private fun updateResetPreference() {
        if (!::repository.isInitialized) return
        val hasDefaults = repository.hasDefaults()
        resetPref?.apply {
            isEnabled = hasDefaults
            summary = if (hasDefaults) {
                getString(R.string.reset_dialog_text)
            } else {
                getString(R.string.no_defaults)
            }
        }
    }

    private fun frequencyLabel(khz: Long?): String {
        return if (khz == null) getString(R.string.unavailable) else formatFrequency(khz)
    }

    private fun toast(message: CharSequence) {
        if (isAdded) {
            Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show()
        }
    }

    private data class CpuHolder(
        val cluster: CpuCluster,
        val currentPref: Preference,
        val minPref: SliderPreference,
        val maxPref: SliderPreference,
        val governorPref: ListPreference,
    )

    private data class GpuHolder(
        val gpu: GpuInfo,
        val currentPref: Preference,
        val usagePref: Preference?,
        val minPref: SliderPreference,
        val maxPref: SliderPreference,
        val supportingText: String?,
    )

    private data class CpuRead(
        val current: Long?,
        val min: Long?,
        val max: Long?,
        val governor: String?,
    )

    private data class GpuRead(
        val current: Long?,
        val usage: Int?,
        val min: Long?,
        val max: Long?,
    )

    private companion object {
        const val POLL_INTERVAL_MS = 1000L
    }
}

private fun nearestIndex(frequencies: List<Long>, value: Long): Int {
    if (frequencies.isEmpty()) return 0
    val exact = frequencies.indexOf(value)
    if (exact >= 0) return exact
    var bestIndex = 0
    var bestDistance = Long.MAX_VALUE
    frequencies.forEachIndexed { index, frequency ->
        val distance = abs(frequency - value)
        if (distance < bestDistance) {
            bestIndex = index
            bestDistance = distance
        }
    }
    return bestIndex
}

private fun formatFrequency(khz: Long): String {
    return if (khz >= 1_000_000) {
        String.format(Locale.US, "%.2f GHz", khz / 1_000_000.0)
    } else {
        "${khz / 1000} MHz"
    }
}
