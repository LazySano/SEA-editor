# Cloud Sync & Automatic Backup Guide (OAuth 2.0 + PKCE)

SEA Editor supports **in-app login, direct upload/restore, and automatic scheduled backups** for **Google Drive**, **Dropbox**, **WebDAV**, and **manual local `.zip` storage**.

Because Google Drive and Dropbox require each app build/publisher to register its own OAuth 2.0 Client ID / App Key, follow the exact steps below for your chosen provider.

> **Redirect URIs used by SEA Editor:**
> - **Google Drive (Android OAuth):** `com.subtitleedit.android:/oauth2redirect` *(single slash `:/`)*
> - **Dropbox (OAuth 2.0 + PKCE):** `com.subtitleedit.android://oauth2redirect` *(double slash `://`)*

---

## 1. Google Drive (OAuth 2.0 + PKCE)

1. Open [Google Cloud Console](https://console.cloud.google.com/) and create a project (e.g. `SEA Editor`), or select/restore an existing project if you hit the account project limit.
2. Go to **APIs & Services → Library**, search for **Google Drive API**, and click **Enable**.
3. Open **Google Auth Platform** (**APIs & Services → OAuth consent screen**):
   - **Branding / App information:** App name `SEA Editor`, user support email, and developer contact email.
   - **Audience:** Choose **External** (Testing), then under **Test users** add your Google email address.
   - **Data Access (Scopes):** Add `https://www.googleapis.com/auth/drive.file`, `https://www.googleapis.com/auth/userinfo.email`, and `openid`, then save.
4. Go to **Clients** (**APIs & Services → Credentials → Create Credentials → OAuth client ID**):
   - **Application type:** `Android`
   - **Name:** `SEA Editor Android`
   - **Package name:** `com.subtitleedit.android`
   - **SHA-1 certificate fingerprint:** your APK signing SHA-1 (for debug builds: `keytool -list -v -keystore ~/.android/debug.keystore -alias androiddebugkey -storepass android`).
5. **Important — Enable Custom URI Scheme:**
   - Open the newly created `SEA Editor Android` client, expand **Advanced settings**, check **Enable custom URI scheme**, confirm **Yes**, and click **Save**.
   - *(Google notes that OAuth client changes may take ~5 minutes to a few hours to take effect.)*
6. Copy the generated **Client ID** (ending in `.apps.googleusercontent.com`).
7. In **SEA Editor → Settings → Backup and restore → Cloud Login → Drive**:
   - Paste your **Google OAuth Client ID**.
   - Tap **Sign in with Google**, approve access in the browser, and you will be redirected back into SEA Editor (`com.subtitleedit.android:/oauth2redirect`).
   - Backups are saved to **`My Drive/SEA-Editor-Backup.zip`**.

---

## 2. Dropbox (OAuth 2.0 + PKCE)

1. Open [Dropbox Developer Console](https://www.dropbox.com/developers/apps) and click **Create app**.
2. Choose **Scoped access** → **App folder**, name your app (e.g. `SEA Editor Backup`), and click **Create app**.
3. Open the **Permissions** tab, enable the following scopes, and click **Submit**:
   - `account_info.read`
   - `files.content.write`
   - `files.content.read` *(automatically enables `files.metadata.read`)*
4. Open the **Settings** tab → **OAuth 2**:
   - Under **Redirect URIs**, add:
     ```text
     com.subtitleedit.android://oauth2redirect
     ```
   - Ensure **Allow public clients (PKCE)** is enabled (disabling client secret requirement for mobile PKCE).
5. Copy the **App key** from the **Settings** tab.
6. In **SEA Editor → Settings → Backup and restore → Cloud Login → Dropbox**:
   - Paste your **Dropbox App Key**.
   - Tap **Sign in with Dropbox**, approve access in the browser, and you will be redirected back into SEA Editor (`com.subtitleedit.android://oauth2redirect`).
   - Backups are saved to **`Apps/SEA Editor Backup/SEA-Editor-Backup.zip`**.

---

## 3. WebDAV (Zero Developer Setup)

If you use **Nextcloud**, **ownCloud**, **pCloud**, **Koofr**, **Synology NAS**, or any WebDAV server:

1. Open **SEA Editor → Settings → Backup and restore → Cloud Login → WebDAV**.
2. Enter your **WebDAV Server URL** (e.g. `https://cloud.example.com/remote.php/dav/files/username`), **Username**, and **Password / App Password**.
3. Tap **Test & Connect**, then **Backup Now**. SEA Editor creates a `SEA-Editor/SEA-Editor-Backup.zip` backup in that location.

---

## 4. Customizing What Gets Backed Up & Local Storage

- Tap **Settings → Backup and restore → Customize backup contents** to choose which of the 5 categories to include in both cloud and local backups:
  1. **Open projects & active subtitle** (`projects-v1/` + current document)
  2. **Autosaves** (`autosave/`)
  3. **Imported fonts** (`fonts/`)
  4. **External Lua scripts & extensions** (`sea-extensions/`)
  5. **Settings, glossary, tags & layouts** (`sea.xml`, `history.xml`, `sea-extension-state.xml`, `terms.xml`, `review.xml`, `workspace_layout_v1.xml`, `tag-bank.xml`, `style-shortcuts.xml`)
- Toggle **Automatic scheduled backups** (`6h`, `12h`, `24h`, optional **Wi-Fi only**) to upload automatically in the background.
- Use **Save Backup to Local Storage (.zip)** at any time to save a manual `.zip` archive to `Downloads` or any local folder.
