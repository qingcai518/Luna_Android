package jp.co.studio.kaka.ui.navigation

import java.net.URLEncoder

object AuthRoutes {
    const val LOGIN = "auth/login"
    const val REGISTER = "auth/register"
}

object MainRoutes {
    const val HOME = "main/home"
    const val SEARCH = "main/search"
    const val DOWNLOADED = "main/downloaded"
    const val RECOMMEND = "main/recommend"
    const val PROFILE = "main/profile"
    const val SETTINGS = "main/settings"

    const val PLAYLISTS = "main/playlists"

    /** idType 是 MusicListViewModel 里的 artist / category / playlist / favorites；favorites 不看 id，传 0。 */
    const val MUSIC_LIST = "main/musicList/{idType}/{id}/{name}"

    /**
     * 名字编码两次：Navigation 取参数时自己会解一次，MusicListViewModel 再解一次。
     * 只编码一次的话，用户起的歌单名里有 `%` 会崩溃，`+` 会变成空格。
     */
    fun musicList(idType: String, id: Long, name: String): String {
        val encoded = URLEncoder.encode(URLEncoder.encode(name, "UTF-8"), "UTF-8")
        return "main/musicList/$idType/$id/$encoded"
    }
}
