package jp.co.studio.kaka.data.repository

import jp.co.studio.kaka.data.remote.api.ContentApiService
import jp.co.studio.kaka.data.remote.converter.SerializationConverterFactory
import jp.co.studio.kaka.domain.model.Playlist
import jp.co.studio.kaka.util.ApiResult
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit

/** 用真实的 Retrofit + MockWebServer 核对歌单 / 收藏接口的路径、方法、请求体和响应解析。 */
class PlaylistRepositoriesTest {
    private val server = MockWebServer()
    private val json = Json { ignoreUnknownKeys = true; explicitNulls = false; coerceInputValues = true }
    private lateinit var playlists: PlaylistRepositoryImpl
    private lateinit var favorites: FavoriteRepositoryImpl

    @Before
    fun setUp() {
        server.start()
        val api = Retrofit.Builder()
            .baseUrl(server.url("/api/"))
            .addConverterFactory(SerializationConverterFactory.create(json, "application/json".toMediaType()))
            .build()
            .create(ContentApiService::class.java)
        playlists = PlaylistRepositoryImpl(api, json)
        favorites = FavoriteRepositoryImpl(api, json)
    }

    @After
    fun tearDown() = server.shutdown()

    private fun <T> call(data: String, request: String, body: String = "", action: suspend () -> ApiResult<T>): ApiResult<T> {
        server.enqueue(MockResponse().setBody("""{"code":"000000","message":"ok","data":$data}"""))
        val result = runBlocking { action() }
        val recorded = server.takeRequest()
        assertEquals(request, "${recorded.method} ${recorded.path}")
        assertEquals(body, recorded.body.readUtf8())
        return result
    }

    @Test
    fun `playlist endpoints`() {
        val dto = """{"id":3,"name":"跑步","musicCount":2,"coverUrl":null}"""
        val playlist = Playlist(3L, "跑步", 2, null)
        assertEquals(ApiResult.Success(listOf(playlist)), call("[$dto]", "GET /api/playlists") { playlists.getPlaylists() })
        assertEquals(ApiResult.Success(playlist), call(dto, "POST /api/playlists", """{"name":"跑步"}""") { playlists.create("跑步") })
        assertEquals(ApiResult.Success(playlist), call(dto, "PUT /api/playlists/3", """{"name":"跑步"}""") { playlists.rename(3, "跑步") })
        assertEquals(ApiResult.Success(Unit), call("null", "DELETE /api/playlists/3") { playlists.delete(3) })
        assertEquals(ApiResult.Success(false), call("false", "POST /api/playlists/3/musics", """{"musicId":9}""") { playlists.addMusic(3, 9) })
        assertEquals(ApiResult.Success(Unit), call("null", "DELETE /api/playlists/3/musics/9") { playlists.removeMusic(3, 9) })
        val musics = call("""{"musics":[{"id":9,"title":"t","audioUrl":"u","coverUrl":null}]}""", "GET /api/playlists/3/musics") { playlists.getMusics(3) }
        assertEquals(listOf(9L), (musics as ApiResult.Success).data.map { it.id })
    }

    @Test
    fun `favorite endpoints`() {
        assertEquals(ApiResult.Success(listOf(1L, 2L)), call("[1,2]", "GET /api/favorites/ids") { favorites.getIds() })
        assertEquals(ApiResult.Success(Unit), call("null", "PUT /api/favorites/9") { favorites.setFavorite(9, true) })
        assertEquals(ApiResult.Success(Unit), call("null", "DELETE /api/favorites/9") { favorites.setFavorite(9, false) })
        assertEquals(ApiResult.Success(emptyList<Any>()), call("""{"musics":[]}""", "GET /api/favorites") { favorites.getMusics() })
    }
}
