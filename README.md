<div align="center">

<a href="https://github.com/addynoven/ikki/releases/latest">
    <picture>
        <source media="(prefers-color-scheme: dark)" srcset="./.github/assets/ikki-logo-dark.png" />
        <source media="(prefers-color-scheme: light)" srcset="./.github/assets/ikki-logo-light.png" />
        <img src="./.github/assets/ikki-logo-light.png" alt="iKKi logo" title="iKKi logo" width="140"/>
    </picture>
</a>

# iKKi

All in one go.

**Read manga and novels, watch anime, movies and TV, in one Android app.**
The best features of the Mihon family of apps, combined in one place for manga, novels and anime. Easy to start, with plenty for power users.

Formerly Neon Hub. Same app: updates, library, backups and downloads carry over.

<p>
  <a href="https://github.com/addynoven/ikki/releases/latest"><img alt="Downloads" src="https://img.shields.io/endpoint?url=https%3A%2F%2Fraw.githubusercontent.com%2Faddynoven%2Fikki%2Fcustom%2F.github%2Fbadges%2Fdownloads.json&style=for-the-badge" /></a>
  <a href="https://github.com/addynoven/ikki/releases/latest"><img alt="Latest version" src="https://img.shields.io/github/v/release/addynoven/ikki?style=for-the-badge&label=latest" /></a>
  <img alt="Android 8.0+" src="https://img.shields.io/badge/Android-8.0%2B-3ddc84?style=for-the-badge&logo=android&logoColor=white" />
</p>

[**⬇ Download the app**](https://github.com/addynoven/ikki/releases/latest) · [Report a problem](https://github.com/addynoven/ikki/issues)

</div>

## Install

- **GitHub Releases:** <https://github.com/addynoven/ikki/releases/latest>. Pick `app-arm64-v8a-release.apk` for almost every phone.
- **Obtainium** (gets you updates automatically, installs straight from the GitHub releases): on your phone tap [obtainium://add/https://github.com/addynoven/ikki](obtainium://add/https://github.com/addynoven/ikki), or open Obtainium, tap **Add App** and paste `https://github.com/addynoven/ikki`. Then open the app's options and set:
  - **Version regex** (under *Version*): `\d+(\.\d+)+`. Release tags look like `v0.22.18.0-custom` but the installed version is `0.22.18.0`; this trims the tag so Obtainium does not show a permanent update.
  - **Filter links by regex** (under *APK selection*): `arm64-v8a`. This picks `app-arm64-v8a-release.apk` and skips the huge universal APK. Use `universal` instead if your phone is not arm64.

  See [Obtainium: how apps are tracked](https://wiki.obtainium.imranr.dev/app_tracking/).

**Verify your download.** The release notes list the SHA-256 of each APK. Compare it with your download:

```
sha256sum app-arm64-v8a-release.apk     # Linux / Termux
```

It must match the one in the notes. The APK is signed with a certificate whose SHA-256 fingerprint is `1dc8e688aad1288413c2ab19fbbf673a1ebd5e0d80acbe614c0749c1babe7fab` (check with `apksigner verify --print-certs`, or the app info in Obtainium).

**Google Play Protect.** Android may show "Harmful app blocked" or "App not installed as app isn't certified" for apps installed outside the Play Store. Play Protect scans apps on the phone and judges them by reputation, so a new app gets flagged often. It is not a verdict on the file. Tap **More details**, then **Install anyway**. If there is no such button, turn off **Play Store > profile picture > Play Protect > Settings > Scan apps with Play Protect**, install, then turn it back on. More detail: [docs/play-protect.md](docs/play-protect.md).

## Coming from Neon Manga?

iKKi uses the app id `com.neonhub.app`, which is new compared with Neon Manga. Your old Neon Manga install stays separate and will not update into it. To move over:

1. In the old app, go to **Settings, Data and storage, Create backup** and save the file.
2. Install iKKi from the latest release.
3. In iKKi, restore that backup from **Settings, Data and storage**.
4. Once everything is there, uninstall the old Neon Manga app.

## Download

1. Open the **[latest release](https://github.com/addynoven/ikki/releases/latest)**.
2. Scroll to **Assets** and tap **`app-arm64-v8a-release.apk`**. This is the right one for almost every phone.
3. Open the downloaded file and tap **Install**. Android may ask you to allow installs from your browser, just allow it.

Not working? Try `app-universal-release.apk` instead. It fits every phone, it is just a bigger download. Needs Android 8.0 or newer.

**Updating:** download the newest release and install it over the old one. Your library stays.

## Installing

Android may show a Google Play Protect warning such as "Harmful app blocked" or "App not installed as app isn't certified". This happens to many apps you download outside the Play Store, because Play Protect has not seen the app on many phones yet. It does not mean anything is wrong with the file.

- Tap **More details**, then **Install anyway**.
- If there is no such button: open **Play Store > your profile picture > Play Protect > Settings (gear)**, turn off **Scan apps with Play Protect**, install iKKi, then turn it back on.

Why does the app ask to install apps? Only so you can add and update sources (extensions) from inside the app, and to update iKKi itself. Every install always shows Android's own install screen first, the app never installs anything on its own.

## What you get

- **Pick what you want.** The first time you open the app, choose manga, novels, anime, movies or TV. You can change it any time in Settings, and hiding something never deletes your library.
- **Home opens first.** The app starts on Home. You can switch that off in Settings, Appearance.
- **Sources suggested for you.** The first run offers to install a few extensions for manga and anime, or you can choose your own. They are made by other people and you can change or remove them in Browse.
- **Novels.** Read web novels and light novels right in the app.
- **Better title pages.** See what to read or watch next, and in what order.
- **Made for power users too.** Merge the same title from several sources, move your library to another source in bulk, save searches as feeds, and group your library your way.
- **Everything you would expect:** keep a library with categories, download chapters to read offline, sync your progress with AniList, MyAnimeList and others, back up your data, dark and light themes, and a reader that works the way you like (swipe, scroll, webtoon).

The app comes with no content of its own. Sources are provided by third parties.

## One story, three ways to enjoy it

Many stories exist as an anime, a manga and a light novel, and each tells it a little differently. An anime often skips or cuts chapters, so reading the manga afterwards can feel new again.

Open a title and you will find its other versions there, next to the watch order: the manga or novel an anime is based on, or the anime made from a manga. Go to it whenever you like, from the first chapter or wherever you want.

iKKi never pushes you to. There are no pop-ups and no reminders. If you only watch anime, it is simply an anime app.

## Questions

**Is it free?** Yes, free with no ads.

**Where are the manga and anime from?** The app has no content of its own. It uses sources made by other people, and can set a few up for you the first time.

**Will updating delete my library?** No. Install the new version over the old one and everything stays.

**Which file do I pick?** `app-arm64-v8a-release.apk` for almost every phone. If it will not install, use `app-universal-release.apk`.

**Can I use it on iPhone?** Not at the moment, it is Android only.

## Something broken or missing?

[Open an issue](https://github.com/addynoven/ikki/issues) and tell us what happened and which phone you have. Screenshots help a lot.

## Credits

Built on [Animetail](https://github.com/Animetailapp/Animetail), [Aniyomi](https://github.com/aniyomiorg/aniyomi) and [Mihon](https://github.com/mihonapp/mihon). See [NOTICE](./NOTICE).

## Contributing

Pull requests are welcome; open an issue first for big changes. See the [code of conduct](./CODE_OF_CONDUCT.md) and [contributing guide](./CONTRIBUTING.md). Upstream projects: [Animetail](https://github.com/Animetailapp/Animetail), [Aniyomi](https://github.com/aniyomiorg/aniyomi), [Mihon](https://github.com/mihonapp/mihon).

## Disclaimer

The developers of this application have no affiliation with any content provider, and the app hosts no content.

## License

iKKi is free and open source under the [GNU General Public License v3.0](./LICENSE). Use it, change it and share it. If you share an app built from it, share its source code under the GPL too.

It is built on Apache 2.0 code, which stays under that license: see [licenses/Apache-2.0.txt](./licenses/Apache-2.0.txt) and [NOTICE](./NOTICE). Releases up to 0.23.1.1 were published under Apache 2.0 and stay that way.

<pre>
Copyright © 2015 Javier Tomás
Copyright © 2024 Mihon Open Source Project
Copyright © 2024 Aniyomi Open Source Project
Copyright © 2024 The Animetail Open Source Project
Copyright © 2026 Neon Hub contributors

This program is free software: you can redistribute it and/or modify
it under the terms of the GNU General Public License as published by
the Free Software Foundation, version 3.

This program is distributed in the hope that it will be useful,
but WITHOUT ANY WARRANTY; without even the implied warranty of
MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
GNU General Public License for more details.
</pre>
