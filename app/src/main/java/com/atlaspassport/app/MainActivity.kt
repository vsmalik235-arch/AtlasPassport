package com.atlaspassport.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.lifecycleScope
import com.atlaspassport.app.core.connectivity.NetworkMonitor
import com.atlaspassport.app.core.ui.theme.AtlasPassportTheme
import com.atlaspassport.app.ui.navigation.AtlasNavHost
import com.atlaspassport.app.workers.WorkScheduler
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var networkMonitor: NetworkMonitor

    @Inject
    lateinit var workScheduler: WorkScheduler

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Automatically drain offline-queued place syncs whenever connectivity returns
        lifecycleScope.launch {
            networkMonitor.isOnline
                .filter { it }
                .collect {
                    workScheduler.enqueuePendingSync()
                }
        }

        setContent {
            AtlasPassportTheme {
                AtlasNavHost()
            }
        }
    }
}
