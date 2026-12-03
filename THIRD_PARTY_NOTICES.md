# Third-party notices

## NuvioMobile libmpv surface lifecycle

VoraPlay's `MpvSurfaceView.kt` is adapted from the Android libmpv surface lifecycle implementation in:

- Project: [NuvioMobile](https://github.com/NuvioMedia/NuvioMobile)
- Source file: `composeApp/src/androidMain/kotlin/com/nuvio/app/features/player/MpvSurfaceView.android.kt`
- Upstream revision: `228e1fab929194ae7f3df5273165d080ca9115ee`
- Copyright: NuvioMedia contributors
- License: GNU General Public License v3.0

The VoraPlay adaptation changes the package, thread name, surface label, and logging tag. The source is provided under GPL-3.0; see [LICENSE](LICENSE).

## libmpv Android binding

The player uses `io.github.abdallahmehiz:mpv-android-lib:0.2.1`, the same Android binding version referenced by NuvioMobile's Gradle version catalog. See the upstream [NuvioMobile project](https://github.com/NuvioMedia/NuvioMobile) and the binding's Maven metadata for its applicable notices and license.
