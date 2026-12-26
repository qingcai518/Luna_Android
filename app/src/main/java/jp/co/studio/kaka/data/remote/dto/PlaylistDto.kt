package jp.co.studio.kaka.data.remote.dto

import kotlinx.serialization.Serializable

@Serializable
data class PlaylistDto(
    val id: Long,
    val name: String,
    val musicCount: Int = 0,
    val coverUrl: String? = null,
)

@Serializable
data class PlaylistRequestDto(val name: String)

@Serializable
data class PlaylistMusicRequestDto(val musicId: Long)
