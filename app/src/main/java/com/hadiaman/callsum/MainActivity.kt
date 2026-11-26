package com.hadiaman.callsum

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.hadiaman.callsum.notifications.Notifier
import com.hadiaman.callsum.ui.CallSumRoot
import com.hadiaman.callsum.ui.MainViewModel
import com.hadiaman.callsum.ui.sharedAudioUris
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) handleIntent(intent)
        setContent { CallSumRoot(viewModel) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    /** Shared/opened audio is imported; a tapped notification opens its call. */
    private fun handleIntent(intent: Intent) {
        viewModel.import(intent.sharedAudioUris())
        intent.getLongExtra(Notifier.EXTRA_CALL_ID, -1).takeIf { it >= 0 }?.let(viewModel::openCall)
    }
}
