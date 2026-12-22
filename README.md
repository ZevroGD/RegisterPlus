# INFO
## THIS PROJECT WON'T BE FURTHER DEVELOPED. USE MY [OTHER REGISTER APP](https://github.com/ZevroGD/Register-DeGoogled) (FORK). 

# Register+

An unofficial Android client for [Digitales Register](https://digitalesregister.it). It signs
in with your own account, checks in the background, and notifies you about new homework, marks,
messages and timetable changes.

## Install

1. On GitHub, open this repository's [Releases page](https://github.com/ZevroGD/RegisterPlus/releases) and
   pick the **latest** release.
2. Under **Assets**, download the APK for your device to your phone.
3. Open the downloaded file. Android will ask you to allow **Install unknown apps** for the app
   you opened it with (Chrome, Files, …); allow it once, then tap **Install**.
4. Updates work the same way: install a newer APK over the old one. Your login and settings
   are kept, because every build is signed with the same key.
   (Version 1.8 is the first signed with the new release key: if an older version is installed,
   uninstall it once first. After that, updates work as described.)

The release text lists what changed in that version. The version shows at the top of
**Settings → Developer menu → Status**.

## First start

1. Enter your Digitales Register username and password and choose how often to check
   (15 minutes to 24 hours, default 2 hours). Tap **Sign in**.
2. Allow **notifications** when Android asks.
3. On Android 12 and newer you are sent to a settings page to allow **exact alarms**. Allow it,
   otherwise checks still run but may arrive late.
4. Optionally tap **Run a check now** to confirm that login works.

## Keep background checks alive (important on Xiaomi and similar phones)

Some phone makers stop background apps overnight. If checks seem to stop, set this for
Register+ in the phone's app settings:

- **Autostart**: on
- **Battery saver / battery usage**: *No restrictions*
- In the recent-apps view, **lock** the app (long-press its card → Lock)

**Settings → Developer menu → Status** shows when the last check and the last *background* check ran. If the background
one is old, one of the settings above is usually the reason.

## What it does

- **Home**: upcoming homework and tests by day, tick them off (synced with the website),
  search, filter by category, unread messages. Pull down to refresh.
- **Attachments**: a 📎 on homework with a description, link or file; messages list theirs in the popup.
- **Edit and delete markers**: an ⓘ on edited homework shows before and after; deleted homework is
  marked on its due day.
- **History**: the past month of homework, marks and teacher notes.
- **Marks**: chart and per-subject averages; tap a subject for its exact marks. Tap the chart to open
  it full screen and drag along it to see each day's marks.
- **Overall average**: a card under the chart on the Marks screen shows the average over all subjects.
- **Edit marks**: the "Edit marks" button at the bottom of the Marks screen opens a copy of the Marks screen where the marks can be edited. Every subject has two buttons at the top when opened: "Add mark" (it asks for the mark and the weight in %) and "Target average" (set the average you want, with a slider or by typing, and it shows the mark you need, which can be added with one tap). Each mark can be opened to change its mark or weight, or removed, and the averages update at once, counting up or down. Nothing is sent to the school or saved; closing the screen brings back the real marks.
- **Timetable**: week view with lesson details. A weekday without lessons shows an umbrella and "Free", with the holiday or school break underneath when one is known. South Tyrol's public holidays are worked out for any year; the school breaks are listed per school year in `SchoolCalendar.kt` (2026/27 is in; add the next year from the province's Schulkalender).
- **Notifications**: new homework, new marks, new messages and changed timetable hours (with before and after). Each kind
  can be switched off in Settings.
- **Extras**, each with its own switch in Settings: an evening reminder (what is due tomorrow, exams first), quiet hours for the background checks, colouring homework by the time left, and a back-to-top button on the lists.
- **Themes**: several colour palettes, a Custom theme (pick any two colours on a colour wheel or with a hex code), AMOLED black, and
  your own names and colours for subjects.

## Updates from inside the app

The app can find and install new releases for you, so you don't have to open GitHub. The
repository is public and built in, so there is nothing to set up.

Optional: a GitHub token raises GitHub's request limit, which only matters if checks report
that the limit is reached. In **Settings → Updates → GitHub access**, tap **Create token on GitHub**,
generate a token (it needs no permissions) and paste it into the field.

How it works:

- With **Check automatically** on, the app looks for a new release about twice a day (during its
  normal background check) and sends one notification per new version.
- Tapping the notification, or simply opening the app, shows a popup with the version, the release
  notes and a **Download** button (at most about twice a day, so it doesn't nag). **Later** closes it.
- **Check for update** in Settings does the same check on demand.
- When the download finishes, the APK is opened with the installer chosen under
  **Settings → Developer menu → Update installer**. The list shows apps that offer to take an APK;
  if yours isn't in it, choose *Enter package name…* and type its package name. If none is chosen
  (or the chosen app can't take the file) it uses the system installer, which first asks once to
  allow installing from Register+.
- Nothing is ever installed without you pressing the install button.

The token, if you add one, is kept encrypted on the phone. Revoke it on GitHub if you lose the
phone. Tokens expire (at most after a year); if checks fail with "rejected the token", make a
new one or remove it under **GitHub access**.

## If something goes wrong

Open **Settings → Developer menu**:

- **Status** shows whether you are logged in, the alarm is queued, notifications and exact
  alarms are allowed, and when the last checks ran.
- **Log** records requests, alarms, checks and notifications (no passwords or cookies). It
  keeps the newest ~200 KB and can be switched off.
- **Crash reports** keep the last 10 crashes with their full error text.
- **Share full report** sends status, log and the latest crash as text.

## For the maintainer: building and releasing

Builds run on [GitHub Actions](https://github.com/ZevroGD/RegisterPlus/actions), no Android Studio is needed.

1. Change the code in this repository and commit it to `main`. Any change to the app starts a
   build; editing only the README or the workflow file does not.
2. The [Build APK workflow](https://github.com/ZevroGD/RegisterPlus/actions/workflows/build.yml) builds the app. The APK is attached to the run under **Actions**.
3. To publish a **release** from that same run, put `[release]` in the commit message (for
   example `1.7 [release]`). It creates a release `v<version>` with the APK and the text of
   `RELEASE_NOTES.md`. Without `[release]` you get a plain build only.
   (Alternative: **Actions → Build APK → Run workflow** with **Publish as a GitHub release**
   ticked. That starts a second build, so it uses up another build number.)

**Version numbers**: set in `gradle.properties`.

- `appVersionBase` is the first two numbers (`1.7`).
- The last number is the GitHub run number minus `appBuildOffset`, so a new series starts at
  `x.y.0`. When you change `appVersionBase`, set `appBuildOffset` to the run number the next
  build will get (the last run's `#N`, plus one).

The workflow file ([.github/workflows/build.yml](https://github.com/ZevroGD/RegisterPlus/blob/main/.github/workflows/build.yml)) is the one GitHub runs.

## Release signing (one-time setup)

Android only installs an update when it is signed with the same key as the installed app, so the
releases are signed with a private key that must never be lost or shared. The key is kept in
GitHub's secrets, not in this repository. Without the secrets, the workflow only makes a debug
build for testing, and never publishes it.

1. Create the key once, on any computer (or in a phone terminal; on Alpine first run
   `apk add openjdk17-jre-headless`):

   ```
   keytool -genkeypair -v -keystore registerplus-release.jks -alias registerplus -keyalg RSA -keysize 4096 -validity 36500
   ```

   Choose a password and note it down. The questions about your name can be answered with anything.
2. **Back up `registerplus-release.jks` and its password** somewhere safe (a cloud drive, a computer).
   If either is lost, no update can ever be installed over the existing app again.
3. Turn the file into text: `base64 -w0 registerplus-release.jks` and copy the output.
4. On GitHub open **Settings → Secrets and variables → Actions → New repository secret** and add
   four secrets:

   | Name | Value |
   |---|---|
   | `KEYSTORE_BASE64` | the text from step 3 |
   | `KEYSTORE_PASSWORD` | the password you chose |
   | `KEY_ALIAS` | `registerplus` |
   | `KEY_PASSWORD` | the same password (keytool uses one password for both) |

5. Delete the `.jks` and base64 text from the places where you don't need them.

A build signed with this key does **not** install over an older build signed with the earlier
debug key: uninstall the old app once first (its settings are lost); after that, updates install
over each other as before.

## Notes and limits

- The Custom theme: Android themes can't take colours chosen while the app runs, so the app has 1,728
  prepared colours (12 levels per red, green and blue channel) and uses the one closest to what you
  pick, never more than about 20 steps away. The picker keeps and previews your exact pick; the
  snapping happens only inside the theme.
- If the school changes its website or API, parts of the app can stop working until the
  requests are captured again.
- It is a release build (code and resources shrunk, so the APK is smaller), signed with the project's private release key so that updates install over each other.
