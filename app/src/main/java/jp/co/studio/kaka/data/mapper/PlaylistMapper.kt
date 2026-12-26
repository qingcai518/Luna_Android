package jp.co.studio.kaka.data.mapper

import jp.co.studio.kaka.data.remote.dto.PlaylistDto
import jp.co.studio.kaka.domain.model.Playlist

fun PlaylistDto.toDomain(): Playlist = Playlist(id = id, name = name, musicCount = musicCount, coverUrl = coverUrl)
