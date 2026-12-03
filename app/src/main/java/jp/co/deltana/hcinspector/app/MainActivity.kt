package jp.co.deltana.hcinspector.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import jp.co.deltana.hcinspector.R
import jp.co.deltana.hcinspector.feature.catalog.CatalogScreen
import jp.co.deltana.hcinspector.feature.catalog.CatalogViewModel
import jp.co.deltana.hcinspector.feature.home.HomeScreen
import jp.co.deltana.hcinspector.feature.permissions.PermissionsScreen
import jp.co.deltana.hcinspector.feature.records.RecordListScreen
import jp.co.deltana.hcinspector.feature.records.RecordListViewModel
import jp.co.deltana.hcinspector.healthconnect.RecordTypes
import jp.co.deltana.hcinspector.ui.BackButton
import jp.co.deltana.hcinspector.ui.ErrorBanner
import jp.co.deltana.hcinspector.ui.theme.HealthConnectInspectorTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as InspectorApp).container
        setContent {
            HealthConnectInspectorTheme {
                InspectorNavHost(container)
            }
        }
    }
}

@Composable
fun InspectorNavHost(container: AppContainer) {
    val navController = rememberNavController()
    NavHost(navController = navController, startDestination = "home") {
        composable("home") {
            HomeScreen(
                statusStore = container.statusStore,
                onOpenPermissions = { navController.navigate("permissions") },
                onOpenCatalog = { navController.navigate("catalog") },
            )
        }
        composable("permissions") {
            PermissionsScreen(
                statusStore = container.statusStore,
                onBack = { navController.popBackStack() },
            )
        }
        composable("catalog") {
            CatalogScreen(
                onBack = { navController.popBackStack() },
                onOpenType = { type -> navController.navigate("records/${type.displayName}") },
                viewModel = viewModel { CatalogViewModel(container.healthConnect, container.probeCache) },
            )
        }
        composable("records/{type}") { entry ->
            val typeName = entry.arguments?.getString("type").orEmpty()
            val type = RecordTypes.find(typeName)
            if (type == null) {
                UnknownTypeScreen(typeName, onBack = { navController.popBackStack() })
                return@composable
            }
            RecordListScreen(
                onBack = { navController.popBackStack() },
                viewModel = viewModel(key = type.displayName) { RecordListViewModel(type, container.healthConnect) },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun UnknownTypeScreen(typeName: String, onBack: () -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(typeName, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { BackButton(onBack) },
            )
        },
    ) { innerPadding ->
        ErrorBanner(
            stringResource(R.string.records_unknown_type, typeName),
            modifier = Modifier.padding(innerPadding).padding(16.dp),
        )
    }
}
