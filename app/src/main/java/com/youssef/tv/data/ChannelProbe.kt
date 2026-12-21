package com.youssef.tv.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
import javax.net.ssl.SSLException
import kotlin.coroutines.coroutineContext

/**
 * Asks a stream whether it answers, without downloading it.
 *
 * An HLS channel is a manifest, so the first kilobyte of the body is the whole answer: a 200 with
 * a manifest means the channel is up, a timeout or a 4xx/5xx means it is not. A range request keeps
 * a plain MP4 from being pulled down just to find out, and a HEAD that is refused is retried as a
 * ranged GET because plenty of stream servers do not implement HEAD.
 */
class ChannelProbe(
    private val timeoutMs: Int = DEFAULT_TIMEOUT_MS
) {

    suspend fun isAlive(url: String): Boolean = withContext(Dispatchers.IO) {
        coroutineContext.ensureActive()
        try {
            probe(url)
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (timeout: SocketTimeoutException) {
            false
        } catch (dns: UnknownHostException) {
            false
        } catch (tls: SSLException) {
            false
        } catch (io: IOException) {
            false
        } catch (other: Exception) {
            false
        }
    }

    private fun probe(url: String): Boolean {
        val first = request(url, method = "GET")
        if (first != null) return first
        // Some servers answer only HEAD, some only GET; try the other before calling it dead.
        return request(url, method = "HEAD") ?: false
    }

    /** null means "this method was refused", true/false is the answer. */
    private fun request(url: String, method: String): Boolean? {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            instanceFollowRedirects = true
            connectTimeout = timeoutMs
            readTimeout = timeoutMs
            setRequestProperty("User-Agent", "tv-health")
            setRequestProperty("Accept", "*/*")
            if (method == "GET") setRequestProperty("Range", "bytes=0-1023")
        }
        return try {
            val code = connection.responseCode
            when {
                code in 200..299 -> {
                    // Reading a little of the body is what proves the server is actually serving,
                    // not only answering a header request.
                    if (method == "GET") {
                        connection.inputStream.use { stream ->
                            val buffer = ByteArray(512)
                            val read = stream.read(buffer)
                            read > 0
                        }
                    } else {
                        true
                    }
                }
                code == 405 || code == 501 -> null // this method is not supported: try the other
                code in 300..399 -> true // a redirect that HttpURLConnection already followed
                else -> false
            }
        } catch (timeout: SocketTimeoutException) {
            false
        } finally {
            runCatching { connection.disconnect() }
        }
    }

    companion object {
        const val DEFAULT_TIMEOUT_MS = 6000

        /** How a status code reads when a probe is not doing the work: kept pure so it is testable. */
        fun aliveForStatus(code: Int): Boolean = code in 200..399
    }
}
