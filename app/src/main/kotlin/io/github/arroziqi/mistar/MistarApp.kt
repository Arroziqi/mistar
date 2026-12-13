package io.github.arroziqi.mistar

import android.app.Application

class MistarApp : Application() {

    /** The app's object graph. Created once; see [AppContainer]. */
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
