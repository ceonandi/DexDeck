# DeXDeck

Local PhoneBox-style desk control panel for standalone Samsung DeX.

## Modes

- **HOST** — runs on the DeX tablet. Starts a WebSocket server on port `8765`, streams battery / volume / media telemetry, and executes control commands via AccessibilityService + AudioManager / MediaSession.
- **CLIENT** — runs on a dedicated controller phone. Fullscreen landscape dark dashboard that connects to the Host over the local Wi-Fi network.

## Pairing

1. On the tablet, open DeXDeck → select **HOST**.
2. Complete the Host Setup Checklist (Accessibility, Notification Access, Notifications).
3. Note the local `ws://IP:8765` address and the 4-digit PIN.
4. Tap **Start Server**.
5. On the phone, open DeXDeck → select **CLIENT**, enter IP / port / PIN → Connect.

## Build

```bash
./gradlew assembleDebug
```

APK: `app/build/outputs/apk/debug/app-debug.apk`

Or use **Actions → Build Debug APK → Run workflow**, then download the `DeXDeck-debug` artifact.

## Stack

- Kotlin 2.0 + Jetpack Compose + Material 3
- DataStore Preferences (mode, PIN, last connection)
- Java-WebSocket (Host server) / OkHttp WebSocket (Client)
- kotlinx.serialization JSON protocol
- Foreground Service (`connectedDevice`) + AccessibilityService + NotificationListenerService

## Protocol

See `protocol/Models.kt` for `TelemetryPayload`, `ControlCommand`, and `WsEnvelope`.

All commands require the shared 4-digit `token`.
