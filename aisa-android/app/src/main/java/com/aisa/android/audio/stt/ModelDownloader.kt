package com.aisa.android.audio.stt

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipInputStream

class ModelDownloader(private val context: Context) {

    private val _downloadState = MutableStateFlow<DownloadState>(DownloadState.Idle)
    val downloadState: StateFlow<DownloadState> = _downloadState

    sealed class DownloadState {
        object Idle : DownloadState()
        data class Downloading(val progress: Float) : DownloadState()
        object Unzipping : DownloadState()
        data class Success(val path: String) : DownloadState()
        data class Error(val error: String) : DownloadState()
    }

    fun getModelDir(): File {
        return File(context.filesDir, "vosk-model-small-en-us-0.15")
    }

    fun isModelDownloaded(): Boolean {
        val modelDir = getModelDir()
        // Verify model files exist
        return modelDir.exists() && modelDir.isDirectory && File(modelDir, "am/final.mdl").exists()
    }

    suspend fun downloadAndUnzip() = withContext(Dispatchers.IO) {
        if (isModelDownloaded()) {
            _downloadState.value = DownloadState.Success(getModelDir().absolutePath)
            return@withContext
        }

        val modelUrl = "https://alphacephei.com/vosk/models/vosk-model-small-en-us-0.15.zip"
        val tempZipFile = File(context.cacheDir, "vosk_model.zip")

        try {
            _downloadState.value = DownloadState.Downloading(0f)
            Log.d("ModelDownloader", "Starting download from $modelUrl")

            val client = OkHttpClient()
            val request = Request.Builder().url(modelUrl).build()
            val response = client.newCall(request).execute()

            if (!response.isSuccessful) {
                _downloadState.value = DownloadState.Error("HTTP Error: ${response.code}")
                return@withContext
            }

            val body = response.body
            if (body == null) {
                _downloadState.value = DownloadState.Error("Empty HTTP response body")
                return@withContext
            }

            val totalBytes = body.contentLength()
            var bytesCopied = 0L
            val buffer = ByteArray(8192)

            body.byteStream().use { inputStream ->
                FileOutputStream(tempZipFile).use { outputStream ->
                    var bytes = inputStream.read(buffer)
                    while (bytes >= 0) {
                        outputStream.write(buffer, 0, bytes)
                        bytesCopied += bytes
                        if (totalBytes > 0) {
                            val progress = bytesCopied.toFloat() / totalBytes
                            _downloadState.value = DownloadState.Downloading(progress)
                        }
                        bytes = inputStream.read(buffer)
                    }
                }
            }

            Log.d("ModelDownloader", "Download complete. Unzipping model...")
            _downloadState.value = DownloadState.Unzipping

            val destDir = context.filesDir
            ZipInputStream(BufferedInputStream(tempZipFile.inputStream())).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    val file = File(destDir, entry.name)
                    if (entry.isDirectory) {
                        file.mkdirs()
                    } else {
                        file.parentFile?.mkdirs()
                        FileOutputStream(file).use { fos ->
                            val unzipBuffer = ByteArray(8192)
                            var read = zis.read(unzipBuffer)
                            while (read != -1) {
                                fos.write(unzipBuffer, 0, read)
                                read = zis.read(unzipBuffer)
                            }
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }

            Log.d("ModelDownloader", "Unzip complete.")
            if (tempZipFile.exists()) {
                tempZipFile.delete()
            }

            _downloadState.value = DownloadState.Success(getModelDir().absolutePath)

        } catch (e: Exception) {
            Log.e("ModelDownloader", "Error downloading model", e)
            _downloadState.value = DownloadState.Error(e.message ?: "Unknown error")
        }
    }
}
