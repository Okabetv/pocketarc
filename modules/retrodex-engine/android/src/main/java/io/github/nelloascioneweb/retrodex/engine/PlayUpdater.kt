package io.github.nelloascioneweb.retrodex.engine

import android.app.Activity
import android.content.Context
import android.os.Build
import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.InstallStateUpdatedListener
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.install.model.UpdateAvailability

/**
 * Google Play in-app updates, for the Play build (which may not download APKs
 * by itself, see AppUpdater.isAllowed). Play does the download and the
 * install; the app only asks when a newer version is on the store and shows
 * Google's own update screens. Used by src/lib/app-updates.ts.
 */
object PlayUpdater {
  private const val PLAY_STORE = "com.android.vending"

  private var manager: AppUpdateManager? = null
  private var lastInfo: AppUpdateInfo? = null
  private var listener: InstallStateUpdatedListener? = null

  private fun manager(context: Context): AppUpdateManager =
    manager ?: AppUpdateManagerFactory.create(context.applicationContext).also { manager = it }

  /** True when this copy of Retrodex was installed by the Play Store. */
  fun installedFromPlay(context: Context): Boolean = try {
    val installer = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      context.packageManager.getInstallSourceInfo(context.packageName).installingPackageName
    } else {
      @Suppress("DEPRECATION")
      context.packageManager.getInstallerPackageName(context.packageName)
    }
    installer == PLAY_STORE
  } catch (e: Exception) {
    false
  }

  private fun statusName(status: Int): String = when (status) {
    InstallStatus.PENDING -> "pending"
    InstallStatus.DOWNLOADING -> "downloading"
    InstallStatus.DOWNLOADED -> "downloaded"
    InstallStatus.INSTALLING -> "installing"
    InstallStatus.INSTALLED -> "installed"
    InstallStatus.FAILED -> "failed"
    InstallStatus.CANCELED -> "canceled"
    else -> "idle"
  }

  /**
   * Asks Play about a newer version. Resolves with null when the app was not
   * installed from Play, else with what Play says.
   */
  fun check(context: Context, done: (Map<String, Any?>?) -> Unit, failed: (Exception) -> Unit) {
    if (!installedFromPlay(context)) {
      done(null)
      return
    }
    manager(context).appUpdateInfo
      .addOnSuccessListener { info ->
        lastInfo = info
        val availability = when (info.updateAvailability()) {
          UpdateAvailability.UPDATE_AVAILABLE -> "available"
          UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS -> "inProgress"
          else -> "none"
        }
        done(
          mapOf(
            "availability" to availability,
            "versionCode" to info.availableVersionCode(),
            "stalenessDays" to info.clientVersionStalenessDays(),
            "flexibleAllowed" to info.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE),
            "immediateAllowed" to info.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE),
            "status" to statusName(info.installStatus()),
            "downloaded" to info.bytesDownloaded().toDouble(),
            "total" to info.totalBytesToDownload().toDouble(),
          )
        )
      }
      .addOnFailureListener { e -> failed(e) }
  }

  /**
   * Opens Google's update screen. Flexible: a small dialog, then the download
   * runs while the user plays and onState reports it. Immediate: Google's
   * full-screen update. Resolves with true when the user accepted.
   */
  fun start(
    activity: Activity,
    immediate: Boolean,
    onState: (Map<String, Any?>) -> Unit,
    done: (Boolean) -> Unit,
    failed: (Exception) -> Unit,
  ) {
    val info = lastInfo
    if (info == null) {
      failed(IllegalStateException("check() first"))
      return
    }
    val m = manager(activity)
    if (!immediate) {
      listener?.let { m.unregisterListener(it) }
      val l = InstallStateUpdatedListener { state ->
        onState(
          mapOf(
            "status" to statusName(state.installStatus()),
            "downloaded" to state.bytesDownloaded().toDouble(),
            "total" to state.totalBytesToDownload().toDouble(),
            "error" to state.installErrorCode(),
          )
        )
      }
      listener = l
      m.registerListener(l)
    }
    val type = if (immediate) AppUpdateType.IMMEDIATE else AppUpdateType.FLEXIBLE
    // An AppUpdateInfo can start one flow only: ask Play again next time.
    lastInfo = null
    m.startUpdateFlow(info, activity, AppUpdateOptions.defaultOptions(type))
      .addOnSuccessListener { result -> done(result == Activity.RESULT_OK) }
      .addOnFailureListener { e -> failed(e) }
  }

  /** Installs a downloaded flexible update; Play restarts the app. */
  fun complete(context: Context) {
    manager(context).completeUpdate()
  }
}
