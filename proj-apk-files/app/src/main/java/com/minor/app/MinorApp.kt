package com.minor.app

import android.app.Application
import com.minor.app.di.AppContainer
import com.minor.app.filter.RuleStore

class MinorApp : Application() {
    override fun onCreate() {
        super.onCreate()
        AppContainer.init(this)
        RuleStore.warmup(this)
    }
}
