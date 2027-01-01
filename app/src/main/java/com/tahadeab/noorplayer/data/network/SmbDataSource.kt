package com.tahadeab.noorplayer.data.network

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSourceException
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.TransferListener
import androidx.media3.datasource.okhttp.OkHttpDataSource
import com.hierynomus.msdtyp.AccessMask
import com.hierynomus.msfscc.FileAttributes
import com.hierynomus.msfscc.fileinformation.FileStandardInformation
import com.hierynomus.mssmb2.SMB2CreateDisposition
import com.hierynomus.mssmb2.SMB2ShareAccess
import com.hierynomus.smbj.SMBClient
import com.hierynomus.smbj.connection.Connection
import com.hierynomus.smbj.session.Session
import com.hierynomus.smbj.share.DiskShare
import com.hierynomus.smbj.share.File as SmbFile
import java.io.IOException
import java.util.EnumSet

/**
 * Seekable Media3 [DataSource] streaming files from an SMBv2/v3 share using smbj.
 * Credentials are looked up from [NetworkCredentialRegistry] by host and never stored here.
 */
@OptIn(UnstableApi::class)
class SmbDataSource : BaseDataSource(/* isNetwork = */ true) {

    private var connection: Connection? = null
    private var session: Session? = null
    private var share: DiskShare? = null
    private var file: SmbFile? = null
    private var currentUri: Uri? = null
    private var fileOffset: Long = 0L
    private var bytesRemaining: Long = 0L
    private var opened: Boolean = false

    override fun open(dataSpec: DataSpec): Long {
        transferInitializing(dataSpec)
        val uri = dataSpec.uri
        currentUri = uri
        val location = NetworkUrlValidator.parseSmbUrl(uri.toString())
            ?: throw DataSourceException(
                IOException("Invalid SMB URL: $uri"),
                PlaybackException.ERROR_CODE_IO_UNSPECIFIED
            )
        val creds = NetworkCredentialRegistry.get(NetworkProtocol.SMB, location.host)
        val client = SMBClient(SmbClient.defaultConfig())
        try {
            val conn = client.connect(location.host)
            connection = conn
            val sess = conn.authenticate(SmbClient.authContext(creds?.username.orEmpty(), creds?.password.orEmpty()))
            session = sess
            val disk = sess.connectShare(location.share) as? DiskShare
                ?: throw IOException("Share ${location.share} is not accessible")
            share = disk
            val remotePath = "\\" + location.path.replace('/', '\\').trimStart('\\')
            val smbFile = disk.openFile(
                remotePath,
                EnumSet.of(AccessMask.GENERIC_READ),
                EnumSet.noneOf(FileAttributes::class.java),
                SMB2ShareAccess.ALL,
                SMB2CreateDisposition.FILE_OPEN,
                null
            )
            file = smbFile
            val size = smbFile.getFileInformation(FileStandardInformation::class.java).endOfFile
            fileOffset = dataSpec.position
            if (fileOffset > size) throw IOException("SMB offset beyond end of file")
            val requested = if (dataSpec.length != C.LENGTH_UNSET.toLong()) dataSpec.length else size - fileOffset
            bytesRemaining = minOf(requested, size - fileOffset).coerceAtLeast(0L)
            opened = true
            transferStarted(dataSpec)
            return if (dataSpec.length != C.LENGTH_UNSET.toLong()) dataSpec.length else bytesRemaining
        } catch (e: Exception) {
            closeQuietly()
            throw if (e is DataSourceException) e else DataSourceException(
                e as? IOException ?: IOException(e),
                PlaybackException.ERROR_CODE_IO_UNSPECIFIED
            )
        }
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        if (bytesRemaining == 0L) return C.RESULT_END_OF_INPUT
        val toRead = minOf(length.toLong(), bytesRemaining).toInt()
        val smbFile = file ?: return C.RESULT_END_OF_INPUT
        val read = try {
            smbFile.read(buffer, fileOffset, offset, toRead)
        } catch (e: Exception) {
            throw IOException("SMB read failed", e)
        }
        if (read == -1) return C.RESULT_END_OF_INPUT
        fileOffset += read
        bytesRemaining -= read
        bytesTransferred(read)
        return read
    }

    override fun getUri(): Uri? = currentUri

    override fun close() {
        if (opened) {
            opened = false
            transferEnded()
        }
        closeQuietly()
        currentUri = null
    }

    private fun closeQuietly() {
        runCatching { file?.close() }
        file = null
        runCatching { share?.close() }
        share = null
        runCatching { session?.close() }
        session = null
        runCatching { connection?.close() }
        connection = null
    }
}

/**
 * Media3 [DataSource.Factory] routing `smb://` through [SmbDataSource], HTTP(S) through OkHttp
 * with the registry-backed Basic auth interceptor, and everything else through the default
 * Android data sources.
 */
@OptIn(UnstableApi::class)
class NoorDataSourceFactory(private val context: android.content.Context) : DataSource.Factory {
    private val okHttpClient by lazy { WebDavClient.createAuthenticatedClient() }
    private val defaultFactory by lazy { DefaultDataSource.Factory(context) }
    private val okHttpFactory by lazy { OkHttpDataSource.Factory(okHttpClient) }

    override fun createDataSource(): DataSource = RoutingDataSource(
        context = context,
        okHttpFactory = okHttpFactory,
        defaultFactory = defaultFactory
    )

    private class RoutingDataSource(
        private val context: android.content.Context,
        private val okHttpFactory: OkHttpDataSource.Factory,
        private val defaultFactory: DataSource.Factory
    ) : DataSource {
        private var delegate: DataSource? = null
        private val listeners = mutableListOf<TransferListener>()

        override fun addTransferListener(transferListener: TransferListener) {
            listeners += transferListener
            delegate?.addTransferListener(transferListener)
        }

        override fun open(dataSpec: DataSpec): Long {
            val scheme = dataSpec.uri.scheme?.lowercase()
            val target: DataSource = when (scheme) {
                "smb" -> SmbDataSource()
                "http", "https" -> okHttpFactory.createDataSource()
                else -> defaultFactory.createDataSource()
            }
            listeners.forEach { target.addTransferListener(it) }
            delegate = target
            return target.open(dataSpec)
        }

        override fun read(buffer: ByteArray, offset: Int, length: Int): Int =
            delegate?.read(buffer, offset, length) ?: C.RESULT_END_OF_INPUT

        override fun getUri(): Uri? = delegate?.uri

        override fun getResponseHeaders(): Map<String, List<String>> =
            delegate?.responseHeaders ?: emptyMap()

        override fun close() {
            runCatching { delegate?.close() }
            delegate = null
        }
    }
}
