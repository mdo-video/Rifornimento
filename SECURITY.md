# Security and signing migration

The existing beta signing private key must be treated as compromised because it was shipped in a public source archive. A matching APK signature alone is not proof of publisher identity. 1.58 retains the old certificate solely for compatibility; it checks GitHub's exact release asset, SHA-256, size, HTTPS redirect hosts, package and version before installation. This mitigates corrupt or substituted downloads through the app but does not restore trust in the old key or prevent malicious APKs installed outside this updater. Only use the official repository releases; do not broaden beta distribution until migration.

## Migration plan (not executed)
1. Implement user-controlled export and restore of all vehicle profiles, history, settings and trips; test migration and recovery before any signing change.
2. Generate a new signing key offline with secure backup under owner control, never in the repository or a public artifact. Configure CI protected secrets and restrict workflow permissions. Do not copy the existing key into new secrets as a supposed fix.
3. Evaluate Android signing lineage on API 28+, with modern SDK build tools, and test old-to-new updates, cached APK validation, data retention and rollback. Because the old key is exposed, lineage alone cannot establish trustworthy first installation; a clean-install migration with a new package or new certificate and user-controlled restore is the preferred trust reset. Android 26/27 need separate consideration. Never uninstall or change signature before a verified export.
4. Stop legacy distribution after migration, remove archived key from current tree and review history/release assets. Deleting a public copy does not revoke a key already copied.

Official documentation: https://developer.android.com/studio/publish/app-signing and https://developer.android.com/tools/apksigner .

## 1.59
Portable backup and restore implemented using Android's Storage Access Framework. Versioned format with SHA-256 integrity (not encryption or authentication), strict allowlist, bounded size, preview, staged profiles and rollback journal. Export includes saved trip addresses; keep the file private. Real-device export/import and clean-install migration must be tested before rotating the signature. Legacy key remains in use for this transitional build. No new key generated or uploaded.
