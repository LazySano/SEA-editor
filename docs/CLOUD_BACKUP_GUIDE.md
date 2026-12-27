# Cloud Sync & Automatic Backup Guide (OAuth 2.0 + PKCE)

SEA Editor supports **in-app login, direct upload/restore, and automatic scheduled backups** for **Google Drive**, **OneDrive**, **WebDAV**, and **manual local `.zip` storage**.

Because Google Drive and Microsoft OneDrive require each app build/publisher to register its own OAuth 2.0 Client ID (no third-party Client ID can be shared securely), follow the one-time setup below for your chosen provider.

> **Redirect URI used by SEA Editor:**
> ```text
> com.subtitleedit.android://oauth2redirect
> ```

---

## 1. Google Drive (OAuth 2.0 + PKCE)

1. Open [Google Cloud Console](https://console.cloud.google.com/) and create or select a project.
2. Go to **APIs & Services → Library**, search for **Google Drive API**, and click **Enable**.
3. Go to **APIs & Services → OAuth consent screen**:
   - Choose **External** (or Internal for Workspace).
   - Fill in App name (`SEA Editor`) and your email.
   - Under **Scopes**, add `https://www.googleapis.com/auth/drive.file`, `openid`, and `email`.
   - Under **Test users**, add your own Google email address (required while the app is in Testing mode).
4. Go to **APIs & Services → Credentials → Create Credentials → OAuth client ID**:
   - Select **Android** (recommended):
     - Package name: `com.subtitleedit.android`
     - SHA-1 certificate fingerprint: your APK signing SHA-1 (for debug builds, run `keytool -list -v -keystore ~/.android/debug.keystore -alias androiddebugkey -storepass android`).
     - *(Alternatively, **iOS** or **Desktop app** / custom-scheme client IDs that allow `com.subtitleedit.android://oauth2redirect` also work with PKCE.)*
5. Copy the generated **Client ID** (looks like `1234567890-xxxx.apps.googleusercontent.com`).
6. In **SEA Editor → Settings → Cloud Login → Drive**:
   - Paste your **Google OAuth Client ID**.
   - Tap **Sign in with Google**, approve access in the browser, and you will be redirected back into SEA Editor automatically.

---

## 2. Microsoft OneDrive (OAuth 2.0 + PKCE)

1. Open the [Microsoft Entra / Azure App Registrations](https://portal.azure.com/#view/Microsoft_AAD_RegisteredApps/ApplicationsListBlade) portal and click **New registration**.
2. Name it `SEA Editor`.
3. Under **Supported account types**, choose:
   - **Accounts in any organizational directory (Any Microsoft Entra ID tenant - Multitenant) and personal Microsoft accounts (e.g. Skype, Xbox)**
4. Under **Redirect URI**:
   - Select platform: **Public client/native (mobile & desktop)**
   - Enter: `com.subtitleedit.android://oauth2redirect`
5. Click **Register**, then copy the **Application (client) ID** from the Overview page.
6. Go to **API permissions → Add a permission → Microsoft Graph → Delegated permissions** and ensure these are added:
   - `Files.ReadWrite`
   - `User.Read`
   - `offline_access`
7. In **SEA Editor → Settings → Cloud Login → OneDrive**:
   - Paste your **Microsoft Azure Client ID**.
   - Tap **Sign in with OneDrive**, sign in with your Microsoft account, and you will be redirected back into SEA Editor automatically.

---

## 3. WebDAV (Zero Developer Setup)

If you use **Nextcloud**, **ownCloud**, **pCloud**, **Koofr**, **Synology NAS**, or any WebDAV server:

1. Open **SEA Editor → Settings → Cloud Login → WebDAV**.
2. Enter your **WebDAV Server URL** (e.g. `https://cloud.example.com/remote.php/dav/files/username`), **Username**, and **Password / App Password**.
3. Tap **Test & Connect**. SEA Editor creates a `SEA-Editor/SEA-Editor-Backup.zip` backup in that location.

---

## 4. Customizing What Gets Backed Up & Local Storage

- Tap **Settings → Customize backup contents** to choose which of the 5 categories to include in both cloud and local backups:
  1. **Open projects & active subtitle** (`projects-v1/` + current document)
  2. **Autosaves** (`autosave/`)
  3. **Imported fonts** (`fonts/`)
  4. **External Lua scripts & extensions** (`sea-extensions/`)
  5. **Settings, glossary, tags & layouts** (`sea.xml`, `history.xml`, `sea-extension-state.xml`, `terms.xml`, `review.xml`, `workspace_layout_v1.xml`, `tag-bank.xml`, `style-shortcuts.xml`)
- Toggle **Automatic scheduled backups** (`6h`, `12h`, `24h`, optional **Wi-Fi only**) to upload automatically in the background.
- Use **Save Backup to Local Storage (.zip)** at any time to save a manual `.zip` archive to `Downloads` or any local folder.
