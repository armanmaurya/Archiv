package com.armanmaurya.archiv.domain.repository

import com.armanmaurya.archiv.domain.model.GithubRelease

interface UpdateRepository {
    suspend fun getLatestRelease(isNightly: Boolean = false): GithubRelease?
}
