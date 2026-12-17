package me.anasrizz.youz

import android.app.Application
import android.content.res.Configuration

class App : Application() {
    override fun onCreate() { super.onCreate(); Ui.load(this); Updates.cleanUp(this) }
    override fun onConfigurationChanged(config: Configuration) { super.onConfigurationChanged(config); Ui.load(this) }
}
