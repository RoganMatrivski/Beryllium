package id.my.rgmtrv.beryllium.epub

import android.content.Context
import android.net.Uri
import id.my.rgmtrv.beryllium.data.BookSource
import org.readium.r2.shared.publication.Publication
import org.readium.r2.shared.util.asset.AssetRetriever
import org.readium.r2.shared.util.getOrElse
import org.readium.r2.shared.util.http.DefaultHttpClient
import org.readium.r2.shared.util.resource.TransformingContainer
import org.readium.r2.shared.util.toAbsoluteUrl
import org.readium.r2.streamer.PublicationOpener
import org.readium.r2.streamer.parser.DefaultPublicationParser

/**
 * The one place that runs Readium's "open a file" pipeline
 * (AssetRetriever -> PublicationOpener -> Publication). Both the reader and the
 * importer call this instead of duplicating the setup.
 *
 * Caller must close() the returned Publication when done with it.
 */
class PublicationRepository(context: Context, private val forReading: Boolean = false) {

    private val appContext = context.applicationContext
    private val httpClient = DefaultHttpClient()
    private val assetRetriever = AssetRetriever(appContext.contentResolver, httpClient)
    private val publicationParser = DefaultPublicationParser(
        appContext,
        httpClient = httpClient,
        assetRetriever = assetRetriever,
        pdfFactory = null // EPUB only
    )
    private val publicationOpener = PublicationOpener(publicationParser)

    /** Convenience for the common case of opening straight from a picked file Uri. */
    suspend fun openPublication(uri: Uri): Result<Publication> =
        openPublication(BookSource.Local(uri.toString()))

    suspend fun openPublication(source: BookSource): Result<Publication> {
        // Turn the BookSource into the absolute URL Readium opens. The type is
        // inferred (AssetRetriever.retrieve wants an AbsoluteUrl, not a plain Url).
        val url = when (source) {
            is BookSource.Local ->
                Uri.parse(source.uri).toAbsoluteUrl()
                    ?: return Result.failure(
                        IllegalArgumentException("Not a usable file Uri: ${source.uri}")
                    )

            is BookSource.Remote ->
                // Remote books are downloaded first (RemoteBookCache) and opened as Local files.
                return Result.failure(
                    UnsupportedOperationException("Download remote books before opening them")
                )
        }

        val asset = assetRetriever.retrieve(url)
            .getOrElse { return Result.failure(Exception("Could not read file: $it")) }

        // Only the reader gets the ornament script; import and sync read metadata, not pages.
        // Passed to open(): Readium 3.4's open() shadows the constructor's onCreatePublication, so that one never runs.
        val publication = publicationOpener.open(
            asset,
            allowUserInteraction = false,
            onCreatePublication = { if (forReading) container = TransformingContainer(container, ::injectOrnamentScript) }
        )
            .getOrElse {
                asset.close()
                return Result.failure(Exception("Could not parse EPUB: $it"))
            }

        return Result.success(publication)
    }
}
