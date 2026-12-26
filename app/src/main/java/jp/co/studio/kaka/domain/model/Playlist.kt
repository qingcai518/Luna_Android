package jp.co.studio.kaka.domain.model

/** 用户自建歌单。 */
data class Playlist(
    val id: Long,
    val name: String,
    val musicCount: Int,
    /** 歌单里第一首有封面的歌的封面（1 小时有效的签名地址）；空歌单为 null。 */
    val coverUrl: String?,
) {
    companion object {
        const val MAX_NAME_LENGTH = 50

        /** 去掉首尾空白并限制长度；空名字返回 null。后端按 UTF-16 长度校验，截断时不能把一个表情切成两半。 */
        fun normalizedName(raw: String): String? {
            val name = raw.trim()
            if (name.length <= MAX_NAME_LENGTH) return name.ifEmpty { null }
            val end = if (name[MAX_NAME_LENGTH - 1].isHighSurrogate()) MAX_NAME_LENGTH - 1 else MAX_NAME_LENGTH
            return name.substring(0, end).trimEnd()
        }
    }
}
