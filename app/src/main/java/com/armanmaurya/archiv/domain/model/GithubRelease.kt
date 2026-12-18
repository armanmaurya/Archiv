package com.armanmaurya.archiv.domain.model

import androidx.annotation.Keep
import kotlinx.serialization.Serializable

@Keep
@Serializable
data class GithubRelease(
    val name: String? = null,
    val tag_name: String = "",
    val html_url: String = "",
    val body: String = "",
    val prerelease: Boolean = false
)
