package jp.co.studio.kaka.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.size.Scale
import coil3.toBitmap
import dagger.hilt.android.qualifiers.ApplicationContext
import jp.co.studio.kaka.data.local.db.dao.DownloadedMusicDao
import jp.co.studio.kaka.domain.model.Music
import jp.co.studio.kaka.player.TrackCoverCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/** 小组件用的封面小图，按歌曲 id 存在应用私有目录。 */
@Singleton
class WidgetCoverStore @Inject constructor(
    @ApplicationContext private val context: Context,
    private val downloadedMusicDao: DownloadedMusicDao,
) : TrackCoverCache {
    private val loading: MutableSet<Long> = ConcurrentHashMap.newKeySet()

    /** 每存好一张封面加一，通知小组件重画。 */
    private val _revision = MutableStateFlow(0)
    val revision: StateFlow<Int> = _revision.asStateFlow()

    private val dir: File get() = File(context.filesDir, "widget_covers")
    private fun fileOf(id: Long) = File(dir, "$id.jpg")

    override suspend fun ensureCover(music: Music): Unit = withContext(Dispatchers.IO) {
        if (fileOf(music.id).exists() || !loading.add(music.id)) return@withContext
        try {
            // 下载过的歌优先用本地封面，和 QueueBuilder 一致
            val source: Any = downloadedMusicDao.getById(music.id)?.localCoverPath?.let(::File)?.takeIf { it.exists() }
                ?: music.coverUrl?.takeIf { it.isNotBlank() }
                ?: return@withContext
            val request = ImageRequest.Builder(context)
                .data(source)
                .size(SIZE_PX)
                .scale(Scale.FILL)
                .allowHardware(false)
                .build()
            val result = SingletonImageLoader.get(context).execute(request)
            // 失败就先显示占位图，下次播放 / 暂停这首歌时会再试
            val bitmap = (result as? SuccessResult)?.image?.toBitmap() ?: return@withContext
            if (save(music.id, bitmap)) _revision.update { it + 1 }
        } finally {
            loading.remove(music.id)
        }
    }

    private fun save(id: Long, bitmap: Bitmap): Boolean = runCatching {
        dir.mkdirs()
        // 先写临时文件再改名，避免读到写了一半的图
        val temp = File(dir, "$id.tmp")
        temp.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        temp.renameTo(fileOf(id))
    }.getOrDefault(false)

    fun load(id: Long): Bitmap? = fileOf(id).takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.path) }

    /** 删掉不在记录里的封面；登出后记录为空，会全部删掉。 */
    fun retainOnly(ids: Set<Long>) {
        dir.listFiles().orEmpty()
            .filter { it.extension == "jpg" && it.nameWithoutExtension.toLongOrNull() !in ids }
            .forEach { it.delete() }
    }

    private companion object {
        const val SIZE_PX = 240
    }
}
