# SM DataVault

A personal Android offline file and website vault. No account, admin panel, VPN, or backend.

## Features
- SAVE INTERNET toggle enables downloading while an internet connection is available.
- SAVE WEBSITE accepts a public website URL and attempts to archive up to 80 same-site HTML pages and up to 250 linked assets (images, stylesheets, audio/video files and other public resources), with a combined 300 MB limit.
- Website copies are stored privately on the phone and can be opened from SAVED WEBSITES when USE SAVED CONTENT is enabled.
- Direct HTTPS file downloads remain available in SAVE A FILE.
- Saved storage size, website/file lists, open, and delete.

## Limits
This is an offline website snapshot, not a full browser cache or transferable internet-data bank. Some pages, dynamic content, CSS/JavaScript behavior, login-only resources, DRM-protected or streaming media, blocked resources, and very large assets may not be saved or may not work offline. The app does not bypass access controls or download protections. Respect website terms and copyright. It cannot provide live internet access when the phone is offline.

## Build
GitHub Actions builds a debug APK on pushes to the `sm-datavault` branch. Open the repository Actions tab and download the `SM-DataVault-debug-APK` artifact from a successful run.
