package com.merkost.metronome

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.media.AudioManager
import android.os.Bundle
import android.os.IBinder
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.view.WindowCompat
import androidx.lifecycle.lifecycleScope
import com.merkost.metronome.model.AppDatastore
import com.merkost.metronome.navigation.AppNavigation
import com.merkost.metronome.platform.SystemBarAppearance
import com.merkost.metronome.ui.theme.MetronomeTheme
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import org.koin.android.ext.android.get
import org.kimplify.cedar.logging.Cedar

class MainActivity : ComponentActivity() {

    private val appDatastore: AppDatastore = get()

    private val shouldWorkInBackground = appDatastore.backgroundPlay
        .stateIn(lifecycleScope, SharingStarted.Eagerly, false)

    private var isServiceBound: Boolean = false
    var metronomeService: MetronomeService? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        volumeControlStream = AudioManager.STREAM_MUSIC
        bindMetronomeService()

        enableEdgeToEdge()

        setContent {
            MetronomeTheme {
                SystemBarAppearance(window)
                AppNavigation()
            }
        }
    }

    private fun bindMetronomeService() {
        isServiceBound = bindService(
            Intent(this, MetronomeService::class.java),
            serviceConnection,
            Context.BIND_AUTO_CREATE
        )
    }

    private val serviceConnection: ServiceConnection = object : ServiceConnection {
        override fun onServiceConnected(className: ComponentName, service: IBinder) {
            metronomeService = (service as MetronomeService.MetronomeBinder).getService()
            Cedar.tag("BOUND_SERVICE").d(metronomeService.toString())
        }

        override fun onServiceDisconnected(className: ComponentName) {
            metronomeService = null
        }
    }

    override fun onStop() {
        metronomeService?.onAppHidden(shouldWorkInBackground.value, isChangingConfigurations)
        super.onStop()
    }

    override fun onDestroy() {
        if (isServiceBound) unbindService(serviceConnection)
        isServiceBound = false
        metronomeService = null
        super.onDestroy()
    }
}
