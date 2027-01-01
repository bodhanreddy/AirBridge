package com.shazan.airbridge.update

import android.app.PendingIntent
import androidx.core.app.NotificationCompat
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import androidx.core.content.IntentCompat
import androidx.core.net.toUri
import com.shazan.airbridge.BuildConfig
import com.shazan.airbridge.R
import com.shazan.airbridge.app.Notifs
import com.shazan.airbridge.connection.ConnectionHub
import com.shazan.airbridge.transfer.TransferLocks
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * New builds of this fork without leaving the app: looks when the app is opened, says so in a small card, and on "Update" downloads,
 * checks and hands the file to Android's installer. One request to GitHub, nothing about this phone in it.
 * Not in the Play build: there Google Play updates the app.
 */
object Updater {
    sealed interface State {
        data object None : State
        data class Ready(val version: String, val size: Long) : State
        data class Loading(val version: String, val part: Float) : State
        /** Android's own "install this?" screen is waiting; the card can open it again. */
        data class Confirm(val version: String) : State
        data class Installing(val version: String) : State
        data class Failed(val version: String, val why: String) : State
    }

    private const val TAG = "AirBridge.Update"
    private const val LATEST = "https://api.github.com/repos/bodhanreddy/AirBridge/releases/latest"
    /** GitHub allows 60 unsigned requests an hour; opening the app again soon asks nothing. */
    private const val EVERY_MS = 10 * 60_000L
    private val ctx get() = ConnectionHub.app
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private const val PREF = "UPDATE_CHECK"
    private val prefs get() = ctx.getSharedPreferences("AirBridgePrefs", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow<State>(State.None)
    val state: StateFlow<State> = _state
    private var found: LatestRelease.Release? = null
    private var job: Job? = null
    private var confirm: Intent? = null
    private var lookedAt = 0L
    /** The build the user said "Not now" to: not offered again until the next start. */
    private var dismissed = 0
    /** "Update" was tapped before Android allowed installs: carry on when the user comes back with it allowed. */
    private var wantInstall = false

    /** The switch in Settings. Off also takes a card that is showing away. */
    var on: Boolean
        get() = prefs.getBoolean(PREF, true)
        set(v) {
            prefs.edit().putBoolean(PREF, v).apply()
            if (v) { dismissed = 0; lookedAt = 0; look() } else if (_state.value !is State.Installing) later()
        }

    /** The card's screen is in front again. */
    fun resume() {
        if (wantInstall && ctx.packageManager.canRequestPackageInstalls()) update() else look()
    }

    /** Each time the app is opened. Quiet when there is nothing new or no internet. */
    fun look() {
        val now = SystemClock.elapsedRealtime()
        if (!on || _state.value != State.None || (lookedAt != 0L && now - lookedAt < EVERY_MS)) return
        lookedAt = now
        scope.launch {
            try {
                val r = LatestRelease.newer(String(read(LATEST)), "AirBridge-Android.apk", BuildConfig.BUILD_NUMBER) ?: return@launch
                if (!on || r.build == dismissed || _state.value != State.None) return@launch
                found = r
                _state.value = State.Ready(r.build.toString(), r.size)
            } catch (e: Exception) { lookedAt = 0; Log.i(TAG, "no answer: ${e.javaClass.simpleName}") }
        }
    }

    /** Until the next start. */
    @Synchronized
    fun later() {
        job?.cancel()
        wantInstall = false
        Notifs.cancel(Notifs.ID_UPDATE)
        if (_state.value is State.Confirm) abandon()
        confirm = null
        dismissed = found?.build ?: 0
        _state.value = State.None
    }

    fun update() {
        var r = found ?: return
        if (!ctx.packageManager.canRequestPackageInstalls()) {
            wantInstall = true
            ctx.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, "package:${ctx.packageName}".toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return
        }
        wantInstall = false
        if (job?.isActive == true) return
        val again = _state.value is State.Failed
        val previous = job
        job = scope.launch {
            var installing = false // past the download, a failure is not the network's
            try {
                previous?.join() // a cancelled download may still be writing the same file
                // "Try again": the release may have been replaced since we looked.
                if (again) {
                    val latest = LatestRelease.newer(String(read(LATEST)), "AirBridge-Android.apk", BuildConfig.BUILD_NUMBER)
                    if (latest == null) { show(State.None); return@launch }
                    found = latest
                    r = latest
                }
                if (busy()) return@launch
                val file = File(ctx.cacheDir, "update.apk")
                if (!(file.length() == r.size && hash(file) == r.sha256)) {
                    if (ctx.cacheDir.usableSpace < r.size * 2) { fail(ctx.getString(R.string.upd_no_room)); return@launch }
                    download(r, file)
                }
                if (busy()) return@launch // something may have started during the download
                show(State.Installing(r.build.toString()))
                ensureActive()
                installing = true
                install(file)
            } catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (e: Exception) {
                Log.w(TAG, "update", e)
                val why = when {
                    e is WrongFile -> R.string.upd_wrong
                    e.message?.contains("ENOSPC") == true -> R.string.upd_no_room
                    installing -> R.string.upd_no_install
                    else -> R.string.upd_no_net
                }
                synchronized(this@Updater) { if (isActive) fail(ctx.getString(why)) }
            }
        }
    }

    /** Installing stops AirBridge, so not while it is moving files, mirroring or serving AirWeb. */
    private fun CoroutineScope.busy(): Boolean {
        if (!TransferLocks.busy) return false
        synchronized(this@Updater) { if (isActive) fail(ctx.getString(R.string.upd_busy)) }
        return true
    }

    /** A job's state, dropped if the job was cancelled: [later] holds the same lock, so the card stays gone. */
    private fun CoroutineScope.show(s: State) = synchronized(this@Updater) { if (isActive) _state.value = s }

    /** Opens Android's confirmation screen (again). */
    fun openConfirm() {
        confirm?.let { ctx.startActivity(Intent(it).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    /** Android won't show its screen for an app in the background, so a notification can open it. */
    private fun notifyConfirm(screen: Intent) {
        val open = PendingIntent.getActivity(ctx, Notifs.ID_UPDATE, Intent(screen).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        Notifs.notify(Notifs.ID_UPDATE, NotificationCompat.Builder(ctx, Notifs.CH_RESULT)
            .setSmallIcon(R.drawable.ic_stat_name)
            .setContentTitle(ctx.getString(R.string.upd_ready, found?.build?.toString() ?: ""))
            .setContentText(ctx.getString(R.string.upd_install))
            .setContentIntent(open).setAutoCancel(true).build())
    }

    private class WrongFile : Exception()

    private fun CoroutineScope.download(r: LatestRelease.Release, file: File) {
        show(State.Loading(r.build.toString(), 0f))
        val c = open(r.url)
        val sum = MessageDigest.getInstance("SHA-256")
        var done = 0L
        c.inputStream.use { i -> file.outputStream().use { o ->
            val b = ByteArray(1 shl 16)
            while (isActive) {
                val n = i.read(b); if (n < 0) break
                ensureActive()
                done += n
                if (done > r.size) throw WrongFile()
                o.write(b, 0, n); sum.update(b, 0, n)
                show(State.Loading(r.build.toString(), done.toFloat() / r.size))
            }
        } }
        if (!isActive) throw kotlinx.coroutines.CancellationException()
        if (done != r.size || hex(sum.digest()) != r.sha256) { file.delete(); throw WrongFile() }
    }

    private fun install(file: File) {
        val pi = ctx.packageManager.packageInstaller
        abandon()
        val p = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(ctx.packageName); setSize(file.length())
            if (Build.VERSION.SDK_INT >= 31) setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_REQUIRED)
        }
        pi.openSession(pi.createSession(p)).use { s ->
            s.openWrite("base.apk", 0, file.length()).use { o -> file.inputStream().use { it.copyTo(o) }; s.fsync(o) }
            val back = PendingIntent.getBroadcast(ctx, 0, Intent(ctx, UpdateReceiver::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
            s.commit(back.intentSender)
        }
    }

    private fun abandon() {
        val pi = ctx.packageManager.packageInstaller
        pi.mySessions.forEach { try { pi.abandonSession(it.sessionId) } catch (_: Exception) {} }
    }

    internal fun answer(i: Intent) {
        Notifs.cancel(Notifs.ID_UPDATE)
        when (val code = i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                confirm = IntentCompat.getParcelableExtra(i, Intent.EXTRA_INTENT, Intent::class.java)
                if (confirm != null) _state.value = State.Confirm(found?.build?.toString() ?: "")
                confirm?.let { notifyConfirm(it) }
                openConfirm() // Android drops this if the app is in the background; the notification and the card still work
            }
            PackageInstaller.STATUS_SUCCESS -> File(ctx.cacheDir, "update.apk").delete()
            PackageInstaller.STATUS_FAILURE_ABORTED -> found?.let { if (it.build != dismissed) _state.value = State.Ready(it.build.toString(), it.size) }
            else -> {
                Log.w(TAG, "installer: $code ${i.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)}")
                fail(ctx.getString(if (code == PackageInstaller.STATUS_FAILURE_STORAGE) R.string.upd_no_room else R.string.upd_no_install))
            }
        }
    }

    private fun fail(why: String) { _state.value = State.Failed(found?.build?.toString() ?: "", why) }

    private fun open(url: String): HttpURLConnection = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 10_000; readTimeout = 20_000
        setRequestProperty("User-Agent", "AirBridge")
        if (responseCode != 200) throw java.io.IOException("HTTP $responseCode")
    }

    private fun read(url: String): ByteArray = open(url).inputStream.use { i -> i.readNBytesUpTo(256 * 1024) }

    private fun java.io.InputStream.readNBytesUpTo(max: Int): ByteArray {
        val o = java.io.ByteArrayOutputStream(); val b = ByteArray(8192)
        while (o.size() <= max) { val n = read(b); if (n < 0) return o.toByteArray(); o.write(b, 0, n) }
        throw java.io.IOException("too long")
    }

    private fun hash(f: File): String {
        val d = MessageDigest.getInstance("SHA-256")
        f.inputStream().use { i -> val b = ByteArray(1 shl 16); while (true) { val n = i.read(b); if (n < 0) break; d.update(b, 0, n) } }
        return hex(d.digest())
    }

    private fun hex(b: ByteArray) = b.joinToString("") { "%02x".format(it) }
}

/** What Android's installer says. */
class UpdateReceiver : BroadcastReceiver() { override fun onReceive(c: Context, i: Intent) = Updater.answer(i) }
