import { initializeApp, getApps } from 'firebase/app';
import { getAuth, GoogleAuthProvider } from 'firebase/auth';
import { getFirestore } from 'firebase/firestore';
import { getAI, GoogleAIBackend, type AI } from 'firebase/ai';

export const FIRESTORE_DATABASE_ID =
  import.meta.env.VITE_FIREBASE_FIRESTORE_DATABASE_ID ||
  'ai-studio-android-biashara-fa62ce16-5302-4a6b-833a-4e5409add992';

export const PLATFORM_ADMIN_EMAIL = 'yusufmasoud522@gmail.com';

const firebaseConfig = {
  apiKey:
    import.meta.env.VITE_FIREBASE_API_KEY ||
    'AIzaSyBVl0b6bWZG8AKtqrCTr_IJPMrIx74k4kk',
  authDomain:
    import.meta.env.VITE_FIREBASE_AUTH_DOMAIN ||
    'gen-lang-client-0218752675.firebaseapp.com',
  projectId:
    import.meta.env.VITE_FIREBASE_PROJECT_ID ||
    'gen-lang-client-0218752675',
  storageBucket:
    import.meta.env.VITE_FIREBASE_STORAGE_BUCKET ||
    'gen-lang-client-0218752675.firebasestorage.app',
  messagingSenderId:
    import.meta.env.VITE_FIREBASE_MESSAGING_SENDER_ID || '922769828428',
  appId: import.meta.env.VITE_FIREBASE_APP_ID || undefined
};

export const firebaseApp =
  getApps().length > 0 ? getApps()[0] : initializeApp(firebaseConfig);

export const firebaseAuth = getAuth(firebaseApp);
export const googleProvider = new GoogleAuthProvider();
googleProvider.setCustomParameters({ prompt: 'select_account' });

// Connects to the exact same named Firestore Enterprise database as the Android APK
export const firestoreDb = getFirestore(firebaseApp, FIRESTORE_DATABASE_ID);

export function getFirebaseAiInstance(): AI {
  return getAI(firebaseApp, { backend: new GoogleAIBackend() });
}

export function isWebAppIdConfigured(): boolean {
  return Boolean(firebaseConfig.appId && firebaseConfig.appId.trim().length > 0);
}
