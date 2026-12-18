package com.armanmaurya.archiv

import org.junit.rules.TestWatcher
import org.junit.runner.Description
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.core.module.Module

class KoinUiTestRule(
    private val moduleProvider: (() -> Module)? = null
) : TestWatcher() {

    override fun starting(description: Description) {
        stopKoin()
        moduleProvider?.let { provider ->
            startKoin {
                modules(provider())
            }
        }
    }

    override fun finished(description: Description) {
        stopKoin()
    }
}
