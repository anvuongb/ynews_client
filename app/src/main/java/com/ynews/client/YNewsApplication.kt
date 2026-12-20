package com.ynews.client

import android.app.Application
import com.ynews.client.di.AppContainer

class YNewsApplication : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
