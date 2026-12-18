package com.armanmaurya.archiv.data.repository

import com.armanmaurya.archiv.core.coroutines.DispatcherProvider
import com.armanmaurya.archiv.domain.model.GithubRelease
import com.armanmaurya.archiv.domain.repository.UpdateRepository
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.net.HttpURLConnection
import java.net.URL

class GithubUpdateRepository(
    private val dispatchers: DispatcherProvider,
    private val json: Json
) : UpdateRepository {

    override suspend fun getLatestRelease(isNightly: Boolean): GithubRelease? =
        withContext(dispatchers.io) {
            val endpoint = if (isNightly) {
                "https://api.github.com/repos/armanmaurya/Archiv/releases"
            } else {
                "https://api.github.com/repos/armanmaurya/Archiv/releases/latest"
            }
            var connection: HttpURLConnection? = null
            try {
                connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = TIMEOUT_MS
                    readTimeout = TIMEOUT_MS
                    setRequestProperty("Accept", "application/vnd.github.v3+json")
                    setRequestProperty("User-Agent", "Archiv-Android")
                }
                if (connection.responseCode !in 200..299) {
                    return@withContext null
                }
                val bodyString = connection.inputStream.bufferedReader().use { it.readText() }
                if (isNightly) {
                    val releases = json.decodeFromString<List<GithubRelease>>(bodyString)
                    releases.firstOrNull {
                        it.prerelease || it.tag_name.contains("nightly", ignoreCase = true)
                    }
                } else {
                    json.decodeFromString<GithubRelease>(bodyString)
                }
            } catch (_: Exception) {
                null
            } finally {
                connection?.disconnect()
            }
        }

    private companion object {
        const val TIMEOUT_MS = 10_000
    }
}
