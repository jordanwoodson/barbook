package com.barbook.app

import android.app.Application

class BarbookApp : Application() {
    lateinit var container: BarbookContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = BarbookContainer(this)
    }
}
