# SECURITY-NOTES — what this folder contains, and what it deliberately does not

This folder is a faithful copy of the **MINOR v4.0.0 complete project source bundle**,
restored from `MINOR-v4-COMPLETE-SOURCE.txt` and verified file-by-file against the
SHA-256 checksums recorded in the bundle (114 files, sizes and hashes all matched).

Two items from the original bundle are intentionally **not** published here, because this
repository is public:

1. **`app/minor-release.keystore`** — the original release signing keystore.
   It is excluded by the project's own `.gitignore` (`*.keystore`).
   Keep it in a private location (password manager / encrypted backup / CI secret).

2. **Hardcoded signing passwords** in `app/build.gradle.kts` — the original file contained
   the keystore and key passwords in plaintext. They have been replaced with reads from
   environment variables or the git-ignored `local.properties`:

   | Property (local.properties) | Environment variable    | Default                 |
   |-----------------------------|-------------------------|-------------------------|
   | `minor.keystoreFile`        | `MINOR_KEYSTORE_FILE`   | `minor-release.keystore`|
   | `minor.storePassword`       | `MINOR_STORE_PASSWORD`  | *(empty)*               |
   | `minor.keyAlias`            | `MINOR_KEY_ALIAS`       | `minor`                 |
   | `minor.keyPassword`         | `MINOR_KEY_PASSWORD`    | *(empty)*               |

   To build a release locally, restore your keystore to `app/minor-release.keystore` and set:

   ```properties
   # local.properties  (never committed)
   minor.storePassword=YOUR_KEYSTORE_PASSWORD
   minor.keyPassword=YOUR_KEY_PASSWORD
   ```

   Nothing else in any source file was changed. All other 113 files are byte-for-byte identical
   to the bundle.

Because you plan to build and distribute this app, consider generating a **fresh keystore**
for new independent releases instead of reusing the inherited one (`keytool -genkeypair ...`).
Replacing it means future versions can no longer be installed as an upgrade over installs
signed with the old key.
