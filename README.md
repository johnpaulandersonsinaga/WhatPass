<p align="center">
  <img src="image_830f7c4a-2120-496b-8281-f68366105250.jpg" alt="WhatPass" width="520">
</p>

<p align="center"><strong>Your passwords, one chat away.</strong></p>


<p align="center">
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-MIT-green.svg" alt="License: MIT"></a>
  <img src="https://img.shields.io/badge/Platform-Android%208.0%2B-green.svg" alt="Platform: Android 8.0+">
  <img src="https://img.shields.io/badge/Internet-Not%20required-green.svg" alt="Internet: not required">
</p>

WhatPass is a deterministic password generator for Android with a
chat-style interface. Every app or website you use becomes a "contact".
Open its chat, type your private key, and WhatPass replies with that
site's password — generated on the spot, every time, from the same
inputs. The same contact name, email account, private key, and settings
always produce the same password, so there is no password vault to lose,
leak, or keep in sync.

WhatPass works fully offline. The app declares no internet permission,
so it cannot send your private key, your passwords, or anything else
anywhere.

**This is the new standard of account safety.** For years, protecting
every account meant choosing between security and experience: a vault
you must sync, guard, and pray never leaks — or weak, reused passwords
you can actually remember. WhatPass ends that trade-off. There is no
vault to breach because no password is ever stored; there is nothing to
sync because every password is re-derived on your phone in the moment
you need it; and there is nothing new to learn, because getting a
password feels exactly like sending a chat. Maximum safety for every
account you own, with zero sacrifice in user experience — that is the
level every account deserves.


## Screenshots

<p align="center">
  <img src="screenshots/whatpass-chat-list.png" alt="WhatPass contact list" width="300">
  <img src="screenshots/whatpass-password-chat.png" alt="Generating a password in a contact chat" width="300">
</p>

## Web version

WhatPass also runs in any modern browser, no install needed:
**https://johnpaulandersonsinaga.github.io/WhatPass/**

It is the exact same single file that ships inside the Android app
(`docs/index.html` is byte-identical to `assets/index.html`), with a
Content-Security-Policy that forbids all network connections
(`connect-src 'none'`). Everything is derived and stored locally in your
browser: contacts and settings live in that browser's local storage,
PINs and notes stay encrypted, and your private key is never stored —
there is no fingerprint unlock on the web, you type it every time.
Passwords match the Android app for the same inputs. Use the encrypted
`.whatpass` backup to move between devices, and clear the site data to
remove everything from a shared computer.

## Download

Get the APK from the [Releases](https://github.com/johnpaulandersonsinaga/WhatPass/releases) page of this repository.

| | |
| --- | --- |
| Version | 1.0.1 |
| Android | 8.0 (API 26) or newer |
| Package | `io.github.johnpaulandersonsinaga.whatpass` |
| Permissions | Fingerprint / biometrics only (optional feature, see below) |
| APK SHA-256 | `c6ae68d2e52ab8755d32fabdf917ba69e6614f5301251996c589250098874328` |
| Signing certificate SHA-256 | `0E:FD:F3:EE:45:E3:72:E8:05:10:69:7E:2B:A3:07:02:54:E5:86:A0:59:05:77:3D:A3:3D:36:D2:97:43:0D:CA` |

Verify the download before installing: the SHA-256 of the APK file must
match the value above, and every genuine WhatPass update is signed with
the same certificate.

```bash
sha256sum WhatPass-v1.0.1.apk
apksigner verify --print-certs WhatPass-v1.0.1.apk
```

Android refuses to install an update signed with a
different key over an existing install, which protects your data from a
tampered replacement.

Because WhatPass is distributed outside the Play Store, Android will ask
you to allow installs from your browser or file manager the first time.

## Features

### Password contacts

- Add each app or website as a contact, with an optional profile picture
  and an optional verified badge. Pictures are decoded and re-encoded on
  your device (EXIF orientation applied, resized to at most 256 px and
  targeted under 40 KB so backups stay small), so any image your device
  can open works; undecodable files are rejected with a clear error
  instead of saving a broken avatar.
- Each contact is a **Business Account** or **Personal Account**, shown
  under its name in the chat list and chat header, like the real thing.
- Contacts appear in a chat list, just like conversations. Open one, type
  your private key, and the generated password arrives as a reply bubble.
- Copy the password with one tap, or show/hide it on screen. Password
  bubbles clear themselves from the chat after 60 seconds, and a Clear
  button removes one immediately.
- Edit or delete contacts from the contact info page.
- Each contact has a **counter** (starting at 1). If a site's password is
  breached or must be rotated, raise that contact's counter and the
  generated password changes completely, without affecting other
  contacts. To raise it: open the contact's chat, tap the contact name to
  open contact info, and tap **+** on the Counter row. Generate the new
  password, change it on the site, then export a fresh backup so the new
  counter is recorded. Lowering the counter again reproduces the old
  password.
- Each contact can also override the global password length and character
  settings, for sites that reject certain symbols or cap password length.
- Contacts can store the **user ID** a site assigned you, shown on the
  contact info page with a copy button and included in backups. It is
  plain metadata and does not affect the generated password.
- Sites that issue their own **PIN** are covered too: a PIN can be stored
  per contact, encrypted with a key derived from your private key
  (Argon2id + AES-256-GCM, fresh random salt and nonce). It is only
  visible after entering the correct private key, auto-clears after
  60 seconds, and can be edited or deleted after the same verification.
  The plaintext PIN never leaves your device. The encryption is bound to
  the contact name and its owner email as authenticated data, so a stored
  PIN cannot be moved to another contact or profile; renaming a contact
  that has a PIN (or a note) requires deleting it first and adding it
  again after the rename.
- **One key, everything shown** — entering your private key in a contact
  chat generates the password and also opens that contact's stored PIN
  and note, each with its own Copy button, all clearing together after
  60 seconds.
- **Pin, archive, recent first** — long-press a contact to pin it to the
  top of the list or archive it out of the main list into the Archived
  folder. Below pinned contacts, the list is ordered by most recently
  generated, like a chat list. Search still finds archived contacts.
- **Encrypted note** — each contact can hold a free-text note (recovery
  codes, security answers, customer numbers), encrypted exactly like the
  PIN and bound to the contact and its owner email. Viewing, editing, or
  deleting it requires your private key.
- **Change private key** — Settings → Change private key re-keys every
  stored PIN and note from your current private key to a new one, across
  all email profiles, all-or-nothing: if any PIN or note cannot be opened
  with the current key, nothing changes. Key fields have a show/hide eye
  toggle and the fingerprint, so you can read the new key before
  committing. Generated passwords change with the new key and must be
  updated on each site, and old `.whatpass` files stay under the old key,
  so export fresh backups afterwards.
- While you type your private key, a small deterministic **fingerprint**
  (three colored shapes derived from the key) is shown, so a typo is
  visible before you generate: the same key always shows the same shapes.

### Fingerprint unlock (optional)

Typing a long private key for every password gets old, so WhatPass can
remember it for you — safely. If you enable it, your private key is
encrypted with a key held in the Android Keystore and can only be
decrypted after a successful fingerprint check. The plaintext key is
never written to app storage.

- Enrollment is always your choice; without it, WhatPass asks for the
  private key every time and stores nothing.
- If the fingerprints enrolled on the phone change, the saved key is
  invalidated automatically and you type the private key again.
- Anyone holding your unlocked phone still needs your fingerprint to use
  the saved key.

### Deterministic generation

- Passwords are derived from your private key with **Argon2id**
  (256 MB memory, 3 iterations, parallelism 1), using the contact name,
  your active email account, and the contact's counter as the salt. The
  memory cost makes every brute-force guess expensive, even for an
  attacker who knows the algorithm, the contact name, and your email.
- Because generation is deterministic, there is no stored password
  database to lose, leak, or keep in sync across devices.

### Settings

- **Account** — save multiple email addresses and switch the active one.
  Contacts belong to the email account they were created under, and the
  chat list shows only the active account's contacts: switching accounts
  switches profiles. The same site can exist under two emails as two
  separate contacts, each with its own user ID, PIN, counter, and
  settings. Deleting an email account warns how many of its contacts
  will be deleted with it.
- **Password length** — 8, 12, 16, 20, 24, or 32 characters (default: 16).
- **Characters** — toggle uppercase, lowercase, numbers, and symbols, and
  choose exactly which symbols are allowed (default: `!@$*-_`).

## How it works

1. **Set your email first** in Settings → Account, and pick your
   password length and character options. Every contact belongs to an
   email account, so this comes before anything else.
2. **Add a contact** for an app or website, for example `github`.
3. **Open the contact's chat** and type your private key (or use your
   fingerprint, if you enabled it).
4. WhatPass derives the password locally and replies with it in the chat.
   Tap **Copy** and paste it where you need it.

The derivation is:

```
salt     = length-prefixed fields [label, contact name, active email, counter]
entropy  = Argon2id(private key, salt, 256 MB memory, 3 iterations, 32 bytes)
password = deterministic rendering of the entropy
           using the selected length and character sets
```

Each input has a distinct role, so one private key does not produce the
same password everywhere:

| Input | Role |
| --- | --- |
| Private key | Your main secret; the only thing you must remember |
| Contact name | Identifies the app or website |
| Email account | Identifies which account the password belongs to |
| Password settings | Length and character groups used to render the result |
| Counter | Per contact, starting at 1; raise it to rotate that password |

The salt encodes its fields as length-prefixed values with a domain
label, so different input combinations can never collide into the same
salt. The derivation parameters are fixed: any future change will ship
as a new algorithm version, never as a silent change to the existing
one, so passwords generated today keep working.

Inputs are normalized before derivation: leading and trailing whitespace
is trimmed and text is Unicode-NFC-normalized. Letter case is preserved,
so `GitHub` and `github` are different contacts with different passwords.

## Security and privacy

- Everything happens **on your phone**. WhatPass has no internet
  permission, no account, no analytics, and no server. Your private key
  and generated passwords are never sent anywhere.
- Unless you enable fingerprint unlock, the private key is not stored at
  all: it is cleared after generation, password bubbles remove the
  password from the chat after 60 seconds (or immediately with Clear),
  and after Copy the app makes a best-effort attempt to clear the
  clipboard 30 seconds later. With fingerprint unlock, only a
  Keystore-encrypted copy is kept, as described above.
- What the app does store, on the device only: your contacts (names,
  account types, verified flags, profile pictures, counters, per-contact
  settings, user IDs, pin/archive state, and PINs and notes encrypted
  with your private key), your email accounts, your settings, and the
  time a password was last generated for a contact. Stored PINs and
  notes are ciphertext only; without the private key they cannot be
  read. This metadata reveals which services you use, so keep your phone
  locked.
- Android cloud backup is disabled for WhatPass (`allowBackup=false`),
  so your contacts are never copied to a cloud backup. The flip side:
  uninstalling the app deletes its data, and the encrypted export below
  is your only safeguard. Export before you switch phones.
- Clipboard clearing is best-effort: it cannot purge keyboard clipboard
  history, and it may not run if the app is closed first.
- There is **no password recovery**. A forgotten private key cannot be
  reset or retrieved by anyone, including the app.
- A strong private key matters: anyone who learns it, together with your
  contact names, email account, and settings, can regenerate your
  passwords. Use a passphrase of at least five truly random words —
  unrelated to each other and to you — that you use nowhere else, and
  never type it into any chat or note.

### Important: what changes your passwords

Because passwords are derived, **changing any input changes the output**:

- Renaming a contact
- Switching the active email account
- Changing the password length or character options (global or per contact)
- Raising a contact's counter
- Using a different private key

If you change one of these after using a generated password somewhere,
you will need the old inputs to reproduce the old password. And if you
forget your private key, your passwords cannot be recovered — there is
no vault and no reset. Keep your private key somewhere safe.

## Encrypted backup

Contacts, account types, counters, per-contact settings, user IDs,
encrypted PINs and notes, pin/archive state, and profile pictures are
metadata the app stores. If you lose your phone, that metadata is what
you need to reproduce your passwords exactly — especially counters you
have raised.

Settings → Backup exports the active email profile — its contacts plus
the global settings — into a single `.whatpass` file, one file per
profile, so backups stay small and separate: JSON whose payload is
encrypted with **AES-256-GCM**, using a key derived from your private
key with **Argon2id** (256 MB memory, 3 iterations, random salt and
nonce on every export). Profile pictures travel inside the encryption
as base64. Import it into WhatPass on any phone, enter your private
key, choose which email account to import into, and only that profile's
contacts are replaced; other profiles are untouched. Stored PINs and
notes are restored when importing into the same email they came from;
importing into a different email removes them, because each is bound to
its contact and owner email, and the import dialog warns you first. A
counter-rollback warning names any contact whose counter would decrease.
A wrong key or a tampered file fails cleanly with no partial import.

Store the backup file wherever you can reach it in an emergency. It is
useless without your private key, but together they reproduce every
password, so treat the pair accordingly. Export again whenever you add
contacts or raise a counter.

## Reproducibility and portability

A password can be regenerated on any phone running WhatPass, as long as
every input is identical to the original: the same private key, contact
name, email account, password length, character settings, and counter.
Nothing needs to be synced, because the password is derived rather than
stored.

The flip side is that changing any input changes the output (see
"Important: what changes your passwords" above). If you rename a
contact, switch accounts, or adjust settings, note the old values first
if you still need the old password.

## Limitations

- Some familiar chat controls (camera, attachments, voice) are decorative
  and report "not available" when tapped; the Updates, Communities, and
  Calls tabs report "Locked".

## Source code, building, and verification

The source code is in this repository: `AndroidManifest.xml`, the Java
wrapper in `src/`, resources in `res/`, and the single-file web app in
`assets/index.html`. [VERIFICATION.md](VERIFICATION.md) maps every claim
in this README to the evidence for it in the source, and states plainly
what the source alone cannot prove.

The bundled web app is copied into the official APK unchanged, so anyone
can check that the release matches this source:

```sh
unzip -p WhatPass-v1.0.1.apk assets/index.html | sha256sum
# 8f8fc12e0af14572ccbab9b806f59004892f2fc5d79c97d0b7cab77c867933be
```

Building needs JDK 17 and the Android SDK (build-tools plus a platform,
API 34 recommended). No Gradle and no network are needed:

```sh
export JAVA_HOME=/path/to/jdk-17
export ANDROID_HOME=/path/to/android-sdk
./build.sh
```

Without the private release keystore — which is not in this repository —
`./build.sh` signs with a throwaway debug key and produces
`WhatPass-v1.0.1-debug.apk`, so anyone can build and test the exact
source. Debug builds (and any build signed with a different key) will
not install as updates to the official app.

## License

WhatPass is available under the [MIT license](LICENSE). The WhatPass
name and logo are the project's brand; the license covers the code, not
a right to present a modified build as the official WhatPass. Official
builds are signed with the certificate fingerprint in the Download
section above. Third-party libraries bundled in `assets/index.html`
remain under their own licenses; see
[THIRD-PARTY-NOTICES.md](THIRD-PARTY-NOTICES.md).

## Disclaimer

WhatPass is a personal project. It is not affiliated with, endorsed by,
or connected to WhatsApp or Meta. The chat-style interface is an
original recreation built for familiarity; no WhatsApp assets are used.

