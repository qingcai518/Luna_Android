package jp.co.studio.kaka.domain.model

/** 一条最近播放记录。只有显示要用的内容，不含会过期的签名地址，所以不能直接拿来播放。 */
data class RecentTrack(
    val id: Long,
    val title: String,
    val artistName: String?,
)
