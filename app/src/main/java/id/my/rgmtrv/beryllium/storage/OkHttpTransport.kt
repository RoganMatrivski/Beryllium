package id.my.rgmtrv.beryllium.storage

import id.my.rgmtrv.beryllium.core.FfiHttpError
import id.my.rgmtrv.beryllium.core.FfiHttpRequest
import id.my.rgmtrv.beryllium.core.FfiHttpResponse
import id.my.rgmtrv.beryllium.core.PlatformHttpTransport
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.coroutines.executeAsync
import java.io.IOException
import java.net.SocketTimeoutException

/** The app's one HTTP client, so core requests and book downloads share a connection pool. */
object Http {
    val client: OkHttpClient by lazy { OkHttpClient() }
}

/**
 * Runs the core's HTTP requests on OkHttp, so they follow Android's networking: user-installed
 * certificates, proxies and network-security config.
 */
object OkHttpTransport : PlatformHttpTransport {

    override suspend fun fetch(req: FfiHttpRequest): FfiHttpResponse {
        val body = req.body?.toRequestBody()
            // OkHttp rejects these methods without a body; the core sends none when it's empty.
            ?: if (req.method in NEEDS_BODY) ByteArray(0).toRequestBody() else null
        val request = Request.Builder()
            .url(req.url)
            .apply { req.headers.forEach { (k, v) -> header(k, v) } }
            .method(req.method, body)
            .build()
        return try {
            Http.client.newCall(request).executeAsync().use { resp ->
                FfiHttpResponse(
                    resp.code.toUShort(),
                    resp.headers.toMultimap().mapValues { it.value.joinToString(", ") },
                    withContext(Dispatchers.IO) { resp.body.bytes() }
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: SocketTimeoutException) {
            throw FfiHttpError.Timeout(e.message ?: "Timed out")
        } catch (e: IOException) {
            throw FfiHttpError.Network(e.message ?: e.javaClass.simpleName)
        }
    }

    private val NEEDS_BODY = setOf("POST", "PUT", "PATCH", "PROPPATCH", "REPORT")
}
