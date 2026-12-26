package jp.co.studio.kaka.ui.playlist

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import jp.co.studio.kaka.R
import jp.co.studio.kaka.domain.model.Playlist
import jp.co.studio.kaka.ui.components.SongCover

@Composable
internal fun PlaylistRow(playlist: Playlist, onClick: () -> Unit, trailing: (@Composable () -> Unit)? = null) {
    BaseRow(title = playlist.name, detail = songCount(playlist.musicCount), onClick = onClick, trailing = trailing) {
        if (playlist.coverUrl != null) {
            SongCover(model = playlist.coverUrl, contentDescription = null)
        } else {
            IconTile(Icons.AutoMirrored.Filled.QueueMusic)
        }
    }
}

/** 「我喜欢」「新建歌单」这类固定的行。 */
@Composable
internal fun PlaylistRow(icon: ImageVector, title: String, detail: String?, onClick: () -> Unit) {
    BaseRow(title = title, detail = detail, onClick = onClick, trailing = null) { IconTile(icon) }
}

@Composable
internal fun songCount(count: Int): String = stringResource(R.string.playlist_song_count, count)

@Composable
private fun BaseRow(
    title: String,
    detail: String?,
    onClick: () -> Unit,
    trailing: (@Composable () -> Unit)?,
    leading: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leading()
        Column(modifier = Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(
                text = title,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            )
            if (!detail.isNullOrEmpty()) {
                Text(text = detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        trailing?.invoke()
    }
}

@Composable
private fun IconTile(icon: ImageVector) {
    Box(
        modifier = Modifier
            .size(56.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
    }
}
