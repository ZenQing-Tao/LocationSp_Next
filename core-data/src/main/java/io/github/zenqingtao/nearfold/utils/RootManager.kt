package io.github.zenqingtao.nearfold.utils

import io.github.zenqingtao.nearfold.data.model.RootSetupTestResult
import io.github.zenqingtao.nearfold.data.model.RootSolution
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class RootManager {

    companion object {
        private const val TAG = "Nearfold"

        /**
         * 单次 `su` 调用的硬超时。
         *
         * APatch / Magisk 首次调用会弹授权框；用户没点、或者被别的超级用户管理器挂起时，
         * `Process.waitFor()` 会无限阻塞。启动链路是
         * `initialize() → recoverAfterBoot() → checkRootAccess() → executeCommand("id")`，
         * 一旦这一步卡住，`isInitializing` 永远为 true，界面就永久停在 InitializingScreen，
         * 表现为「装完打不开、一直转圈」。
         *
         * `BootCompletedReceiver` 早就用 `withTimeoutOrNull(8_000L)` 保护过同一条链路，
         * 这里补上等量级的硬上限，让「su 没有响应」能快速降级成「没有 Root」，
         * 而不是让调用线程陪 su 一起等下去。
         */
        private const val COMMAND_TIMEOUT_MS = 12_000L

        /** 超时后回收读线程的上限：进程已被 destroy，流会随之关闭，正常情况下立即返回。 */
        private const val READER_JOIN_MS = 1_000L
    }

    suspend fun checkRootAccess(solution: RootSolution = RootSolution.AUTO): Boolean =
        withContext(Dispatchers.IO) {
            val hasRoot = executeCommand("id").contains("uid=0(root)")
            if (hasRoot) applyRootBackgroundExemptions()
            hasRoot
        }

    suspend fun applyRootBackgroundExemptions(packageName: String = "io.github.zenqingtao.nearfold"): Boolean =
        withContext(Dispatchers.IO) {
            val cmds = """
                dumpsys deviceidle whitelist +$packageName 2>/dev/null || true
                cmd appops set $packageName RUN_IN_BACKGROUND allow 2>/dev/null || true
                cmd appops set $packageName RUN_ANY_IN_BACKGROUND allow 2>/dev/null || true
                cmd appops set $packageName WAKE_LOCK allow 2>/dev/null || true
                cmd appops set $packageName AUTO_REVOKE_PERMISSIONS_IF_UNUSED ignore 2>/dev/null || true
                am set-standby-bucket $packageName active 2>/dev/null || true
            """.trimIndent()
            executeCommand(cmds) != "ERROR"
        }

    /** Read-only diagnostics: no SELinux patches, probe files, or root scripts are needed. */
    suspend fun testRootSetup(solution: RootSolution = RootSolution.AUTO): RootSetupTestResult =
        withContext(Dispatchers.IO) {
            val idOutput = executeCommand("id")
            val service = XposedModuleStatus.mService
            var accessible = false
            var published = false
            var detail = "Framework disconnected"
            if (service != null) {
                try {
                    val snapshot = service.getRemotePreferences(FrameworkConfigChannel.GROUP)
                        .getString(FrameworkConfigChannel.SNAPSHOT_KEY, null)
                    accessible = true
                    published = snapshot != null
                    detail = if (published) "Configuration published; check Hook status for receiver confirmation"
                        else "Framework ready; no configuration published yet"
                } catch (error: Exception) {
                    detail = "${error.javaClass.simpleName}: ${error.message}"
                }
            }
            RootSetupTestResult(
                hasRoot = idOutput.contains("uid=0(root)"),
                idOutput = idOutput,
                solution = solution,
                frameworkConnected = service != null,
                remoteConfigAccessible = accessible,
                configPublished = published,
                frameworkDetail = detail
            )
        }

    /** Force-stops selected apps so their next launch loads the current module and configuration. */
    suspend fun forceStopApps(packages: List<String>): List<Pair<String, Boolean>> =
        withContext(Dispatchers.IO) {
            packages.map { pkg -> pkg to (executeCommand("am force-stop $pkg") != "ERROR") }
        }

    suspend fun grantMockLocation(): Boolean = withContext(Dispatchers.IO) {
        val result =
            executeCommand("appops set io.github.zenqingtao.nearfold android:mock_location allow")
        result != "ERROR"
    }

    suspend fun revokeMockLocation(): Boolean = withContext(Dispatchers.IO) {
        val result =
            executeCommand("appops set io.github.zenqingtao.nearfold android:mock_location default")
        result != "ERROR"
    }

    fun executeCommand(command: String): String = runCommand(command, null)

    fun executeCommandWithInput(command: String, input: String): String = runCommand(command, input)

    private fun runCommand(command: String, input: String?): String {
        return try {
            val process = ProcessBuilder("su", "-c", command).redirectErrorStream(true).start()
            // Drain output while feeding stdin, so neither pipe can fill and deadlock.
            var output = ""
            val reader = kotlin.concurrent.thread(name = "Nearfold-root-output", isDaemon = true) {
                output = process.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            }
            try {
                process.outputStream.bufferedWriter(Charsets.UTF_8).use { writer ->
                    if (input != null) writer.write(input)
                }
                // 用带超时的 waitFor 代替无参数的 waitFor()。
                // 用户没点授权框时 su 会一直不退出，无参版本会把调用线程钉死，
                // 进而让 isInitializing 永远为 true，界面永久停在 InitializingScreen。
                // 这里超时即当作失败返回 "ERROR"，让 checkRootAccess 走「没有 Root」
                // 的降级分支，而不是让调用线程陪 su 一起等下去。
                val finished = process.waitFor(COMMAND_TIMEOUT_MS, java.util.concurrent.TimeUnit.MILLISECONDS)
                if (!finished) {
                    android.util.Log.e(
                        TAG,
                        "Root command timed out after ${COMMAND_TIMEOUT_MS}ms, killing process: ${command.take(200)}"
                    )
                    process.destroy()
                    // destroy() 会关闭子进程管道，读线程随之退出；正常情况立即返回，
                    // 这里的 join 只为了避免读线程泄漏。
                    reader.join(READER_JOIN_MS)
                    return "ERROR"
                }

                reader.join()
                val exitCode = process.exitValue()
                if (exitCode == 0) output.ifEmpty { "SUCCESS" }
                else {
                    android.util.Log.e(TAG, "Root command failed ($exitCode): ${output.take(2000)}")
                    "ERROR"
                }
            } finally {
                process.destroy()
            }
        } catch (e: Exception) {
            android.util.Log.e(TAG, "Root command failed", e)
            "ERROR"
        }
    }
}
