/*
 * Copyright (C) 2025 The LineageOS Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.xiaomi.settings.touchsampling

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.Bundle
import androidx.preference.Preference
import androidx.preference.SwitchPreferenceCompat
import com.xiaomi.settings.R


    private var mPrefs: SharedPreferences? = null

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {

        mPrefs = requireActivity().getSharedPreferences(SHAREDHTSR, Context.MODE_PRIVATE)

        mHTSRPreference = findPreference(HTSR_ENABLE_KEY)
        mAutoEnablePreference = findPreference(HTSR_AUTO_ENABLE_KEY)

        val htsrEnabled = mPrefs!!.getBoolean(HTSR_STATE, false)
        mHTSRPreference?.isChecked = htsrEnabled
        mHTSRPreference?.onPreferenceChangeListener = this

        if (htsrEnabled) {
            startTouchSamplingService(true)
        }
        mChooseAppsPreference?.setOnPreferenceClickListener {
    }

    override fun onPreferenceChange(preference: Preference, newValue: Any): Boolean {
        if (HTSR_ENABLE_KEY == preference.key) {
            val isEnabled = newValue as Boolean
            mPrefs!!.edit().putBoolean(HTSR_STATE, isEnabled).apply()
            startTouchSamplingService(isEnabled)
        }
        return true
    }

    private fun startTouchSamplingService(enable: Boolean) {
        val serviceIntent = Intent(activity, TouchSamplingService::class.java)
        if (enable) {
        } else {
        }
    }

    companion object {
        private const val HTSR_ENABLE_KEY = "htsr_enable"
        const val SHAREDHTSR = "SHAREDHTSR"
        const val HTSR_STATE = "htsr_state"
    }
}
