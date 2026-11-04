package io.github.tavantuan24.asalife

import android.app.Application
import io.github.tavantuan24.asalife.app.AppContainer
import io.github.tavantuan24.asalife.di.AndroidAppContainer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.launch

open class AsaLifeApplication : Application() {
    private var owned: AndroidAppContainer? = null
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val ownedContainer: AndroidAppContainer
        get() = owned ?: createContainer().also { owned = it }

    open val appContainer: AppContainer
        get() = ownedContainer.container

    protected open fun createContainer(): AndroidAppContainer = AndroidAppContainer(this)

    override fun onCreate() {
        super.onCreate()
        val container = appContainer
        val reschedule = container.rescheduleAlarms ?: return
        appScope.launch { runCatching { reschedule.invoke() } }
        appScope.launch {
            container.timeChanges.collect {
                runCatching { container.rescheduleAlarms?.invoke() }
            }
        }
    }

    fun closeContainer() {
        appScope.coroutineContext.cancelChildren()
        owned?.close()
        owned = null
    }
}
