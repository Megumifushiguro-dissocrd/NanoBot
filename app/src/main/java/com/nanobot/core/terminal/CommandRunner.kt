package com.nanobot.core.terminal

import android.content.Context
import android.content.Intent
import android.net.Uri
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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
    const val DEFAULT_TIMEOUT_MS = 30_000L

    data class RunResult(val output: String, val exitCode: Int, val timedOut: Boolean = false)

    /**
     * Runs [command] with a hard timeout. Output is drained on a daemon thread
     * so a chatty process can never block the timeout, and the process tree is
     * force-killed when the deadline passes.
     */
    suspend fun run(
        command: String,
        timeoutMs: Long = DEFAULT_TIMEOUT_MS
    ): Result<RunResult> = withContext(Dispatchers.IO) {
        if (command.isBlank()) return@withContext Result.failure(Exception("Empty command."))
        try {
            val process = ProcessBuilder("sh", "-c", command)
                .redirectErrorStream(true)
                .start()
            val collected = StringBuilder()
            val reader = Thread {
                try {
                    process.inputStream.bufferedReader().use { br ->
                        while (true) {
                            val line = br.readLine() ?: break
                            synchronized(collected) {
                                if (collected.length < MAX_OUTPUT) {
                                    collected.append(line).append('\n')
                                }
                            }
                        }
                    }
                } catch (_: Exception) {
                    // stream closed after timeout/destroy — normal
                }
            }.apply {
                isDaemon = true
                name = "nanobot-cmd-reader"
                start()
            }

            val finished = process.waitFor(timeoutMs, TimeUnit.MILLISECONDS)
            if (!finished) {
                process.destroy()
                runCatching { process.destroyForcibly() }
                reader.join(500)
            } else {
                reader.join(1_500)
            }

            val output = synchronized(collected) { collected.toString().trim() }
            if (!finished) {
                Result.success(
                    RunResult(
                        output = (if (output.isEmpty()) "" else "$output\n") +
                            "[timed out after ${timeoutMs}ms]",
                        exitCode = -1,
                        timedOut = true
                    )
                )
            } else {
                Result.success(RunResult(output, process.exitValue()))
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(e)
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
     * Hand a command to Termux for execution. Requires Termux's RUN_COMMAND
     * permission (Termux:API / allow-external-apps); otherwise returns false
     * and the UI can fall back to opening Termux.
     */
    fun termuxRunCommand(context: Context, command: String): Boolean {
        if (!termuxInstalled(context)) return false
        val intent = Intent("com.termux.RUN_COMMAND").apply {
            setClassName("com.termux", "com.termux.app.RunCommandService")
            putExtra("com.termux.RUN_COMMAND_PATH", "/data/data/com.termux/files/usr/bin/bash")
            putExtra("com.termux.RUN_COMMAND_ARGUMENTS", arrayOf("-c", command))
            putExtra("com.termux.RUN_COMMAND_WORKDIR", "/data/data/com.termux/files/home")
            putExtra("com.termux.RUN_COMMAND_BACKGROUND", true)
        }
        return runCatching { context.startService(intent) }.isSuccess
    }

    /** Open Termux, or its F-Droid page when Termux isn't installed. */
    fun openTermux(context: Context): Boolean = runCatching {
        val launch = context.packageManager.getLaunchIntentForPackage("com.termux")
        val intent = launch ?: Intent(
            Intent.ACTION_VIEW,
            Uri.parse("https://f-droid.org/packages/com.termux/")
        )
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }.isSuccess

    /** List of running PIDs (read-only utility for diagnostics). */
    fun runningProcesses(): List<Long> = runCatching {
        File("/proc").listFiles { f -> f.name.all { it.isDigit() } }
            ?.mapNotNull { it.name.toLongOrNull() }
            ?: emptyList()
    }.getOrDefault(emptyList())
}
