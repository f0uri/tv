package com.youssef.tv.data

import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.MalformedURLException
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
import java.util.zip.GZIPInputStream
import javax.net.ssl.SSLException

/** Why a playlist could not be read, in words the screen can show. */
sealed class FetchFailure(val key: String) : Exception(key) {
    class Http(val code: Int) : FetchFailure("HTTP_$code")
    data object Timeout : FetchFailure("TIMEOUT")
    data object Dns : FetchFailure("DNS")
    data object Tls : FetchFailure("TLS")
    data object Empty : FetchFailure("EMPTY")
    data object Invalid : FetchFailure("INVALID")
    data object Network : FetchFailure("NETWORK")
}

/**
 * What a person pastes is not always an address: a link copied from a page carries invisible
 * characters, a second line, or no scheme at all. This turns it into something to fetch without
 * changing where it points.
 */
object Addresses {

    fun normalize(input: String): String? {
        val text = input
            .replace("\uFEFF", "")
            .replace("\u200B", "")
            .replace("\u200C", "")
            .replace("\u200D", "")
            .replace("\u200E", "")
            .replace("\u200F", "")
            .replace("\u00A0", " ")
        // A paste can bring a whole message: the address is the one token that is one.
        val tokens = text.lineSequence()
            .flatMap { line -> line.trim().split(' ', '\t').asSequence() }
            .map { it.trim().trim('"', '\'', '<', '>', ',', ';') }
            .filter { it.isNotEmpty() }
            .toList()
        val token = tokens.firstOrNull { it.startsWith("http://", true) || it.startsWith("https://", true) }
            ?: tokens.firstOrNull { it.contains('.') && !it.contains('@') && !it.contains("://") }
            ?: return null
        return when {
            token.startsWith("http://", true) || token.startsWith("https://", true) -> token
            token.contains("://") -> null // ftp, file, whatever else: not a playlist address
            else -> "https://" + token
        }
    }

    /**
     * The addresses to try, in order. A missing scheme becomes https, and the other scheme is a
     * second chance: some networks break TLS to a host that still answers over http.
     */
    fun candidates(address: String): List<String> {
        val https = if (address.startsWith("http://", true)) {
            "https://" + address.substring("http://".length)
        } else {
            address
        }
        val http = if (https.startsWith("https://", true)) {
            "http://" + https.substring("https://".length)
        } else {
            null
        }
        return if (address.startsWith("http://", true)) {
            listOf(address, https)
        } else {
            listOfNotNull(https, http)
        }
    }
}

/**
 * Downloads a playlist.
 *
 * Nothing about the response is taken on trust except its body: the content type GitHub Pages
 * sends (`audio/x-mpegurl`) is not the only one in use, so the bytes are read and parsed whatever
 * the header says. Redirects are followed by hand, including the http→https hop that
 * HttpURLConnection refuses, and a 2.6 MB playlist is given a read timeout that fits it.
 */
class PlaylistFetcher {

    fun fetch(address: String, onProgress: (Int) -> Unit = {}): String {
        var lastFailure: FetchFailure? = null
        for (candidate in Addresses.candidates(address)) {
            try {
                return fetchOne(candidate, onProgress)
            } catch (failure: FetchFailure) {
                lastFailure = failure
                // Only a failure to reach the host at all earns the other scheme; a server that
                // answered with a status, or a download that timed out, is the answer.
                val worthRetrying = failure is FetchFailure.Tls ||
                    failure is FetchFailure.Network ||
                    failure is FetchFailure.Dns
                if (!worthRetrying) throw failure
            }
        }
        throw lastFailure ?: FetchFailure.Network
    }

    private fun fetchOne(address: String, onProgress: (Int) -> Unit): String {
        var current = address
        var hops = 0
        while (hops <= MAX_REDIRECTS) {
            val connection = try {
                (URL(current).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = false
                    connectTimeout = CONNECT_TIMEOUT_MS
                    readTimeout = READ_TIMEOUT_MS
                    requestMethod = "GET"
                    setRequestProperty("User-Agent", "tv-playlist")
                    setRequestProperty("Accept", "*/*")
                    setRequestProperty("Accept-Encoding", "gzip")
                }
            } catch (malformed: MalformedURLException) {
                throw FetchFailure.Invalid
            }

            try {
                val code = try {
                    connection.responseCode
                } catch (timeout: SocketTimeoutException) {
                    throw FetchFailure.Timeout
                } catch (dns: UnknownHostException) {
                    throw FetchFailure.Dns
                } catch (tls: SSLException) {
                    throw FetchFailure.Tls
                }

                if (code in 300..399) {
                    val location = connection.getHeaderField("Location")
                        ?: throw FetchFailure.Http(code)
                    current = URL(URL(current), location).toString()
                    hops++
                    continue
                }
                if (code !in 200..299) throw FetchFailure.Http(code)

                val total = connection.contentLengthLong
                val bytes: ByteArray = connection.inputStream.use { raw ->
                    val body = if (connection.contentEncoding?.equals("gzip", true) == true) GZIPInputStream(raw) else raw
                    body.readBytesCounting(total, onProgress)
                }
                if (bytes.isEmpty()) throw FetchFailure.Empty
                return bytes.toString(Charsets.UTF_8)
            } catch (timeout: SocketTimeoutException) {
                throw FetchFailure.Timeout
            } catch (dns: UnknownHostException) {
                throw FetchFailure.Dns
            } catch (tls: SSLException) {
                throw FetchFailure.Tls
            } catch (failure: FetchFailure) {
                throw failure
            } catch (io: IOException) {
                throw FetchFailure.Network
            } finally {
                connection.disconnect()
            }
        }
        throw FetchFailure.Http(310)
    }

    private fun InputStream.readBytesCounting(total: Long, onProgress: (Int) -> Unit): ByteArray {
        val buffer = ByteArray(64 * 1024)
        val out = java.io.ByteArrayOutputStream(if (total in 1..MAX_EXPECTED) total.toInt() else 64 * 1024)
        var read: Int
        var written = 0
        var lastPercent = -1
        while (read(buffer).also { read = it } > 0) {
            out.write(buffer, 0, read)
            written += read
            if (total > 0) {
                val percent = ((written * 100) / total).toInt().coerceIn(0, 100)
                if (percent != lastPercent) {
                    lastPercent = percent
                    onProgress(percent)
                }
            }
        }
        return out.toByteArray()
    }

    private companion object {
        const val CONNECT_TIMEOUT_MS = 20_000
        const val READ_TIMEOUT_MS = 60_000
        const val MAX_REDIRECTS = 5
        const val MAX_EXPECTED = 8L * 1024 * 1024
    }
}
