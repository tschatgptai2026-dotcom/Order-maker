package com.tokyosat.ordermaker

import android.app.Application
import com.tokyosat.ordermaker.data.AppDatabase
import com.tokyosat.ordermaker.data.OrderRepository
import com.tokyosat.ordermaker.data.PrefsManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class OrderMakerApp : Application() {
    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    lateinit var database: AppDatabase
        private set
    lateinit var repository: OrderRepository
        private set
    lateinit var prefs: PrefsManager
        private set

    override fun onCreate() {
        super.onCreate()
        database = AppDatabase.getInstance(this)
        repository = OrderRepository(database)
        prefs = PrefsManager(this)
        applicationScope.launch {
            repository.seedOrUpgradeBuiltInItems(this@OrderMakerApp, prefs)
        }
    }
}
