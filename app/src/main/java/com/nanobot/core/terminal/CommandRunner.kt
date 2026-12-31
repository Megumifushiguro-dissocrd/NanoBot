package com.nanobot.core.terminal

import android.content.Context
import android.content.Intent
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Terminal powers for bots (and the manual Terminal screen).
 *
 * Nano Bot executes commands through the device shell. Without root, only
 * commands the app's own user is allowed to run will succeed. For package
 * management (pkg / npm / apt ...) the app hands the command to Termux when
 * it is installed — that is the supported, non-root way.
 */
object CommandRunner {

    private const val MAX_OUTPUT = 120_000
    private const val DEFAULT_TIMEOUT_MS = 30_000L

    data class RunResult(val output: String, val exitCode: Int, val timedOut: Boolean = false)

    suspend fun run(
        command: String,
        timeoutMs: Long = DEFAULT_TIMEOUT_MS
    ): Result<RunResult> = withContext(Dispatchers.IO) {
        if (command.isBlank()) return@withContext Result.failure(Exception("Empty command."))
        runCatching {
            val process = ProcessBuilder("sh", "-c", command)
                .redirectErrorStream(true)
                .start()
            val collected = StringBuilder()
            val reader = process.inputStream.bufferedReader()
            val timeout = withTimeoutOrNull(timeoutMs) {
                while (true) {
                    val line = reader.readLine() ?: break
                    if (collected.length < MAX_OUTPUT) collected.append(line).append('\n')
                }
                process.waitFor()
            }
            if (timeout == null) {
                process.destroy()
                return@runCatching RunResult(
                    output = collected.toString() + "\n[timed out after ${timeoutMs}ms]",
                    exitCode = -1,
                    timedOut = true
                )
            }
            RunResult(collected.toString().trim(), timeout)
        }
    }

    // ------------------------------------------------------------- Termux bridge

    /** True when Termux (the package manager home for pkg/npm on Android) is installed. */
    fun termuxInstalled(context: Context): Boolean = try {
        context.packageManager.getPackageInfo("com.termux", 0)
        true
    } catch (e: Exception) {
        false
    }

    /**
     * Hand a command to Termux for execution. Termux shows a confirmation
     * prompt; with the RUN_COMMAND permission granted it runs straight away.
     */
    fun termuxRunCommand(context: Context, command: String): Boolean {
        if (!termuxInstalled(context)) return false
        val intent = Intent("com.termux.RUN_COMMAND").apply {
            `setClass`(Intent().setClassName("com.termux", "com.termux.app.RunCommandService"))
            putExtra("com.termux.RUN_COMMAND_PATH", "/data/data/com.termux/files/usr/bin/bash")
            putExtra("com.termux.RUN_COMMAND_ARGUMENTS", arrayOf("-c", command))
            putExtra("com.termux.RUN_COMMAND_WORKDIR", "/data/data/com.termux/files/home")
            putExtra("com.termux.RUN_COMMAND_BACKGROUND", false)
        }
        return runCatching { context.startService(intent) }.isSuccess
    }

    fun openTermux(context: Context): Boolean = runCatching {
        context.startActivity(
            Intent().setClassName("com.termux", "com.termux.RunTaskActivity")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }.isSuccess

    /** Kill switch used by "stop task" style controls. */
    fun runningProcesses(): List<Long> = runCatching {
        File("/proc").listFiles { f -> f.name.all { it.isDigit() } }?.mapNotNull { it.name.toLongOrNull() }
            ?: emptyList()
    }.getOrDefault(emptyList())

    @Suppress("unused")
    private val keepAlive = TimeUnit.MILLISECONDS
}