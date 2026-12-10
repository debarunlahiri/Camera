package com.lambrk.camera

import android.app.Application
import com.lambrk.camera.crash.CrashHandler
import com.lambrk.camera.data.AppSettings
import com.lambrk.camera.data.InspectionResults

class CameraApp : Application() {
    override fun onCreate() {
        super.onCreate()
        CrashHandler.install(this)
        AppSettings.init(this)
        InspectionResults.init(this)
    }
}
