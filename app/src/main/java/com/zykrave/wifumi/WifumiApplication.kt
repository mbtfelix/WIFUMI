package com.zykrave.wifumi

import android.app.Application

class WifumiApplication : Application() {
    lateinit var container: WifumiAppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = WifumiAppContainer(applicationContext)
    }
}
