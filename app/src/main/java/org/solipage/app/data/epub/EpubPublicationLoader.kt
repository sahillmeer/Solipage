package org.solipage.app.data.epub

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import org.readium.r2.shared.publication.Publication
import org.readium.r2.shared.publication.services.isRestricted
import org.readium.r2.shared.util.Try
import org.readium.r2.shared.util.asset.AssetRetriever
import org.readium.r2.shared.util.data.ReadError
import org.readium.r2.shared.util.http.HttpError
import org.readium.r2.shared.util.mediatype.MediaType
import org.readium.r2.shared.util.toAbsoluteUrl
import org.readium.r2.streamer.PublicationOpener
import org.readium.r2.streamer.parser.epub.EpubParser
import java.io.FileNotFoundException

sealed class EpubOpenResult {
    data class Success(val publication: Publication) : EpubOpenResult()
    data class Failure(val error: EpubOpenError) : EpubOpenResult()
}

/**
 * Offline-first EPUB publication loader built on Readium Kotlin Toolkit 3.1.2.
 *
 * - Reads local SAF `content://` URIs directly via [AssetRetriever] without broad storage
 *   permissions and without copying full EPUB archives into memory.
 * - Uses [OfflineHttpClient] so remote requests are always rejected while local resources
 *   inside the EPUB container remain accessible.
 * - Uses [EpubParser] directly so PDF/CBZ parsers from Readium are not instantiated.
 *
 * Callers are responsible for calling [Publication.close] when finished reading.
 */
class EpubPublicationLoader(
    context: Context,
    private val httpClient: OfflineHttpClient = OfflineHttpClient()
) {
    private val appContext = context.applicationContext

    private val assetRetriever: AssetRetriever by lazy {
        AssetRetriever(
            contentResolver = appContext.contentResolver,
            httpClient = httpClient
        )
    }

    private val publicationOpener: PublicationOpener by lazy {
        PublicationOpener(
            publicationParser = EpubParser()
        )
    }

    suspend fun openFromUri(uriString: String?): EpubOpenResult {
        if (uriString.isNullOrBlank()) {
            return EpubOpenResult.Failure(EpubOpenError.MissingUri)
        }

        return withContext(Dispatchers.IO) {
            val androidUri = runCatching { Uri.parse(uriString) }.getOrNull()
                ?: return@withContext EpubOpenResult.Failure(EpubOpenError.MissingUri)

            val scheme = androidUri.scheme?.lowercase()
            if (scheme == "http" || scheme == "https") {
                return@withContext EpubOpenResult.Failure(EpubOpenError.NetworkDisabled)
            }

            val absoluteUrl = androidUri.toAbsoluteUrl()
                ?: return@withContext EpubOpenResult.Failure(EpubOpenError.MissingUri)

            val assetResult = assetRetriever.retrieve(
                url = absoluteUrl,
                mediaType = MediaType.EPUB
            )

            val asset = when (assetResult) {
                is Try.Success -> assetResult.value
                is Try.Failure -> {
                    return@withContext EpubOpenResult.Failure(
                        mapRetrieveError(assetResult.value)
                    )
                }
            }

            if (!coroutineContext.isActive) {
                runCatching { asset.close() }
                return@withContext EpubOpenResult.Failure(EpubOpenError.Unknown("Opening cancelled."))
            }

            val openResult = publicationOpener.open(
                asset = asset,
                allowUserInteraction = false
            )

            when (openResult) {
                is Try.Success -> {
                    val publication = openResult.value
                    if (!coroutineContext.isActive || publication.isRestricted) {
                        runCatching { publication.close() }
                        if (publication.isRestricted) {
                            EpubOpenResult.Failure(EpubOpenError.DrmProtected)
                        } else {
                            EpubOpenResult.Failure(EpubOpenError.Unknown("Opening cancelled."))
                        }
                    } else {
                        EpubOpenResult.Success(publication)
                    }
                }
                is Try.Failure -> {
                    runCatching { asset.close() }
                    EpubOpenResult.Failure(mapOpenError(openResult.value))
                }
            }
        }
    }

    internal companion object {
        fun mapRetrieveError(error: AssetRetriever.RetrieveUrlError): EpubOpenError {
            return when (error) {
                is AssetRetriever.RetrieveUrlError.SchemeNotSupported -> {
                    val scheme = error.scheme.value.lowercase()
                    if (scheme == "http" || scheme == "https") {
                        EpubOpenError.NetworkDisabled
                    } else {
                        EpubOpenError.UnsupportedFormat
                    }
                }
                is AssetRetriever.RetrieveUrlError.FormatNotSupported -> EpubOpenError.UnsupportedFormat
                is AssetRetriever.RetrieveUrlError.Reading -> mapReadError(error.cause)
            }
        }

        fun mapOpenError(error: PublicationOpener.OpenError): EpubOpenError {
            return when (error) {
                is PublicationOpener.OpenError.FormatNotSupported -> EpubOpenError.UnsupportedFormat
                is PublicationOpener.OpenError.Reading -> mapReadError(error.cause)
            }
        }

        fun mapReadError(error: ReadError): EpubOpenError {
            return when (error) {
                is ReadError.OutOfMemory -> EpubOpenError.OutOfMemory
                is ReadError.Decoding -> EpubOpenError.InvalidOrCorrupt
                is ReadError.UnsupportedOperation -> EpubOpenError.UnsupportedFormat
                is ReadError.Access -> {
                    val cause = error.cause
                    when {
                        cause is HttpError -> EpubOpenError.NetworkDisabled
                        cause.message.contains("permission", ignoreCase = true) ||
                            cause.message.contains("security", ignoreCase = true) ->
                            EpubOpenError.PermissionDenied
                        cause.message.contains("not found", ignoreCase = true) ||
                            cause.message.contains("ENOENT", ignoreCase = true) ||
                            error.cause.cause?.let { it.message.contains(FileNotFoundException::class.java.simpleName) } == true ->
                            EpubOpenError.FileNotFound
                        else -> EpubOpenError.UnreadableStream
                    }
                }
            }
        }
    }
}
