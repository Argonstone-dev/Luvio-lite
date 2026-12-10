package com.argonstone.luviolite.data

import android.app.Application
import com.argonstone.luviolite.data.account.AccountStore
import com.argonstone.luviolite.data.autoeq.AutoEq
import com.argonstone.luviolite.data.covers.AlbumCovers
import com.argonstone.luviolite.data.download.Downloads
import com.argonstone.luviolite.data.history.History
import com.argonstone.luviolite.data.innertube.InnerTubeXResolver
import com.argonstone.luviolite.data.innertube.UpgradedTracks
import com.argonstone.luviolite.data.lastfm.LastFm
import com.argonstone.luviolite.data.library.LibraryStore
import com.argonstone.luviolite.data.listenbrainz.ListenBrainz
import com.argonstone.luviolite.data.settings.AppSettings
import com.argonstone.luviolite.data.subsonic.Subsonic
import com.argonstone.luviolite.playback.QueueStore

/** Starts the shared services, in the order they depend on each other. */
object Core {
    /**
     * [phone] is false on the watch, which leaves out what only the phone
     * and TV app does: new-release alerts, update checks and usage counts.
     */
    @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
    fun init(app: Application, phone: Boolean = true, form: String = if (phone) "phone" else "tv") {
        // Media3's warnings and errors (a failed load, a decoder that won't
        // start) into the app's own log as well as logcat, for "Copy log".
        androidx.media3.common.util.Log.setLogger(object : androidx.media3.common.util.Log.Logger {
            private val system = androidx.media3.common.util.Log.Logger.DEFAULT
            override fun d(tag: String, message: String, throwable: Throwable?) = system.d(tag, message, throwable)
            override fun i(tag: String, message: String, throwable: Throwable?) = system.i(tag, message, throwable)
            override fun w(tag: String, message: String, throwable: Throwable?) {
                AppLog.add('W', tag, message, throwable)
                system.w(tag, message, throwable)
            }
            override fun e(tag: String, message: String, throwable: Throwable?) {
                AppLog.add('E', tag, message, throwable)
                system.e(tag, message, throwable)
            }
        })
        AppSettings.init(app)
        DataPolicy.init(app)
        com.argonstone.luviolite.data.lyrics.LyricsTranslator.init(app)
        com.argonstone.luviolite.data.config.RemoteConfig.init(app)
        com.argonstone.luviolite.data.addons.AddonStore.init(app)
        com.argonstone.luviolite.data.addons.AddonOutput.init(app)
        com.argonstone.luviolite.data.addons.AddonStore.onChanged = com.argonstone.luviolite.data.lossless.ExternalStreams::retryLookups
        History.init(app)
        com.argonstone.luviolite.data.history.ListenedCollections.init(app)
        com.argonstone.luviolite.data.covers.ArtistPhotos.init(app)
        com.argonstone.luviolite.data.metadata.ArtistGenres.init(app)
        com.argonstone.luviolite.data.history.MixSnapshots.init(app)
        com.argonstone.luviolite.data.reco.HomeEngagement.init(app)
        LoudnessStore.init(app)
        UpgradedTracks.init(app)
        QueueStore.init(app)
        com.argonstone.luviolite.data.together.Together.init(app)
        com.argonstone.luviolite.data.connect.Connect.init(app, form)
        LastFm.init(app)
        Subsonic.init(app)
        // Only where the app set a Telegram client (the phone); a no-op elsewhere.
        com.argonstone.luviolite.data.telegram.Telegram.init(app)
        ListenBrainz.init(app)
        com.argonstone.luviolite.data.discord.DiscordRpc.init(app)
        com.argonstone.luviolite.data.config.HomeDismissals.init(app)
        com.argonstone.luviolite.data.reco.TasteModel.init(app)
        com.argonstone.luviolite.data.reco.ListeningHabits.init(app)
        com.argonstone.luviolite.data.reco.SongTraitStore.init(app)
        com.argonstone.luviolite.data.reco.PlaylistListens.init(app)
        com.argonstone.luviolite.data.audiobooks.Audiobooks.init(app)
        com.argonstone.luviolite.data.radio.Radio.init(app)
        if (phone) {
            com.argonstone.luviolite.data.addons.AddonRefreshWorker.schedule(app)
            com.argonstone.luviolite.data.releases.NewReleases.init(app)
            com.argonstone.luviolite.data.UpdateCheck.init(app)
            com.argonstone.luviolite.data.UpdateLock.init(app)
            com.argonstone.luviolite.data.UpdateCheck.schedule(app)
            com.argonstone.luviolite.data.Usage.init(app)
        }
        // Spotify sign-in is gone; drop any tokens an earlier version kept.
        app.deleteSharedPreferences("spotify")
        // The waveform seek bar is gone; drop the waveforms an earlier version saved.
        java.io.File(app.filesDir, "waveforms").takeIf { it.exists() }?.let { dir -> Thread { dir.deleteRecursively() }.start() }
        com.argonstone.luviolite.data.podcasts.Podcasts.init(app)
        com.argonstone.luviolite.data.library.ResumePoints.init(app)
        com.argonstone.luviolite.data.innertube.VideoAvailability.init(app)
        AlbumCovers.init(app)
        com.argonstone.luviolite.data.spotify.SpotifyWebPlayer.init(app)
        com.argonstone.luviolite.data.spotify.SpotifySync.init(app)
        AutoEq.init(app)
        // Not on a watch: nothing there reads the kept covers, and at every start it went through the
        // whole library's (a hash and a file each) and fetched the missing ones at full size.
        if (form != "watch") com.argonstone.luviolite.data.library.LibraryArtwork.init(app)
        LibraryStore.init(app)
        Downloads.init(app)
        com.argonstone.luviolite.data.lyrics.LyricsDisk.init(app)
        com.argonstone.luviolite.data.lossless.SaavnMatches.init(app)
        com.argonstone.luviolite.playback.PreloadPlanner.init(app)
        if (phone) com.argonstone.luviolite.data.download.SmartDownloads.init(app)
        com.argonstone.luviolite.data.download.DownloadedLists.init(app)
        AccountStore.init(app, KeystoreSealer("luviolite.account.session"))
        com.argonstone.luviolite.data.library.LibraryCache.init(app)
        // After library and account: it sends playlist changes still waiting, when signed in.
        com.argonstone.luviolite.data.library.PlaylistSync.init(app)
        // On a watch a little after it opens: the whole liked list, page by page, took the CPU from its first screens.
        com.argonstone.luviolite.data.library.LikedSync.init(startAfterMs = if (form == "watch") 20_000 else 0)
        // After the account and the followed artists: it keeps them in step with YouTube Music's subscriptions.
        if (phone) com.argonstone.luviolite.data.releases.ArtistSync.init(app)
        InnerTubeXResolver.init(app)
    }

    /**
     * Saves at once what's still waiting for its save (each store waits a moment
     * after a change, so a run of changes is written once): the app is leaving
     * the screen or the player is closing, and the process may go any moment.
     */
    fun flush() {
        LibraryStore.flush()
        History.flush()
        com.argonstone.luviolite.data.history.ListenedCollections.flush()
        Downloads.flush()
        com.argonstone.luviolite.data.telegram.Telegram.flush()
        com.argonstone.luviolite.data.settings.AppSettings.flush()
    }
}
