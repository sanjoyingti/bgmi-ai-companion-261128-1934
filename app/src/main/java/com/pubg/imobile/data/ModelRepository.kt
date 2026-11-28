package com.pubg.imobile.data

import android.content.Context
import com.pubg.imobile.model.SecurityEventType
import com.pubg.imobile.model.modelById
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

sealed interface DownloadState {
    data object Idle : DownloadState
    data class Running(val bytes: Long, val total: Long) : DownloadState
    data class Done(val sha256: String, val bytes: Long) : DownloadState
    data class Failed(val message: String) : DownloadState
}

class ModelRepository(
    private val context: Context,
    private val log: SecurityLogRepository,
    private val scope: CoroutineScope
) {

    private val dir: File = File(context.filesDir, "models").apply { mkdirs() }
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    private val _states = MutableStateFlow<Map<String, DownloadState>>(emptyMap())
    val states: StateFlow<Map<String, DownloadState>> = _states.asStateFlow()

    fun fileFor(id: String): File = File(dir, "$id.onnx")
    private fun sidecarFor(id: String): File = File(dir, "$id.sha256")

    fun installedIds(): List<String> =
        dir.listFiles { f -> f.extension == "onnx" }.orEmpty().map { it.nameWithoutExtension }

    fun recordedChecksum(id: String): String? =
        runCatching { sidecarFor(id).readText().trim() }.getOrNull()?.takeIf { it.isNotBlank() }

    fun isInstalled(id: String): Boolean = fileFor(id).exists() && recordedChecksum(id) != null

    fun sizeOnDisk(id: String): Long = fileFor(id).length()

    fun stateFor(id: String): DownloadState =
        _states.value[id] ?: if (isInstalled(id)) DownloadState.Done(recordedChecksum(id).orEmpty(), sizeOnDisk(id)) else DownloadState.Idle

    fun download(id: String) {
        val info = modelById(id)
        if (_states.value[id] is DownloadState.Running) return
        _states.value = _states.value + (id to DownloadState.Running(0L, info.approxBytes))
        scope.launch(Dispatchers.IO) {
            var lastError = "unknown error"
            for (url in info.urls) {
                val result = runCatching { fetch(id, url) }
                if (result.isSuccess) {
                    val sha = sha256(fileFor(id))
                    sidecarFor(id).writeText(sha)
                    _states.value = _states.value + (id to DownloadState.Done(sha, fileFor(id).length()))
                    log.log(SecurityEventType.MODEL_LOADED, "INFO", "model" to id, "sha256" to sha, "url" to url)
                    return@launch
                } else {
                    lastError = result.exceptionOrNull()?.message ?: "download failed"
                }
            }
            _states.value = _states.value + (id to DownloadState.Failed(lastError))
        }
    }

    fun delete(id: String) {
        runCatching { fileFor(id).delete() }
        runCatching { sidecarFor(id).delete() }
        _states.value = _states.value + (id to DownloadState.Idle)
    }

    /**
     * Loads the model bytes and verifies the recorded SHA-256 first.
     * A mismatch logs MODEL_CHECKSUM_FAILED and returns failure.
     */
    fun loadVerified(id: String): Result<ByteArray> {
        val file = fileFor(id)
        if (!file.exists()) return Result.failure(IllegalStateException("Model not installed"))
        val expected = recordedChecksum(id)
            ?: return Result.failure(IllegalStateException("No recorded checksum"))
        val actual = sha256(file)
        if (!actual.equals(expected, ignoreCase = true)) {
            log.log(
                SecurityEventType.MODEL_CHECKSUM_FAILED,
                "ERROR",
                "model" to id,
                "expected" to expected,
                "actual" to actual
            )
            return Result.failure(IllegalStateException("Checksum mismatch"))
        }
        return runCatching { file.readBytes() }
    }

    private fun fetch(id: String, url: String) {
        val request = Request.Builder().url(url).build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("HTTP ${response.code}")
            val body = response.body ?: error("Empty body")
            val total = body.contentLength()
            val target = fileFor(id)
            val temp = File(dir, "$id.part")
            body.byteStream().use { input ->
                temp.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var written = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                        written += read
                        if (written % (256 * 1024) < 64 * 1024) {
                            _states.value = _states.value + (id to DownloadState.Running(written, total))
                        }
                    }
                }
            }
            if (target.exists()) target.delete()
            if (!temp.renameTo(target)) error("Could not store model")
            _states.value = _states.value + (id to DownloadState.Running(target.length(), target.length()))
        }
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
