package potok.media.andoid.network

import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.*
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.add

class ApiClient(var baseUrl: String) {
    var potokToken: String? = null
    var traktToken: String? = null
    var syncStrategy: String = "none"

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        prettyPrint = true
    }

    val client = HttpClient {
        install(ContentNegotiation) {
            json(json)
        }
        defaultRequest {
            potokToken?.let {
                header("Authorization", "Bearer $it")
            } ?: traktToken?.let {
                header("Authorization", "Bearer $it")
            }
            traktToken?.let {
                header("Trakt-Authorization", "Bearer $it")
            }
        }
    }

    suspend fun getHome(): HomeResponse {
        return client.get("${normalizeUrl(baseUrl)}/api/media/home?language=ru").body()
    }

    suspend fun getMediaRow(rowId: String, page: Int = 1): List<MediaCard> {
        return client.get("${normalizeUrl(baseUrl)}/api/media/row/$rowId?page=$page").body()
    }

    suspend fun search(query: String): List<MediaCard> {
        return client.get("${normalizeUrl(baseUrl)}/api/media/search?query=${encodeQuery(query)}").body()
    }

    suspend fun getDetail(mediaType: String, id: Int): MediaCard {
        return client.get("${normalizeUrl(baseUrl)}/api/media/detail/$mediaType/$id").body()
    }

    suspend fun getSeason(tvId: Int, seasonNumber: Int): TvSeason {
        return client.get("${normalizeUrl(baseUrl)}/api/media/tmdb/tv/$tvId/season/$seasonNumber").body()
    }

    suspend fun login(request: AuthRequest): AuthResponse {
        return client.post("${normalizeUrl(baseUrl)}/api/auth/login") {
            contentType(ContentType.Application.Json)
            setBody(request)
        }.body()
    }

    suspend fun register(request: AuthRequest): AuthResponse {
        return client.post("${normalizeUrl(baseUrl)}/api/auth/register") {
            contentType(ContentType.Application.Json)
            setBody(request)
        }.body()
    }

    suspend fun getMe(): PotokUser {
        return client.get("${normalizeUrl(baseUrl)}/api/auth/me").body()
    }

    suspend fun ping(): Boolean {
        return try {
            val response = client.get("${normalizeUrl(baseUrl)}/health")
            response.status.value in 200..299
        } catch (e: Exception) {
            false
        }
    }

    @Serializable
    private data class SyncStrategyRequest(val strategy: String)

    suspend fun updateSyncStrategy(strategy: String): PotokUser {
        return client.post("${normalizeUrl(baseUrl)}/api/auth/sync-strategy") {
            contentType(ContentType.Application.Json)
            setBody(SyncStrategyRequest(strategy))
        }.body()
    }

    suspend fun getTraktDeviceCode(): DeviceCodeResponse {
        return client.post("${normalizeUrl(baseUrl)}/api/trakt/oauth/device/code").body()
    }

    @Serializable
    private data class TraktTokenRequest(val code: String)

    @Serializable
    data class TraktTokenResponse(val access_token: String)

    suspend fun getTraktToken(deviceCode: String): TraktTokenResponse {
        val response = client.post("${normalizeUrl(baseUrl)}/api/trakt/oauth/device/token") {
            contentType(ContentType.Application.Json)
            setBody(TraktTokenRequest(deviceCode))
        }
        if (response.status.value == 400) {
            throw Exception("UNAUTHORIZED")
        }
        if (!response.status.isSuccess()) {
            throw Exception("Request failed: ${response.status}")
        }
        return response.body()
    }

    suspend fun traktLogout() {
        val response = client.post("${normalizeUrl(baseUrl)}/api/trakt/logout")
        if (!response.status.isSuccess()) {
            throw Exception("Logout failed")
        }
    }

    suspend fun fetchTraktProfile(): TraktProfile {
        return client.get("${normalizeUrl(baseUrl)}/api/library/profile").body()
    }

    suspend fun saveSyncProgress(
        tmdbId: String,
        mediaType: String,
        seasonNumber: Int? = null,
        episodeNumber: Int? = null,
        progressSeconds: Int = 100,
        durationSeconds: Int = 100
    ) {
        if (syncStrategy == "server") {
            client.post("${normalizeUrl(baseUrl)}/api/sync/history/progress") {
                contentType(ContentType.Application.Json)
                setBody(buildJsonObject {
                    put("tmdbId", tmdbId)
                    put("mediaType", mediaType)
                    if (seasonNumber != null) put("seasonNumber", seasonNumber)
                    if (episodeNumber != null) put("episodeNumber", episodeNumber)
                    put("progressSeconds", progressSeconds)
                    put("durationSeconds", durationSeconds)
                })
            }
        } else if (syncStrategy == "trakt") {
            client.post("${normalizeUrl(baseUrl)}/api/trakt/sync/history") {
                contentType(ContentType.Application.Json)
                setBody(buildJsonObject {
                    if (mediaType == "movie") {
                        put("movies", buildJsonArray {
                            add(buildJsonObject {
                                put("ids", buildJsonObject {
                                    put("tmdb", tmdbId.toIntOrNull() ?: 0)
                                })
                            })
                        })
                    } else if (mediaType == "tv" && seasonNumber != null && episodeNumber != null) {
                        put("shows", buildJsonArray {
                            add(buildJsonObject {
                                put("ids", buildJsonObject {
                                    put("tmdb", tmdbId.toIntOrNull() ?: 0)
                                })
                                put("seasons", buildJsonArray {
                                    add(buildJsonObject {
                                        put("number", seasonNumber)
                                        put("episodes", buildJsonArray {
                                            add(buildJsonObject {
                                                put("number", episodeNumber)
                                            })
                                        })
                                    })
                                })
                            })
                        })
                    }
                })
            }
        }
    }

    suspend fun removeSyncProgress(
        tmdbId: String,
        mediaType: String,
        seasonNumber: Int? = null,
        episodeNumber: Int? = null
    ) {
        if (syncStrategy == "server") {
            client.post("${normalizeUrl(baseUrl)}/api/sync/history/remove") {
                contentType(ContentType.Application.Json)
                setBody(buildJsonObject {
                    put("tmdbId", tmdbId)
                    put("mediaType", mediaType)
                    if (seasonNumber != null) put("seasonNumber", seasonNumber)
                    if (episodeNumber != null) put("episodeNumber", episodeNumber)
                })
            }
        } else if (syncStrategy == "trakt") {
            client.post("${normalizeUrl(baseUrl)}/api/trakt/sync/history/remove") {
                contentType(ContentType.Application.Json)
                setBody(buildJsonObject {
                    if (mediaType == "movie") {
                        put("movies", buildJsonArray {
                            add(buildJsonObject {
                                put("ids", buildJsonObject {
                                    put("tmdb", tmdbId.toIntOrNull() ?: 0)
                                })
                            })
                        })
                    } else if (mediaType == "tv" && seasonNumber != null && episodeNumber != null) {
                        put("shows", buildJsonArray {
                            add(buildJsonObject {
                                put("ids", buildJsonObject {
                                    put("tmdb", tmdbId.toIntOrNull() ?: 0)
                                })
                                put("seasons", buildJsonArray {
                                    add(buildJsonObject {
                                        put("number", seasonNumber)
                                        put("episodes", buildJsonArray {
                                            add(buildJsonObject {
                                                put("number", episodeNumber)
                                            })
                                        })
                                    })
                                })
                            })
                        })
                    }
                })
            }
        }
    }

    suspend fun addSyncFavorite(tmdbId: String, mediaType: String) {
        if (syncStrategy == "server") {
            client.post("${normalizeUrl(baseUrl)}/api/sync/favorites/add") {
                contentType(ContentType.Application.Json)
                setBody(buildJsonObject {
                    put("tmdbId", tmdbId)
                    put("mediaType", mediaType)
                })
            }
        } else if (syncStrategy == "trakt") {
            client.post("${normalizeUrl(baseUrl)}/api/trakt/sync/favorites") {
                contentType(ContentType.Application.Json)
                setBody(buildJsonObject {
                    if (mediaType == "movie") {
                        put("movies", buildJsonArray {
                            add(buildJsonObject {
                                put("ids", buildJsonObject {
                                    put("tmdb", tmdbId.toIntOrNull() ?: 0)
                                })
                            })
                        })
                    } else {
                        put("shows", buildJsonArray {
                            add(buildJsonObject {
                                put("ids", buildJsonObject {
                                    put("tmdb", tmdbId.toIntOrNull() ?: 0)
                                })
                            })
                        })
                    }
                })
            }
        }
    }

    suspend fun removeSyncFavorite(tmdbId: String, mediaType: String) {
        if (syncStrategy == "server") {
            client.post("${normalizeUrl(baseUrl)}/api/sync/favorites/remove") {
                contentType(ContentType.Application.Json)
                setBody(buildJsonObject {
                    put("tmdbId", tmdbId)
                    put("mediaType", mediaType)
                })
            }
        } else if (syncStrategy == "trakt") {
            client.post("${normalizeUrl(baseUrl)}/api/trakt/sync/favorites/remove") {
                contentType(ContentType.Application.Json)
                setBody(buildJsonObject {
                    if (mediaType == "movie") {
                        put("movies", buildJsonArray {
                            add(buildJsonObject {
                                put("ids", buildJsonObject {
                                    put("tmdb", tmdbId.toIntOrNull() ?: 0)
                                })
                            })
                        })
                    } else {
                        put("shows", buildJsonArray {
                            add(buildJsonObject {
                                put("ids", buildJsonObject {
                                    put("tmdb", tmdbId.toIntOrNull() ?: 0)
                                })
                            })
                        })
                    }
                })
            }
        }
    }

    suspend fun addSyncWatchlist(tmdbId: String, mediaType: String) {
        if (syncStrategy == "server") {
            client.post("${normalizeUrl(baseUrl)}/api/sync/watchlist/add") {
                contentType(ContentType.Application.Json)
                setBody(buildJsonObject {
                    put("tmdbId", tmdbId)
                    put("mediaType", mediaType)
                })
            }
        } else if (syncStrategy == "trakt") {
            client.post("${normalizeUrl(baseUrl)}/api/trakt/sync/watchlist") {
                contentType(ContentType.Application.Json)
                setBody(buildJsonObject {
                    if (mediaType == "movie") {
                        put("movies", buildJsonArray {
                            add(buildJsonObject {
                                put("ids", buildJsonObject {
                                    put("tmdb", tmdbId.toIntOrNull() ?: 0)
                                })
                            })
                        })
                    } else {
                        put("shows", buildJsonArray {
                            add(buildJsonObject {
                                put("ids", buildJsonObject {
                                    put("tmdb", tmdbId.toIntOrNull() ?: 0)
                                })
                            })
                        })
                    }
                })
            }
        }
    }

    suspend fun removeSyncWatchlist(tmdbId: String, mediaType: String) {
        if (syncStrategy == "server") {
            client.post("${normalizeUrl(baseUrl)}/api/sync/watchlist/remove") {
                contentType(ContentType.Application.Json)
                setBody(buildJsonObject {
                    put("tmdbId", tmdbId)
                    put("mediaType", mediaType)
                })
            }
        } else if (syncStrategy == "trakt") {
            client.post("${normalizeUrl(baseUrl)}/api/trakt/sync/watchlist/remove") {
                contentType(ContentType.Application.Json)
                setBody(buildJsonObject {
                    if (mediaType == "movie") {
                        put("movies", buildJsonArray {
                            add(buildJsonObject {
                                put("ids", buildJsonObject {
                                    put("tmdb", tmdbId.toIntOrNull() ?: 0)
                                })
                            })
                        })
                    } else {
                        put("shows", buildJsonArray {
                            add(buildJsonObject {
                                put("ids", buildJsonObject {
                                    put("tmdb", tmdbId.toIntOrNull() ?: 0)
                                })
                            })
                        })
                    }
                })
            }
        }
    }

    suspend fun fetchBatchDetails(items: List<BatchItem>): List<MediaCard> {
        if (items.isEmpty()) return emptyList()
        return client.post("${normalizeUrl(baseUrl)}/api/media/batch") {
            contentType(ContentType.Application.Json)
            setBody(BatchDetailsRequest(items))
        }.body()
    }

    suspend fun fetchLibraryCategory(category: String): List<MediaCard> {
        val mappedCategory = when (category) {
            "continue" -> "up-next"
            "schedule" -> "calendar"
            else -> category
        }
        if (mappedCategory.contains(".")) {
            return getMediaRow(mappedCategory)
        }
        if (syncStrategy == "trakt") {
            return client.get("${normalizeUrl(baseUrl)}/api/library/$mappedCategory").body()
        } else if (syncStrategy == "server") {
            val entries = when (mappedCategory) {
                "watchlist" -> {
                    client.get("${normalizeUrl(baseUrl)}/api/sync/watchlist").body<List<UserListEntry>>()
                }
                "favorites" -> {
                    client.get("${normalizeUrl(baseUrl)}/api/sync/favorites").body<List<UserListEntry>>()
                }
                "history", "up-next" -> {
                    val history = client.get("${normalizeUrl(baseUrl)}/api/sync/history").body<List<UserHistoryEntry>>()
                    history.map { h ->
                        UserListEntry(
                            tmdbId = h.tmdbId,
                            mediaType = if (h.mediaType == "episode") "tv" else h.mediaType
                        )
                    }
                }
                else -> emptyList()
            }
            
            val seen = mutableSetOf<String>()
            val unique = entries.filter { e ->
                val key = "${e.tmdbId}_${e.mediaType}"
                if (seen.contains(key)) false else {
                    seen.add(key)
                    true
                }
            }
            
            return fetchBatchDetails(unique.map { e ->
                BatchItem(
                    tmdbId = e.tmdbId.toIntOrNull() ?: 0,
                    mediaType = e.mediaType
                )
            })
        }
        return emptyList()
    }

    private fun normalizeUrl(url: String): String {
        val trimmed = url.trim().removeSuffix("/")
        if (trimmed == "http://api.potok.rip" || trimmed == "api.potok.rip") {
            return "https://api.potok.rip"
        }
        if (!trimmed.startsWith("http://") && !trimmed.startsWith("https://")) {
            return "http://$trimmed"
        }
        return trimmed
    }

    private fun encodeQuery(query: String): String {
        // Simple URL encoding helper for KMP
        return query.split(" ").joinToString("%20") { part ->
            part.map { char ->
                if (char.isLetterOrDigit() || char in "-_.*") {
                    char.toString()
                } else {
                    "%" + char.code.toString(16).uppercase()
                }
            }.joinToString("")
        }
    }
}
