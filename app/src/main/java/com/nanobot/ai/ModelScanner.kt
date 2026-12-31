package com.nanobot.ai

import android.os.Environment
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** A model file discovered on the device. */
data class FoundModel(
    val path: String,
    val displayName: String,
    val sizeBytes: Long
)

/**
 * Auto-detects local models by scanning shared storage for GGUF files
 * (llama.cpp style) and common model folders. Best effort: on Android 13+
 * broad storage reads are restricted, so we scan what the app can legally see
 * (shared storage on old Android, the app's own dirs and public Media dirs).
 */
class ModelScanner {

    suspend fun scan(): List<FoundModel> = withContext(Dispatchers.IO) {
        val results = LinkedHashMap<String, FoundModel>()
        val roots: List<File> = listOfNotNull(environmentExternalStorage()) + commonPublicDirs()
        roots.forEach { root -> walk(root, 0, results) }
        results.values.sortedByDescending { it.sizeBytes }
    }

    private fun environmentExternalStorage(): File? =
        Environment.getExternalStorageDirectory()?.takeIf { it.isDirectory }

    private fun commonPublicDirs(): List<File> {
        val names = listOf(
            Environment.DIRECTORY_DOWNLOADS,
            Environment.DIRECTORY_DOCUMENTS,
            "Models",
            "models"
        )
        return names.mapNotNull { name ->
            runCatching { Environment.getExternalStoragePublicDirectory(name) }.getOrNull()
        }.filter { it.isDirectory }
    }

    private fun walk(dir: File, depth: Int, out: LinkedHashMap<String, FoundModel>) {
        if (depth > 4) return
        val children = dir.listFiles() ?: return
        for (child in children) {
            if (out.size >= 50) return
            runCatching {
                if (child.isDirectory) {
                    walk(child, depth + 1, out)
                } else if (child.name.endsWith(".gguf", ignoreCase = true)) {
                    out[child.absolutePath] = FoundModel(
                        path = child.absolutePath,
                        displayName = "${child.nameWithoutExtension} (on-device)",
                        sizeBytes = child.length()
                    )
                }
            }
        }
    }
}

private fun File.nameWithoutExtension(): String = name.substringBeforeLast('.')