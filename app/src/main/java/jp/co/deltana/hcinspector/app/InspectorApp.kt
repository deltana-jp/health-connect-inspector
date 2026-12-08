package jp.co.deltana.hcinspector.app

import android.app.Application
import jp.co.deltana.hcinspector.feature.catalog.ProbeSnapshot
import jp.co.deltana.hcinspector.healthconnect.AndroidHealthConnect
import jp.co.deltana.hcinspector.healthconnect.HealthConnect
import jp.co.deltana.hcinspector.healthconnect.HealthStatusStore
import jp.co.deltana.hcinspector.healthconnect.RecordType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow

class InspectorApp : Application() {
    val container: AppContainer by lazy { AppContainer(this) }
}

class AppContainer(application: Application) {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val healthConnect: HealthConnect = AndroidHealthConnect(application)

    /** Shared by Home and Permissions so both show the same SDK and grant state. */
    val statusStore = HealthStatusStore(healthConnect, appScope)

    /** Catalog probe results, kept here so they survive navigation. */
    val probeCache = MutableStateFlow<Map<RecordType, ProbeSnapshot>>(emptyMap())
}
