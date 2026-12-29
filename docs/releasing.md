# Releasing

Releases are built on our own machine and published by hand. The GitHub workflows `release.yml` and
`sync-upstream.yml` are disabled on purpose.

1. Bump `versionName` and `versionCode` in `app/build.gradle.kts` and merge to `custom`. Keep three version parts:
   the updater compares them one by one. Add the version code to `whatsNewFor` when the update has a card.
2. Put `keystore.properties` in the checkout (never commit it) and run
   `safe-gradle :app:assembleRelease -Penable-updater=true`. Without that property the app never looks for updates.
3. Run every test: `safe-gradle testDebugUnitTest :domain:test --continue`.
4. Install the published version on an emulator, fill its library, update to the new file and compare the data.
5. `gh release create v<versionName>-custom --target custom` with only `app-arm64-v8a-release.apk` and
   `app-universal-release.apk`. Checksums go in the notes, never as files.
