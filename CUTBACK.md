# Prism (formerly CUTBACK) development build

Prism (formerly CUTBACK)'s Live TV screens on the open source Nuvio + IPTV engine (GPL-3.0).

| Module | What it is |
|---|---|
| `cutback-ui` | CUTBACK's own code: Guide, Player, Mini Guide, remote logic, and the demo's Multiview, Network, Cinema and Sports |
| `app` | The full app. `livetv/cutback/CutbackLiveTv.kt` connects the screens to Nuvio's Live TV engine |

Base: https://github.com/homelessbrian/NuvioPlusIPTV at e056bce. `git log --stat e056bce..` lists every change.

## Build

JDK 21, Android SDK 36, build tools 35.0.0, NDK 29.0.14206865, CMake 3.22.1. Copy `local.example.properties` to
`local.properties` and fill in the SDK path and your own signing key.

    ./gradlew :cutback-ui:testDebugUnitTest
    ./gradlew :app:assemblePlaystoreRelease -PlivetvTestBuild=true \
      -x :vpn-android:compileHttpTunnel386 -x :vpn-android:compileHttpTunnelAmd64 \
      -x :vpn-android:compileHttpTunnelArm -x :vpn-android:compileHttpTunnelArm64

The full app then has its x86 and 32-bit libraries removed, is zip-aligned (`-P 16`) and signed with a local development key.

## About this copy

Source for the CUTBACK-Dev.apk on the main branch. Modified from Nuvio + IPTV in December 2026. GPL-3.0.
Afterwards `aapt2 optimize -c en` was run and the x86 and 32-bit libraries removed before alignment and signing.
The upstream GitHub workflows are kept in `upstream-github-workflows`.
Extra lines used in `local.properties`: DOVI_NATIVE_ENABLED=true, DOVI_EXTRACTOR_HOOK_READY=true, DOVI_ENABLE_REAL_LINK=true, DOVI_LIBDOVI_PREBUILT_ROOT=DV7/libdovi

## Nuvio account

Sign-in uses Nuvio's own service. Put its public client settings in `local.properties` (`NUVIO_SUPABASE_URL`, `NUVIO_SUPABASE_ANON_KEY`,
`NUVIO_SUPABASE_FALLBACK_URL`, `AVATAR_PUBLIC_BASE_URL`); the server publishes them at `/.well-known/nuvio`. Without them sign-in fails.

