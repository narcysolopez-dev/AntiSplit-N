package com.AntiSplitN.vip

import android.app.Application

class AntiSplitApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        SignatureVerifier.enforce(this)
    }
}
