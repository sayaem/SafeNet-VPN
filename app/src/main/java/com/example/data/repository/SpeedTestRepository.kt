package com.example.data.repository

import com.example.core.Constants
import com.example.data.local.db.SpeedTestDao
import com.example.data.local.db.SpeedTestEntity
import com.example.domain.model.SpeedTestResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okio.BufferedSink
import java.io.IOException
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

data class SpeedTestProgress(
    val phase: SpeedTestPhase,
    val liveMbps: Double,
    val pingMs: Int,
    val progressFraction: Float
)

enum class SpeedTestPhase {
    IDLE, PING, DOWNLOAD, UPLOAD, COMPLETE
}

@Singleton
class SpeedTestRepository @Inject constructor(
    private val okHttpClient: OkHttpClient,
    private val speedTestDao: SpeedTestDao
) {
    val history: Flow<List<SpeedTestResult>> =
        speedTestDao.getAllSpeedTests().map { list -> list.map { it.toDomain() } }

    suspend fun runSpeedTest(
        viaVpn: Boolean,
        serverLabel: String,
        onProgress: (SpeedTestProgress) -> Unit
    ): Result<SpeedTestResult> = withContext(Dispatchers.IO) {
        runCatching {
            val testClient = okHttpClient.newBuilder()
                .connectTimeout(12, TimeUnit.SECONDS)
                .readTimeout(25, TimeUnit.SECONDS)
                .writeTimeout(25, TimeUnit.SECONDS)
                .build()

            // 1. Ping Phase (average of 3 HTTP 204 probes)
            onProgress(SpeedTestProgress(SpeedTestPhase.PING, 0.0, 0, 0.08f))
            val latencies = mutableListOf<Long>()
            repeat(3) { idx ->
                val startNs = System.nanoTime()
                val req = Request.Builder().url(Constants.SPEED_TEST_PING_URL).head().build()
                testClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful && resp.code != 204) {
                        throw IOException("Ping endpoint failed with HTTP ${resp.code}")
                    }
                }
                val elapsedMs = (System.nanoTime() - startNs) / 1_000_000L
                latencies += elapsedMs.coerceAtLeast(1L)
                onProgress(
                    SpeedTestProgress(
                        SpeedTestPhase.PING,
                        0.0,
                        latencies.average().toInt(),
                        0.10f + (idx + 1) * 0.05f
                    )
                )
            }
            val avgPing = latencies.average().toInt().coerceAtLeast(1)

            // 2. Download Phase (5 MB stream with live throughput sampling)
            val dlStartNs = System.nanoTime()
            var totalDownloaded = 0L
            val dlReq = Request.Builder().url(Constants.SPEED_TEST_DOWNLOAD_URL).get().build()
            testClient.newCall(dlReq).execute().use { resp ->
                if (!resp.isSuccessful) throw IOException("Download test failed (${resp.code})")
                val body = resp.body ?: throw IOException("Empty download response")
                val stream = body.byteStream()
                val buffer = ByteArray(16 * 1024)
                var read: Int
                var lastEmitNs = dlStartNs
                while (stream.read(buffer).also { read = it } != -1) {
                    totalDownloaded += read
                    val nowNs = System.nanoTime()
                    val elapsedSec = ((nowNs - dlStartNs) / 1_000_000_000.0).coerceAtLeast(0.05)
                    if (nowNs - lastEmitNs > 80_000_000L) {
                        val mbps = (totalDownloaded * 8.0) / (elapsedSec * 1_000_000.0)
                        val frac = 0.25f + (totalDownloaded / 5_000_000f).coerceIn(0f, 1f) * 0.40f
                        onProgress(SpeedTestProgress(SpeedTestPhase.DOWNLOAD, mbps, avgPing, frac))
                        lastEmitNs = nowNs
                    }
                }
            }
            val dlDurationSec = ((System.nanoTime() - dlStartNs) / 1_000_000_000.0).coerceAtLeast(0.05)
            val downloadMbps = (totalDownloaded * 8.0) / (dlDurationSec * 1_000_000.0)

            // 3. Upload Phase (1.5 MB payload with live write progress)
            val uploadTotalBytes = 1_500_000L
            val ulStartNs = System.nanoTime()
            val payloadBody = object : RequestBody() {
                override fun contentType() = "application/octet-stream".toMediaType()
                override fun contentLength(): Long = uploadTotalBytes
                override fun writeTo(sink: BufferedSink) {
                    val chunk = ByteArray(16 * 1024) { 0x5A }
                    var sent = 0L
                    var lastEmitNs = System.nanoTime()
                    while (sent < uploadTotalBytes) {
                        val toWrite = minOf(chunk.size.toLong(), uploadTotalBytes - sent).toInt()
                        sink.write(chunk, 0, toWrite)
                        sent += toWrite
                        val nowNs = System.nanoTime()
                        if (nowNs - lastEmitNs > 80_000_000L) {
                            val elapsedSec = ((nowNs - ulStartNs) / 1_000_000_000.0).coerceAtLeast(0.05)
                            val mbps = (sent * 8.0) / (elapsedSec * 1_000_000.0)
                            val frac = 0.65f + (sent.toFloat() / uploadTotalBytes) * 0.32f
                            onProgress(SpeedTestProgress(SpeedTestPhase.UPLOAD, mbps, avgPing, frac))
                            lastEmitNs = nowNs
                        }
                    }
                    sink.flush()
                }
            }
            val ulReq = Request.Builder().url(Constants.SPEED_TEST_UPLOAD_URL).post(payloadBody).build()
            testClient.newCall(ulReq).execute().use { resp ->
                if (!resp.isSuccessful) throw IOException("Upload test failed (${resp.code})")
            }
            val ulDurationSec = ((System.nanoTime() - ulStartNs) / 1_000_000_000.0).coerceAtLeast(0.05)
            val uploadMbps = (uploadTotalBytes * 8.0) / (ulDurationSec * 1_000_000.0)

            val result = SpeedTestResult(
                timestampMillis = System.currentTimeMillis(),
                pingMs = avgPing,
                downloadMbps = downloadMbps,
                uploadMbps = uploadMbps,
                viaVpn = viaVpn,
                serverLabel = serverLabel
            )

            speedTestDao.insertSpeedTest(
                SpeedTestEntity(
                    timestampMillis = result.timestampMillis,
                    pingMs = result.pingMs,
                    downloadMbps = result.downloadMbps,
                    uploadMbps = result.uploadMbps,
                    viaVpn = result.viaVpn,
                    serverLabel = result.serverLabel
                )
            )
            onProgress(SpeedTestProgress(SpeedTestPhase.COMPLETE, downloadMbps, avgPing, 1f))
            result
        }
    }

    suspend fun clearHistory() {
        speedTestDao.clearSpeedTests()
    }
}
