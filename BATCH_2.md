# UCHIHA VPN — Batch 2

Batch 2 adds the first-launch welcome flow to the existing Batch 1 project.

## Flow

1. App opens on the existing animated splash.
2. A Preferences DataStore flag is read after splash initialization.
3. If `welcome_completed` is false, the welcome screen is shown.
4. `LET'S GO` writes `welcome_completed = true` and routes to the Home destination.
5. Future launches skip the welcome screen and route from splash to Home.

The Home destination is intentionally only a branded placeholder boundary for this batch. No VPN controls, connection engine, account flows, backend, or additional Home features are included.

The project remains native Kotlin + Jetpack Compose and keeps the existing Batch 1 visual system.
