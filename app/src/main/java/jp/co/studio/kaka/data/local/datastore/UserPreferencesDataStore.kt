package jp.co.studio.kaka.data.local.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import jp.co.studio.kaka.domain.model.AppThemeId
import jp.co.studio.kaka.domain.model.RecentTrack
import jp.co.studio.kaka.domain.model.ThemeMode
import jp.co.studio.kaka.domain.model.User
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class UserPreferencesDataStore @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) {
    private object Keys {
        val USER_ID = longPreferencesKey("user_id")
        val USERNAME = stringPreferencesKey("username")
        val EMAIL = stringPreferencesKey("email")
        val AVATAR_URL = stringPreferencesKey("avatar_url")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val THEME_ID = stringPreferencesKey("theme_id")
        val RECENT_TRACKS = stringPreferencesKey("recent_tracks")
    }

    /** 最近播放的存储格式。这个文件不加密：不要加 token、带签名的音频 / 封面地址。 */
    @Serializable
    private data class StoredTrack(val id: Long, val title: String, val artist: String? = null)

    private val safePreferences: Flow<Preferences> = dataStore.data.catch { e ->
        if (e is IOException) emit(emptyPreferences()) else throw e
    }

    val currentUser: Flow<User?> = safePreferences.map { prefs ->
        val userId = prefs[Keys.USER_ID] ?: return@map null
        val username = prefs[Keys.USERNAME] ?: return@map null
        val email = prefs[Keys.EMAIL] ?: return@map null
        User(userId, username, email, prefs[Keys.AVATAR_URL])
    }

    val themeMode: Flow<ThemeMode> = safePreferences.map { prefs ->
        prefs[Keys.THEME_MODE]?.let { raw ->
            runCatching { ThemeMode.valueOf(raw) }.getOrNull()
        } ?: ThemeMode.SYSTEM
    }

    /** 用户选的主题；读不出来（没选过、或以后删掉了某个主题）就用默认的「夜空」。 */
    val themeId: Flow<AppThemeId> = safePreferences.map { prefs ->
        prefs[Keys.THEME_ID]?.let { raw ->
            runCatching { AppThemeId.valueOf(raw) }.getOrNull()
        } ?: AppThemeId.NIGHT
    }

    /** 最近播放，最新的在前。跟着账号走，[clearUser] 时一起清掉。 */
    val recentTracks: Flow<List<RecentTrack>> = safePreferences.map { prefs -> prefs.readRecentTracks() }

    /**
     * 把 [track] 放到最前面，同一首只留一条，最多 [limit] 条。
     * 已登出时不写：登出时播放器还会冒出几次状态变化，不能把刚清掉的记录又写回来。
     */
    suspend fun addRecentTrack(track: RecentTrack, limit: Int) {
        dataStore.edit { prefs ->
            if (prefs[Keys.USER_ID] == null) return@edit
            val updated = (listOf(track) + prefs.readRecentTracks().filter { it.id != track.id }).take(limit)
            prefs[Keys.RECENT_TRACKS] = json.encodeToString(updated.map { StoredTrack(it.id, it.title, it.artistName) })
        }
    }

    private fun Preferences.readRecentTracks(): List<RecentTrack> = this[Keys.RECENT_TRACKS]?.let { raw ->
        runCatching { json.decodeFromString<List<StoredTrack>>(raw) }.getOrNull()
    }.orEmpty().map { RecentTrack(it.id, it.title, it.artist) }

    suspend fun saveUser(user: User) {
        dataStore.edit { prefs ->
            prefs[Keys.USER_ID] = user.userId
            prefs[Keys.USERNAME] = user.username
            prefs[Keys.EMAIL] = user.email
            user.avatarUrl?.let { prefs[Keys.AVATAR_URL] = it }
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { prefs -> prefs[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setThemeId(id: AppThemeId) {
        dataStore.edit { prefs -> prefs[Keys.THEME_ID] = id.name }
    }

    suspend fun clearUser() {
        dataStore.edit { prefs ->
            prefs.remove(Keys.USER_ID)
            prefs.remove(Keys.USERNAME)
            prefs.remove(Keys.EMAIL)
            prefs.remove(Keys.AVATAR_URL)
            prefs.remove(Keys.RECENT_TRACKS)
        }
    }

    private companion object {
        val json = Json { ignoreUnknownKeys = true }
    }
}
