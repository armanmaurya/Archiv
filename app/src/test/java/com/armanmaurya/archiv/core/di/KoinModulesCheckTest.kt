package com.armanmaurya.archiv.core.di

import android.app.Application
import android.content.Context
import org.junit.Test
import org.koin.core.annotation.KoinExperimentalAPI
import org.koin.dsl.module
import org.koin.test.verify.verify

class KoinModulesCheckTest {

    @OptIn(KoinExperimentalAPI::class)
    @Test
    fun `verify koin module graph has no missing dependencies`() {
        val combined = module {
            includes(appModules)
        }
        combined.verify(
            extraTypes = listOf(
                Context::class,
                Application::class
            )
        )
    }
}
