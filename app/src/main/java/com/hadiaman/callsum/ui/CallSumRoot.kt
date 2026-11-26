package com.hadiaman.callsum.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.hadiaman.callsum.ui.calls.CallsScreen
import com.hadiaman.callsum.ui.detail.CallDetailScreen
import com.hadiaman.callsum.ui.navigation.CallRoute
import com.hadiaman.callsum.ui.navigation.CallsRoute
import com.hadiaman.callsum.ui.navigation.SettingsRoute
import com.hadiaman.callsum.ui.settings.SettingsScreen
import com.hadiaman.callsum.ui.theme.CallSumTheme
import kotlinx.coroutines.launch

@Composable
fun CallSumRoot(viewModel: MainViewModel) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    CallSumTheme(dynamicColor = settings.dynamicColor) {
        val navController = rememberNavController()
        val snackbarHostState = remember { SnackbarHostState() }
        val scope = rememberCoroutineScope()
        val resources = LocalResources.current

        LaunchedEffect(Unit) {
            viewModel.events.collect { event ->
                when (event) {
                    is MainEvent.ImportFinished -> scope.launch {
                        snackbarHostState.showSnackbar(resources.importMessage(event.results))
                    }
                    is MainEvent.OpenCall -> navController.navigate(CallRoute(event.callId)) { launchSingleTop = true }
                }
            }
        }
        RequestNotificationPermission()

        NavHost(navController = navController, startDestination = CallsRoute) {
            composable<CallsRoute> {
                CallsScreen(
                    snackbarHostState = snackbarHostState,
                    onOpenCall = { navController.navigate(CallRoute(it)) },
                    onOpenSettings = { navController.navigate(SettingsRoute) },
                    onImport = viewModel::import,
                )
            }
            composable<CallRoute> {
                CallDetailScreen(snackbarHostState = snackbarHostState, onBack = { navController.popBackStack() })
            }
            composable<SettingsRoute> {
                SettingsScreen(onBack = { navController.popBackStack() })
            }
        }
    }
}

/** Android 13+: ask once at launch so "summary ready" notifications can be shown. */
@Composable
private fun RequestNotificationPermission() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        if (!granted) launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
}
