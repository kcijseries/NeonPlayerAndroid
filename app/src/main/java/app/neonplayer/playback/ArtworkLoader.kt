package app.neonplayer.playback

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.provider.MediaStore
import android.util.Size
import androidx.media3.common.util.BitmapLoader
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSourceBitmapLoader
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import java.util.concurrent.Callable
import java.util.concurrent.Executors

/** Notification / lock-screen artwork: embedded cover of a MediaStore audio item via loadThumbnail(). */
@UnstableApi
class ArtworkLoader(private val ctx: Context) : BitmapLoader {
    private val exec = MoreExecutors.listeningDecorator(Executors.newFixedThreadPool(2))
    private val fallback = DataSourceBitmapLoader(ctx)

    override fun supportsMimeType(mimeType: String): Boolean = fallback.supportsMimeType(mimeType)

    override fun decodeBitmap(data: ByteArray): ListenableFuture<Bitmap> = fallback.decodeBitmap(data)

    override fun loadBitmap(uri: Uri): ListenableFuture<Bitmap> {
        if (uri.scheme == "content" && uri.authority == MediaStore.AUTHORITY) {
            return exec.submit(Callable { ctx.contentResolver.loadThumbnail(uri, Size(512, 512), null) })
        }
        return fallback.loadBitmap(uri)
    }
}
