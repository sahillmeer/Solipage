package org.solipage.app.data.epub

import org.readium.r2.shared.util.DebugError
import org.readium.r2.shared.util.Try
import org.readium.r2.shared.util.http.HttpClient
import org.readium.r2.shared.util.http.HttpError
import org.readium.r2.shared.util.http.HttpRequest
import org.readium.r2.shared.util.http.HttpStreamResponse
import org.readium.r2.shared.util.http.HttpTry

/**
 * Offline-only Readium [HttpClient] preserving Solipage's zero-network privacy commitment.
 *
 * Rejects every remote HTTP/HTTPS request immediately without opening sockets.
 * Local EPUB resources served via `content://`, `file://`, and Readium's in-process
 * `WebViewServer` (`shouldInterceptRequest`) do not go through [HttpClient] and continue
 * to work completely offline.
 */
class OfflineHttpClient : HttpClient {
    override suspend fun stream(request: HttpRequest): HttpTry<HttpStreamResponse> {
        return Try.failure(
            HttpError.Unreachable(
                DebugError("Network access is disabled in Solipage (offline-only): ${request.url}")
            )
        )
    }
}
