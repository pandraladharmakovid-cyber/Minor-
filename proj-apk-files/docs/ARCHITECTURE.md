# MINOR architecture and trust boundaries

- UI: Compose; `MainActivity` is guardian-PIN gated after first setup. The regular launcher can display a user-selected subset but does not lock Android.
- Local AI: `ClassifierRouter` uses only the local TFLite classifier. Periodically sampled screenshots are processed in memory if the user opts in. Text matching is local and dictionary-based. Neither is verified as comprehensive or accurate; secure/hidden windows and short video frames can be missed.
- Overlay: temporary screen shield and a separate non-touchable eye-care banner. Android permissions, window levels and service state affect delivery. A request to show is not evidence of blocking.
- DNS filter: local split VPN, only IPv4 UDP queries directed to its virtual DNS server. DNS queries for allowed domains are forwarded over plaintext UDP to 1.1.1.1. It does not protect all network traffic and can be bypassed; see Web filter screen.
- Eye care: CameraX/ML Kit in a user-started visible foreground service. Frames are locally analyzed, with no upload by that service. Relative calibration is stored in no-backup storage. Camera competition and OS restrictions can stop operation.
- Storage: app settings in DataStore, a salted PIN verifier and calibration in no-backup storage, monthly JSONL event logs with bounded reads and per-current-file trimming. Logs may contain app identifiers, timestamps and legacy details. Android app backups are disabled in the manifest; existing cloud backups are not deleted by this change. Guardian can delete local event logs from Health & privacy.
- Remote: legacy backend code exists, but routes and Android remote client are deliberately disabled by default; it must not be deployed as a live service without a new security review.

No system-wide enforcement, medical-grade distance measurement, model performance, total content safety, multi-device sync, or Play Store compliance has been demonstrated. See `docs/PHASE6-VERIFICATION.md` for evidence and test gaps.
