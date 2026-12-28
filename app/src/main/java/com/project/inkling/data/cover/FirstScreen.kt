package com.project.inkling.data.cover

import android.app.Activity
import android.app.Application
import android.os.Bundle
import kotlinx.coroutines.CompletableDeferred

/** 앱이 켜진 뒤 첫 화면이 보일 때를 알려 준다. 화면보다 먼저 만들어야 놓치지 않는다. */
internal class FirstScreen(private val application: Application) :
    Application.ActivityLifecycleCallbacks {
    private val isStarted = CompletableDeferred<Unit>()

    init {
        application.registerActivityLifecycleCallbacks(this)
    }

    suspend fun await() = isStarted.await()

    override fun onActivityStarted(activity: Activity) {
        application.unregisterActivityLifecycleCallbacks(this)
        isStarted.complete(Unit)
    }

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit

    override fun onActivityResumed(activity: Activity) = Unit

    override fun onActivityPaused(activity: Activity) = Unit

    override fun onActivityStopped(activity: Activity) = Unit

    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit

    override fun onActivityDestroyed(activity: Activity) = Unit
}
