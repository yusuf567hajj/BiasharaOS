# BiasharaOS Web — Free Firebase Hosting Deployment Guide (Spark Plan)

Deploy the BiasharaOS React + TypeScript + Vite web app (`/web`) for **free** on the **Firebase Spark plan** using the **Firebase CLI** — **no Cloud Run, no Cloud Build, and no paid billing account required**.

Both the web app and the native Android Kotlin app share:
- **Firebase Project:** `gen-lang-client-0218752675` (configured in `.firebaserc`)
- **Named Firestore Database:** `ai-studio-android-biashara-fa62ce16-5302-4a6b-833a-4e5409add992` (preserved in `firebase.json`)
- **Security Rules:** `firestore.rules`

---

## Prerequisites

1. **Node.js 18+** (or 20+/22+) and npm installed locally.
2. **Firebase CLI** installed globally (or run via `npx firebase-tools`):
   ```bash
   npm install -g firebase-tools
   ```
3. **Authenticate with Google** using an account that has permission on `gen-lang-client-0218752675`:
   ```bash
   firebase login
   ```
   *(Never commit service-account JSON keys or `.env` files to Git.)*

---

## Step 1: Optional — Configure Browser Biashara AI (`VITE_FIREBASE_APP_ID`)

All Authentication, POS, Inventory, Finance, CRM, Marketplace, Staff, and Billing modules work out of the box.  
If you also want **Biashara AI** calls from the browser:

1. Open [Firebase Console](https://console.firebase.google.com/) → Project **`gen-lang-client-0218752675`** → **Project Settings → Your apps → Add app → Web (`</>`)**.
2. Copy `/web/.env.example` to `/web/.env` (ignored by Git):
   ```bash
   cp web/.env.example web/.env
   ```
3. Paste your Web App ID (`1:922769828428:web:...`) into `VITE_FIREBASE_APP_ID=` inside `web/.env`.

---

## Step 2: Build the Web Production Bundle (`web/dist`)

From the **repository root**:

```bash
npm --prefix web install
npm --prefix web run build
```

Vite compiles TypeScript (`tsc -b`) and outputs static assets to **`web/dist`**, matching `"public": "web/dist"` in `firebase.json`.

---

## Step 3: Preview Locally Before Deploying (Optional)

```bash
firebase emulators:start --only hosting
# OR with Vite preview:
npm --prefix web run preview
```

---

## Step 4: Deploy to Firebase Hosting (Free Spark Plan)

From the **repository root**:

```bash
firebase deploy --only hosting
```

- Uses `.firebaserc` (`default` → `gen-lang-client-0218752675`).
- Serves `web/dist` with SPA rewrites (`**` → `/index.html`) configured in `firebase.json`.
- Works 100% on the **Firebase Spark (free)** plan — does **not** use Cloud Run, Cloud Build, or Cloud Functions.

### Hosting URLs
After deployment succeeds, your site is live at:
- `https://gen-lang-client-0218752675.web.app`
- `https://gen-lang-client-0218752675.firebaseapp.com`

---

## Step 5: Verify Google Sign-In Authorized Domains

1. Firebase Hosting automatically authorizes `gen-lang-client-0218752675.firebaseapp.com` and `gen-lang-client-0218752675.web.app`.
2. If you bind a **custom domain** in **Firebase Hosting**, add that custom domain under **Firebase Console → Authentication → Settings → Authorized domains**.

---

## Optional: Deploy Firestore Security Rules Only

If you modify `firestore.rules`, deploy rules independently on Spark plan without touching Hosting:

```bash
firebase deploy --only firestore:rules
```
