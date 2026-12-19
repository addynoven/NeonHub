# Play Protect and the app's permissions

Google Play Protect scans sideloaded APKs on the phone and can show "Harmful app blocked:
this app can install potentially harmful apps without your permission". We cannot prove from
here that it clears an APK: it is a heuristic plus reputation scan that runs on the phone.
What we can do is declare as little install power as possible.

## What 0.22.17.0 removes (manifest `tools:node="remove"` in `app/src/main/AndroidManifest.xml`)

| Permission / component | Why it was there | Effect of removal |
|---|---|---|
| `UPDATE_PACKAGES_WITHOUT_USER_ACTION` | Android 12+ silent updates of extensions we installed (`USER_ACTION_NOT_REQUIRED` in the session installer) | Extension updates show the system prompt each time. The `setRequireUserAction` call was removed too. |
| Shizuku: `moe.shizuku.manager.permission.API_V23`, `ShizukuProvider`, the "Shizuku" installer choice | No-prompt installs through the Shizuku service | The Shizuku option is hidden; a saved Shizuku choice falls back to the default installer. |
| `MANAGE_EXTERNAL_STORAGE` | Only checked by one MPV config text preference; nothing ever asked for it | That preference only wrote when all-files access had been granted by hand in system settings; it no longer does. All other storage uses the file picker (SAF). |
| `WRITE_EXTERNAL_STORAGE` | Legacy | Limited to Android 9 and older (`maxSdkVersion=28`). |
| `RECORD_AUDIO`, `FOREGROUND_SERVICE_MICROPHONE` | Merged in from a library; nothing in the app records audio | None. |
| `androidx.compose.ui.tooling.PreviewActivity` | Exported debug activity from a library | None. |

## What stays, and why

- `REQUEST_INSTALL_PACKAGES`: installing extensions and the in-app updater, both through the normal system install screen.
- `REQUEST_DELETE_PACKAGES`: uninstalling extensions (system confirmation).
- `QUERY_ALL_PACKAGES`: finding installed extension packages.
- `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`: the "ignore battery optimizations" button in settings and onboarding (the intent crashes without it).

Extensions are loaded with `PathClassLoader` from installed extension packages. That is how the
Aniyomi/Mihon extension system works and cannot be removed.
