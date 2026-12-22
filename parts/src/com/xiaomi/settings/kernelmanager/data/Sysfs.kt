package com.xiaomi.settings.kernelmanager.data

import android.util.Log
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

private const val TAG = "KernelManager"

object Sysfs {
    fun readText(path: String): String? {
        return try {
            val file = File(path)
            if (!file.exists()) null else file.readText().trim()
        } catch (e: IOException) {
            null
        } catch (e: SecurityException) {
            null
        }
    }

    fun readLong(path: String): Long? = readText(path)?.toLongOrNull()

    fun readInt(path: String): Int? = readText(path)?.toIntOrNull()

    fun write(path: String, value: String): WriteResult {
        return try {
            FileOutputStream(File(path), false).use { stream ->
                stream.write(value.toByteArray(Charsets.US_ASCII))
                stream.flush()
            }
            WriteResult.Success
        } catch (e: SecurityException) {
            Log.w(TAG, "SELinux denied write to $path", e)
            WriteResult.Failure("Permission denied writing $path")
        } catch (e: IOException) {
            Log.w(TAG, "Failed to write $path", e)
            WriteResult.Failure("Cannot write $path: ${e.message ?: "I/O error"}")
        }
    }

    fun isWritable(path: String): Boolean {
        return try {
            File(path).canWrite()
        } catch (e: SecurityException) {
            false
        }
    }
}

sealed interface WriteResult {
    object Success : WriteResult
    data class Failure(val message: String) : WriteResult
}
