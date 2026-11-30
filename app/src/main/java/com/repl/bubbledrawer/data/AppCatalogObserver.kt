package com.repl.bubbledrawer.data

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.LauncherApps
import android.os.Handler
import android.os.Looper
import android.os.UserHandle
import android.util.Log

/** 包广播覆盖普通应用；LauncherApps 回调同时覆盖分身/工作资料的包变化。 */
class AppCatalogObserver(
    private val context: Context,
    private val repo: AppRepository,
    private val onChanged: () -> Unit,
) : AutoCloseable {
    private val handler = Handler(Looper.getMainLooper())
    private val notifyChanged = Runnable { onChanged() }
    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    @Volatile private var closed = false

    private fun changed(packages: Set<String> = emptySet(), userId: Int? = null) {
        if (closed) return
        // 先移除旧项，再异步重扫，扫描期间也不能再次画出已卸载的应用。
        repo.invalidate(packages, userId)
        handler.removeCallbacks(notifyChanged)
        handler.postDelayed(notifyChanged, 150L)
    }

    private val packageReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val pkg = intent?.data?.schemeSpecificPart ?: return
            val uid = intent.getIntExtra(Intent.EXTRA_UID, -1)
            val userId = intent.getIntExtra("android.intent.extra.user_handle", -1)
                .takeIf { it >= 0 } ?: uid.takeIf { it >= 0 }?.div(100_000)
            changed(setOf(pkg), userId)
        }
    }

    private val profileReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val packages = intent?.getStringArrayExtra(Intent.EXTRA_CHANGED_PACKAGE_LIST)?.toSet().orEmpty()
            changed(packages)
        }
    }

    private val launcherCallback = object : LauncherApps.Callback() {
        override fun onPackageAdded(packageName: String, user: UserHandle) =
            changed(setOf(packageName), MultiUserHelper.getUserId(user))

        override fun onPackageRemoved(packageName: String, user: UserHandle) =
            changed(setOf(packageName), MultiUserHelper.getUserId(user))

        override fun onPackageChanged(packageName: String, user: UserHandle) =
            changed(setOf(packageName), MultiUserHelper.getUserId(user))

        override fun onPackagesAvailable(packages: Array<out String>, user: UserHandle, replacing: Boolean) =
            changed(packages.toSet(), MultiUserHelper.getUserId(user))

        override fun onPackagesUnavailable(packages: Array<out String>, user: UserHandle, replacing: Boolean) =
            changed(packages.toSet(), MultiUserHelper.getUserId(user))

        override fun onPackagesSuspended(packages: Array<out String>, user: UserHandle) =
            changed(packages.toSet(), MultiUserHelper.getUserId(user))

        override fun onPackagesUnsuspended(packages: Array<out String>, user: UserHandle) =
            changed(packages.toSet(), MultiUserHelper.getUserId(user))
    }

    init {
        runCatching {
            context.registerReceiver(
                packageReceiver,
                IntentFilter().apply {
                    addAction(Intent.ACTION_PACKAGE_ADDED)
                    addAction(Intent.ACTION_PACKAGE_REMOVED)
                    addAction(Intent.ACTION_PACKAGE_CHANGED)
                    addAction(Intent.ACTION_PACKAGE_REPLACED)
                    addDataScheme("package")
                },
                Context.RECEIVER_NOT_EXPORTED,
            )
        }.onFailure { Log.w(TAG, "Cannot observe package broadcasts", it) }
        runCatching {
            context.registerReceiver(
                profileReceiver,
                IntentFilter().apply {
                    addAction(Intent.ACTION_EXTERNAL_APPLICATIONS_AVAILABLE)
                    addAction(Intent.ACTION_EXTERNAL_APPLICATIONS_UNAVAILABLE)
                    addAction(Intent.ACTION_PACKAGES_SUSPENDED)
                    addAction(Intent.ACTION_PACKAGES_UNSUSPENDED)
                    addAction(Intent.ACTION_MANAGED_PROFILE_ADDED)
                    addAction(Intent.ACTION_MANAGED_PROFILE_REMOVED)
                    addAction(Intent.ACTION_MANAGED_PROFILE_AVAILABLE)
                    addAction(Intent.ACTION_MANAGED_PROFILE_UNAVAILABLE)
                    addAction(Intent.ACTION_USER_UNLOCKED)
                },
                Context.RECEIVER_NOT_EXPORTED,
            )
        }.onFailure { Log.w(TAG, "Cannot observe profile broadcasts", it) }
        runCatching { launcherApps?.registerCallback(launcherCallback, handler) }
            .onFailure { Log.w(TAG, "Cannot observe launcher packages", it) }
    }

    override fun close() {
        closed = true
        handler.removeCallbacks(notifyChanged)
        runCatching { context.unregisterReceiver(packageReceiver) }
        runCatching { context.unregisterReceiver(profileReceiver) }
        runCatching { launcherApps?.unregisterCallback(launcherCallback) }
    }

    private companion object {
        const val TAG = "MeiWindow_AppRepo"
    }
}
