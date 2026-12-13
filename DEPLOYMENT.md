# BiasharaOS — Deployment & Build Guide (Firebase Hosting + Android APK)

BiasharaOS ships two synchronized applications in this repository sharing the **exact same Firebase project (`gen-lang-client-0218752675`)** and **named Firestore database (`ai-studio-android-biashara-fa62ce16-5302-4a6b-833a-4e5409add992`)**:

- `/app` — Native **Android Kotlin + Jetpack Compose** application (`com.aistudio.biasharaos.kymzqr`)
- `/web` — Responsive **React + TypeScript + Vite** web application

---

## Part 1: Publish the Website on Free Firebase Hosting (Spark Plan)

Static hosting on **Firebase Hosting** works completely on the free **Firebase Spark plan** without Cloud Run, Cloud Build, or a paid billing account. See `FIREBASE_HOSTING_DEPLOY.md` for full details.

1. **Install & log into Firebase CLI** (one-time):
   ```bash
   npm install -g firebase-tools
   firebase login
   ```
2. **(Optional, required only for browser Biashara AI)** Register a Web App in **Firebase Console → Project Settings → Your apps**, copy `web/.env.example` to `web/.env` (untracked by Git), and set `VITE_FIREBASE_APP_ID=...`.
3. **Build production assets into `web/dist`**:
   ```bash
   npm --prefix web install
   npm --prefix web run build
   ```
4. **Deploy to Firebase Hosting**:
   ```bash
   firebase deploy --only hosting
   ```
   Your live URLs will be:
   - `https://gen-lang-client-0218752675.web.app`
   - `https://gen-lang-client-0218752675.firebaseapp.com`
5. *(If you attach a custom domain)* Add the domain under **Firebase Console → Authentication → Settings → Authorized domains**.
6. *(Optional, if `firestore.rules` changed)* Deploy rules separately:
   ```bash
   firebase deploy --only firestore:rules
   ```

---

## Part 2: Generate the Android APK

All Android source files in `/app` remain intact. Build locally or in CI from the repository root:

### Debug APK (for direct device testing / sideloading)
```bash
./gradlew :app:assembleDebug
```
Output APK:
`app/build/outputs/apk/debug/app-debug.apk`

### Signed Release APK / Play Store AAB
Set your upload keystore environment variables (do **not** commit passwords or `local.properties`):
```bash
export KEYSTORE_PATH=/path/to/my-upload-key.jks
export STORE_PASSWORD=your_store_password
export KEY_PASSWORD=your_key_password

./gradlew :app:assembleRelease
# or for Google Play Store App Bundle:
./gradlew :app:bundleRelease
```
Outputs:
- Release APK: `app/build/outputs/apk/release/app-release.apk`
- Play Store AAB: `app/build/outputs/bundle/release/app-release.aab`
