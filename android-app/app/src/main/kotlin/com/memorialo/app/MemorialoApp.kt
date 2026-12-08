package com.memorialo.app

import android.app.Application
import com.memorialo.app.core.database.MemorialoDatabase
import com.memorialo.app.core.datastore.KeystoreEncryptedTokenStore
import com.memorialo.app.core.i18n.AndroidLocaleApplier
import com.memorialo.app.core.network.MemorialoApiClient
import com.memorialo.app.core.sync.HabitRepository
import com.memorialo.app.core.time.AndroidTimeProvider
import com.memorialo.app.feature.monetization.AdMobRewardedManager
import com.memorialo.app.feature.monetization.PlayBillingManager
import com.memorialo.app.feature.notifications.HabitRecoveryScheduler
import com.memorialo.app.feature.notifications.HabitReminderScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AppContainer(app: Application) {
    val timeProvider = AndroidTimeProvider()
    val database = MemorialoDatabase.getInstance(app)
    val tokenStore = KeystoreEncryptedTokenStore(app)
    val localeApplier = AndroidLocaleApplier(app)

    val apiClient = MemorialoApiClient(
        tokenStore = tokenStore,
        localeProvider = {
            database.appStateDao().getState()?.preferredLocale ?: "en"
        },
        deviceIdProvider = {
            database.appStateDao().getState()?.localDeviceId ?: "unknown-device"
        },
    )

    val repository = HabitRepository(
        context = app,
        db = database,
        apiClient = apiClient,
        timeProvider = timeProvider,
        localeApplier = localeApplier,
    )

    val adMobManager = AdMobRewardedManager(app)
    val billingManager = PlayBillingManager(app) { basePlanId, purchaseToken ->
        repository.activateProSubscription(basePlanId, purchaseToken)
    }
}

class MemorialoApp : Application() {
    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        HabitReminderScheduler.ensureChannel(this)
        HabitRecoveryScheduler.ensureScheduled(this)
        container = AppContainer(this)
        container.localeApplier.applySavedLocaleIfPresent()
        appScope.launch {
            val state = container.repository.ensureAppState()
            if (state.localeConfirmedOnRegister) {
                kotlinx.coroutines.withContext(Dispatchers.Main) {
                    container.localeApplier.apply(state.preferredLocale)
                }
            }
        }
        container.adMobManager.initializeAndPreload()
        if (BuildConfig.PRO_PLANS_ENABLED) {
            container.billingManager.connectAndQuery()
        }
    }
}
