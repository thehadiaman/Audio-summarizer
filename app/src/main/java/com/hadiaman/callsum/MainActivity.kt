package com.hadiaman.callsum

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.hadiaman.callsum.notifications.Notifier
import com.hadiaman.callsum.ui.MainEvent
import com.hadiaman.callsum.ui.MainViewModel
import com.hadiaman.callsum.ui.importMessage
import com.hadiaman.callsum.ui.sharedAudioUris
import com.hadiaman.callsum.ui.theme.CallSumTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) handleIntent(intent)
        setContent {
            CallSumTheme {
                val snackbar = remember { SnackbarHostState() }
                LaunchedEffect(Unit) {
                    viewModel.events.collect { event ->
                        if (event is MainEvent.ImportFinished) snackbar.showSnackbar(resources.importMessage(event.results))
                    }
                }
                Scaffold(modifier = Modifier.fillMaxSize(), snackbarHost = { SnackbarHost(snackbar) }) { padding ->
                    Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                        Text("CallSum", style = MaterialTheme.typography.headlineSmall)
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent) {
        viewModel.import(intent.sharedAudioUris())
        intent.getLongExtra(Notifier.EXTRA_CALL_ID, -1).takeIf { it >= 0 }?.let(viewModel::openCall)
    }
}
