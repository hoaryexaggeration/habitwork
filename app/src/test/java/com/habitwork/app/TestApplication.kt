package com.habitwork.app

import android.app.Application

/**
 * Test-only Application for Robolectric tests that need a Context and Room
 * but do not need WorkManager scheduling or the production database.
 */
class TestApplication : Application()
