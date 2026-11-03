package io.github.tavantuan24.asalife

import android.app.Application
import io.github.tavantuan24.asalife.app.AppContainer
import io.github.tavantuan24.asalife.di.AndroidAppContainer

open class AsaLifeApplication : Application() {
    private var owned: AndroidAppContainer? = null

    val ownedContainer: AndroidAppContainer
        get() = owned ?: createContainer().also { owned = it }

    open val appContainer: AppContainer
        get() = ownedContainer.container

    protected open fun createContainer(): AndroidAppContainer = AndroidAppContainer(this)

    fun closeContainer() {
        owned?.close()
        owned = null
    }
}
