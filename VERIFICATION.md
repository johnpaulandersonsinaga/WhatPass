# Verifying the README claims

This file maps every claim in `README.md` to the evidence for it in this
repository, so a human or an AI auditor does not have to take the README on
trust. It also states plainly what the source alone cannot prove.

Scope: WhatPass **1.0.1** (versionCode 3).

Reference hashes for this release:

- `assets/index.html` SHA-256:
  `8f8fc12e0af14572ccbab9b806f59004892f2fc5d79c97d0b7cab77c867933be`
- Official `WhatPass-v1.0.1.apk` SHA-256:
  `c6ae68d2e52ab8755d32fabdf917ba69e6614f5301251996c589250098874328`
- Official signing certificate SHA-256 fingerprint:
  `0E:FD:F3:EE:45:E3:72:E8:05:10:69:7E:2B:A3:07:02:54:E5:86:A0:59:05:77:3D:A3:3D:36:D2:97:43:0D:CA`

## How to audit `assets/index.html`

The web app ships as one minified single file, so line numbers there are not
useful. Each claim below gives exact search strings instead. For example:

```sh
grep -o 'memorySize:262144,iterations:3,parallelism:1,hashLength:32' assets/index.html
grep -o '"whatpass-v1"' assets/index.html
grep -o 'format:"whatpass-backup",version:3' assets/index.html
```

`MainActivity.java`, `AndroidManifest.xml`, and `build.sh` are not minified;
claims about them cite file and line.

## Claim map

### "Offline, no server, no account; everything happens on your device"

- `AndroidManifest.xml` lines 11-12 declare the only two permissions
  (see next claim). There is no `INTERNET` permission, so Android itself
  prevents the app from opening network sockets.
- `MainActivity.java` line 119 loads the UI from the bundled asset:
  `webView.loadUrl("file:///android_asset/index.html")`.
- The only outward path in native code is `MainActivity.java` lines 85-96:
  a non-file URL tapped in the WebView is handed to the system browser via
  `Intent.ACTION_VIEW`. The app itself sends nothing; whatever the browser
  then does is outside the app.
- There is no account or login code anywhere in the source; state is read
  from WebView `localStorage` under the key `whatpass-offline-v1`
  (search `assets/index.html` for `whatpass-offline-v1`).

Limit: this proves the app has no network capability of its own. It does not
cover data the user deliberately exports (backup file, clipboard copy).

### "No INTERNET permission; only two permissions: USE_BIOMETRIC and USE_FINGERPRINT"

- `AndroidManifest.xml` lines 11-12 are the only `<uses-permission>`
  elements in the manifest, and neither is
  `android.permission.INTERNET`. Verify with
  `grep -n uses-permission AndroidManifest.xml`.
- The same holds in the built APK:
  `aapt2 dump badging WhatPass-v1.0.1.apk | grep uses-permission`.

### "Package io.github.johnpaulandersonsinaga.whatpass, version 1.0.1"

- `AndroidManifest.xml` lines 3-5. `build.sh` line 89 passes the same
  version code and name to `aapt2 link`.

### "Each contact is one account: a site/app name plus the email or user ID; exact spelling matters"

- Search `assets/index.html` for `ownerEmail===t.settings.email`: contacts
  are filtered and de-duplicated by the pair (site, ownerEmail), and a
  contact cannot be created before an email is set in Settings.
- The derivation salt includes the site and email strings (see the Argon2id
  claim), so changing the spelling changes the derived password. Inputs are
  normalized first: search for `normalize("NFC").trim()` — leading/trailing
  whitespace and Unicode composition differences are removed before use, so
  "exact" means exact after that normalization.

### "Passwords are derived with Argon2id and are not stored; the same private key and contact always produce the same password"

- Parameters, search `assets/index.html` for
  `memorySize:262144,iterations:3,parallelism:1,hashLength:32`:
  Argon2id (the bundled hash-wasm `argon2` with `hashType:"id"`),
  262144 KiB (256 MiB) memory, 3 iterations, parallelism 1, 32-byte output.
- Derivation, search for `"whatpass-v1"`: the salt is the length-prefixed
  encoding of `["whatpass-v1", site, email, counter in hex]`, and the
  password input is the private key. Nothing random enters the derivation,
  which is what makes it deterministic.
- Not stored: the persisted contact record contains site, ownerEmail,
  counter, password settings, userId, `pinCiphertext`, `noteCiphertext`,
  timestamps and profile image — search for `pinCiphertext:null` to see the
  record shape. There is no field for a generated password, and the only
  app state written is the `whatpass-offline-v1` localStorage object plus
  the categories/hidden-chips keys.

Limit: "not stored" is an absence claim. The evidence above shows where
state is written and that the record shape has no password field; a thorough
auditor should still trace every `localStorage.setItem` call in
`assets/index.html` (there are a handful) and confirm none receives a
generated password. Copying a password to the clipboard is a deliberate user
action and is outside this claim.

### "If you forget your private key, your passwords cannot be recovered"

- There is no reset, recovery, or server-side copy anywhere in the source;
  the password exists only as the output of the Argon2id derivation above.

Limit: if fingerprint unlock was set up beforehand, the encrypted copy of
the private key on that device can still fill it in after a fingerprint
check. Without that copy, or without the device, there is no recovery path.

### "A per-contact counter lets you rotate a password"

- Search `assets/index.html` for `updateContactCounter`: the counter is an
  integer from 1 to 9999 stored on the contact, and it is part of the
  derivation salt (the hex counter in the `"whatpass-v1"` salt above), so
  raising it produces a different password for the same private key.

### "PINs and notes are stored encrypted (AES-256-GCM under a key derived from your private key)"

- Search `assets/index.html` for `whatpass-pin-v1` and `whatpass-note-v1`.
  Each PIN/note is encrypted with a fresh random 16-byte salt and 12-byte
  nonce (`crypto.getRandomValues`), an Argon2id-derived key imported as
  `AES-GCM`, and additional authenticated data binding it to the domain
  string plus site and email — so a ciphertext cannot be moved to another
  contact.
- The stored envelope self-describes its parameters
  (`kdf:{algorithm:"argon2id",memoryKiB:262144,iterations:3,parallelism:1,...}`,
  `cipher:{algorithm:"aes-256-gcm",...}`) and the reader rejects envelopes
  whose parameters differ.

### "Fingerprint unlock stores an encrypted copy of the private key, off until set up in Settings; turning it off deletes the stored copy"

- `MainActivity.java` lines 186-209: the wrapping key is generated inside
  the Android Keystore (alias `whatpass_private_key_biometric_v1`), AES-256
  GCM, `setUserAuthenticationRequired(true)`, strong biometric required for
  every use (line 201), and invalidated if a new fingerprint is enrolled
  (line 199). The Keystore key itself never leaves the device hardware
  backing.
- Only the ciphertext and IV are kept, in private SharedPreferences
  (`MainActivity.java` lines 52-56 and the `PREF_CT`/`PREF_IV` writes in the
  authentication callback). `isBiometricEnrolled` (line 399) simply checks
  whether that ciphertext exists, so the feature is off until enrollment
  creates it.
- Turning it off calls `clearBiometricPrivateKey` (line 418), which runs
  `deleteVault` (lines 211-219): the stored ciphertext is cleared and the
  Keystore key is deleted. Search `assets/index.html` for
  `bridge.clearBiometricPrivateKey()` to see the Settings switch calling it,
  and `bridge.enrollBiometricPrivateKey(` for the setup path.

### "Export creates an encrypted .whatpass backup per email account, protected by your private key"

- Search `assets/index.html` for `async exportData`: the export filters
  contacts to `ownerEmail===t.settings.email`, i.e. one email account per
  backup, and the exported object contains contacts and settings only — no
  private key field.
- Search for `format:"whatpass-backup",version:3`: the file is a JSON
  envelope whose payload is AES-256-GCM ciphertext under an Argon2id key
  derived from the private key, with a fresh random 16-byte salt and 12-byte
  nonce and the envelope header as additional authenticated data. A wrong
  private key or a tampered file fails GCM authentication on import
  (search for `The backup could not be opened`).
- The filename ends in `.whatpass` (search for `.whatpass`).

### "Uninstalling the app or clearing its data deletes the local data"

- `AndroidManifest.xml` line 17 sets `android:allowBackup="false"`, so
  Android cloud/device backup does not carry the app data.
- All local state lives in the app's private storage: WebView localStorage
  (`whatpass-offline-v1`) and the private SharedPreferences above. Android
  deletes both on uninstall or clear-data. Exported `.whatpass` files in
  Downloads are outside the app and survive, which is their purpose.

### "Official builds are signed with certificate CN=WhatPass, O=JPA, L=Jakarta, C=ID, fingerprint 0E:FD:...:CA"

- This claim is about the APK, not the source, and the source alone cannot
  prove it. Check the downloaded APK directly:

  ```sh
  apksigner verify --print-certs WhatPass-v1.0.1.apk
  sha256sum WhatPass-v1.0.1.apk
  ```

  The signer certificate SHA-256 digest must equal the fingerprint above,
  and the file hash must equal the reference hash at the top of this file.

### "Building needs JDK 17 and the Android SDK; no Gradle and no network"

- `build.sh` is the whole build: it locates a JDK and Android build-tools,
  compiles the single Java file, runs `d8`, `aapt2`, `zipalign`, and
  `apksigner`. It downloads nothing and invokes no Gradle.
- the release keystore is supplied through the
  `WHATPASS_KEYSTORE` environment variable, outside this repository. Without it, lines 100-114 sign with a throwaway debug key and
  produce `WhatPass-v1.0.1-debug.apk`. A debug-signed build cannot install
  as an update to the official app because Android requires updates to carry
  the same signing certificate.
- `.gitignore` blocks keystores, password files, build output, and APKs
  from being committed.

## What the source alone cannot prove

- **That the official APK was built from this source.** The certificate and
  file-hash checks above prove the APK is the official one; matching it to
  the source additionally requires rebuilding and comparing contents. The
  strongest single check is the bundled web app, which is copied into the
  APK unchanged:

  ```sh
  unzip -p WhatPass-v1.0.1.apk assets/index.html | sha256sum
  # must equal the assets/index.html hash at the top of this file
  ```

  A full byte-for-byte reproducible build is not currently guaranteed
  (compiler and tool versions affect `classes.dex`), so compare contents,
  not the whole APK file, for a self-built debug APK.
- **That there is no hidden backdoor in the minified bundle.** The claim map
  shows where the security-relevant logic lives and what to search for, but
  proving a negative over ~900 KB of minified code is an audit judgment, not
  a mechanical check. The no-INTERNET permission is the hard backstop: even
  malicious code inside the app could not send data over the network itself.
- **Runtime behavior on a real phone** (fingerprint sensor response,
  launcher icon rendering, swipe-back). Source inspection cannot prove
  these; they require running the app on a device.
