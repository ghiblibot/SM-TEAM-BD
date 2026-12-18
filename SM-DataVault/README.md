# SM DataVault

A personal Android offline file vault. No account, admin panel, VPN, or backend.

## Current functionality
- SAVE INTERNET toggle: enables or disables downloading a direct HTTPS file URL into this phone's private app storage.
- USE SAVED CONTENT toggle: enables or disables opening saved files.
- Saved storage size, file list, open, and delete.
- Each install stores files privately on that device.

## Important limitation
This app cannot capture/bank arbitrary Wi-Fi megabytes, convert them into SIM data, or provide live Facebook/YouTube/web access while all networks are off. It stores files you explicitly download while an internet connection is available, then lets you open those files offline. Hotspot clients do not receive live internet from these saved files.

## Build
GitHub Actions builds a debug APK on pushes to the `sm-datavault` branch. Open the repository's Actions tab and download the `SM-DataVault-debug-APK` artifact from a successful run.
