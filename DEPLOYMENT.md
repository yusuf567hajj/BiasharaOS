# BiasharaOS — Deployment & Build Guide (Cloud Run Web + Android APK)

BiasharaOS ships two synchronized applications in this repository sharing the **exact same Firebase project (`gen-lang-client-0218752675`)** and **named Firestore database (`ai-studio-android-biashara-fa62ce16-5302-4a6b-833a-4e5409add992`)**:

- `/app` — Native **Android Kotlin + Jetpack Compose** application (`com.aistudio.biasharaos.kymzqr`)
- `/web` — Responsive **React + TypeScript + Vite** web application

---

## Part 1: Shared Firebase Web Setup (One-Time)

1. Open [Firebase Console](https://console.firebase.google.com/) and select project **`gen-lang-client-0218752675`**.
2. **(Optional, required only for browser Biashara AI)** Go to **Project Settings → Your apps → Add app → Web**, register `BiasharaOS Web`, and copy its `appId` (`1:922769828428:web:...`) into `/web/.env` as `VITE_FIREBASE_APP_ID=...`.
3. **(Required for Google Sign-In on Cloud Run)** Go to **Authentication → Settings → Authorized domains** and add your Cloud Run hostname (for example `biasharaos-web-xxxx.run.app`, and any custom domain you bind).
4. Deploy updated Firestore rules if needed:
   ```bash
   firebase deploy --only firestore:rules
   ```

---

## Part 2: Publish the Website to Google Cloud Run (No GitHub Pages)

### Option A: Direct Source Deploy (Fastest)
From the repository root:

```bash
gcloud config set project gen-lang-client-0218752675

gcloud run deploy biasharaos-web \
  --source ./web \
  --region europe-west1 \
  --platform managed \
  --allow-unauthenticated \
  --port 8080
```

> If you configured `VITE_FIREBASE_APP_ID`, build and push via Docker / Cloud Build so Vite embeds the variable at build time:

### Option B: Cloud Build + Artifact Registry
```bash
gcloud artifacts repositories create biasharaos \
  --repository-format=docker \
  --location=europe-west1

gcloud builds submit \
  --config=web/cloudbuild.yaml \
  --substitutions=_REGION=europe-west1,_REPO=biasharaos,_VITE_FIREBASE_APP_ID="1:922769828428:web:YOUR_WEB_APP_ID" \
  .
```

After Cloud Run finishes, copy the service URL (e.g. `https://biasharaos-web-xxxxx-ew.a.run.app`) and add its domain to **Firebase Authentication → Authorized domains**.

---

## Part 3: Generate the Android APK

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
