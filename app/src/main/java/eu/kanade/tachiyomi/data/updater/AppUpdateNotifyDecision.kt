package eu.kanade.tachiyomi.data.updater

import tachiyomi.domain.release.interactor.GetApplicationRelease

/**
 * Pure decision for the background update check: notify only when the feature is on, the check found a new
 * release (which already means it has a usable APK asset and is newer than the installed version), and that
 * version was not notified before.
 */
fun shouldNotifyAppUpdate(
    updaterEnabled: Boolean,
    backgroundCheckEnabled: Boolean,
    result: GetApplicationRelease.Result,
    lastNotifiedVersion: String,
): Boolean {
    if (!updaterEnabled || !backgroundCheckEnabled) return false
    if (result !is GetApplicationRelease.Result.NewUpdate) return false
    val version = result.release.version
    return version.isNotBlank() && version != lastNotifiedVersion
}
