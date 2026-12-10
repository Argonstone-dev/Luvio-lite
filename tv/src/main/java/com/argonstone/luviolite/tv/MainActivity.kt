package com.argonstone.luviolite.tv

import android.app.SearchManager
import android.content.Intent
import android.os.Bundle
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.lifecycle.viewmodel.compose.viewModel
import com.argonstone.luviolite.data.connect.Connect
import com.argonstone.luviolite.data.remote.PairedPhones
import com.argonstone.luviolite.data.remote.PrefsStorage
import com.argonstone.luviolite.data.remote.RemoteMessage
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {
    /** What was asked of the TV's voice search ("play … on Luvio-lite"), until Search picks it up. */
    private val voice = MutableStateFlow<String?>(null)
    private lateinit var remote: TvRemote
    private var remoteHook: ((RemoteMessage) -> Unit)? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        com.argonstone.luviolite.data.AppInUse.started.value = true
        super.onCreate(savedInstanceState)
        voice.value = spokenQuery(intent)
        // Paired phones find this TV and control it for as long as Luvio-lite is open here.
        remote = TvRemote(this, PairedPhones(PrefsStorage(this, "remote_phones")))
        remote.start()
        // Keys and text a phone sends through Connect, when it isn't on this TV's Wi-Fi.
        val hook: (RemoteMessage) -> Unit = { message -> remote.deliver(message) }
        remoteHook = hook
        Connect.remoteInput = hook
        setContent { TvTheme { TvRoot(viewModel(), voice, remote) } }
    }

    /** Leaving Luvio-lite for the TV's home or another app pauses the music, when asked to (#137). */
    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations && com.argonstone.luviolite.data.settings.AppSettings.playback.value.pauseWhenLeaving) {
            androidx.lifecycle.ViewModelProvider(this)[TvPlayer::class.java].pause()
        }
    }

    override fun onDestroy() {
        if (Connect.remoteInput === remoteHook) Connect.remoteInput = null
        remote.stop()
        super.onDestroy()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        spokenQuery(intent)?.let { voice.value = it }
    }

    private fun spokenQuery(intent: Intent?): String? =
        intent?.takeIf { it.action == MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH }
            ?.getStringExtra(SearchManager.QUERY)?.trim()?.takeIf { it.isNotEmpty() }
}
