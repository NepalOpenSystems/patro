import type { FirebaseOptions } from "firebase/app";

// These values only say which project the app belongs to. They are public by design: firebase/firestore.rules decides
// who may read and write what.
const PROJECT: FirebaseOptions = {
  projectId: "patro-7481f",
  appId: "1:579830819815:web:e8013f90773ee32f43ab42",
  apiKey: "AIzaSyB6DCqQOq8elCineBD3UJsk6hWIQOV-xfc",
  authDomain: "patro-7481f.firebaseapp.com",
};

/** Set VITE_FIREBASE_EMULATOR=1 to use the emulators in firebase/. No real project can start with "demo-". */
export const EMULATED = import.meta.env.VITE_FIREBASE_EMULATOR === "1";

export const CONFIG: FirebaseOptions = EMULATED
  ? { projectId: "demo-patro", apiKey: "demo", authDomain: "demo-patro.firebaseapp.com" }
  : PROJECT;
