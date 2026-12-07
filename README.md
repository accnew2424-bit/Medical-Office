# Medical Office — Android starter

Package: `com.medicaloffice.app`

## Current prototype
- Offline SQLite medicine inventory
- Medicine distribution to a named camp, with stock deduction and quantity validation
- Daily expense entry
- Simple stock valuation and total-distributed summary

## Not yet implemented
Cloud sync, secure login, multiple admins, audit history, editing/deleting records, monthly reports, backup/restore. This is not yet the complete production app.

## Build
Run `gradle assembleDebug` with JDK 17 and Android SDK platform 35, or push to GitHub and use the `Build Android APK` Actions workflow. The APK is created as a workflow artifact.
