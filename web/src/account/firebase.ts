import { effect, batch as together } from "@preact/signals";
import { deleteApp, type FirebaseApp, FirebaseError, initializeApp } from "firebase/app";
import {
  type Auth,
  type AuthCredential,
  AuthErrorCodes,
  browserPopupRedirectResolver,
  connectAuthEmulator,
  createUserWithEmailAndPassword,
  deleteUser,
  EmailAuthProvider,
  GoogleAuthProvider,
  indexedDBLocalPersistence,
  initializeAuth,
  linkWithCredential,
  onAuthStateChanged,
  reauthenticateWithCredential,
  reauthenticateWithPopup,
  sendEmailVerification,
  sendPasswordResetEmail,
  signInWithEmailAndPassword,
  signInWithPopup,
  signOut,
  type User,
} from "firebase/auth";
import {
  arrayRemove,
  arrayUnion,
  clearIndexedDbPersistence,
  collection,
  connectFirestoreEmulator,
  type DocumentData,
  type DocumentSnapshot,
  deleteField,
  doc,
  type Firestore,
  getDocFromServer,
  getDocsFromServer,
  initializeFirestore,
  onSnapshot,
  persistentLocalCache,
  persistentMultipleTabManager,
  type QuerySnapshot,
  serverTimestamp,
  setDoc,
  terminate,
  type WriteBatch,
  waitForPendingWrites,
  writeBatch,
} from "firebase/firestore";
import { chosen } from "../settings.ts";
import { language } from "../state.ts";
import { pictureFile, savePicture, showPicture, toCanvas } from "../theme/pictures.ts";
import { HIMAL } from "../theme/themes.ts";
import { account, setAccount } from "./account.ts";
import { CONFIG, EMULATED } from "./config.ts";
import { fileIn, pictureDocument, sharedIn, themeChange, themeDocument } from "./documents.ts";
import {
  type Changes,
  changesBetween,
  isNothing,
  join,
  leave,
  type PlaceChange,
  receive,
  release,
  type Shared,
  sharedOf,
} from "./shared.ts";

// Signing in, and keeping this device and the account the same. The settings of the app stay the source of what is on
// screen: a change is sent after it was made, and Firestore keeps it until there is a network.

interface Session {
  readonly app: FirebaseApp;
  readonly auth: Auth;
  readonly store: Firestore;
}

let session: Session | null = null;
let stop: (() => void) | null = null;

function open(): Session {
  if (session) return session;
  const app = initializeApp(CONFIG);
  const auth = initializeAuth(app, { persistence: indexedDBLocalPersistence });
  const localCache = persistentLocalCache({ tabManager: persistentMultipleTabManager() });
  const store = initializeFirestore(app, { localCache });
  if (EMULATED) {
    connectAuthEmulator(auth, "http://127.0.0.1:9099", { disableWarnings: true });
    connectFirestoreEmulator(store, "127.0.0.1", 8080);
  }
  auth.languageCode = language.peek();
  session = { app, auth, store };
  return session;
}

/** Forgets the account and everything Firestore kept of it. */
async function close(): Promise<void> {
  stop?.();
  stop = null;
  const { app, auth, store } = open();
  session = null;
  await signOut(auth).catch(() => {});
  await terminate(store);
  // Another tab may still have it open. That tab clears it when it notices.
  await clearIndexedDbPersistence(store).catch(() => {});
  await deleteApp(app);
}

const paths = (store: Firestore, uid: string) => ({
  user: doc(store, "users", uid),
  settings: doc(store, "users", uid, "settings", "shared"),
  themes: collection(store, "users", uid, "themes"),
  theme: (id: string) => doc(store, "users", uid, "themes", id),
  picture: (id: string) => doc(store, "users", uid, "pictures", id),
});

// Signing in

const hasPassword = (user: User) => user.providerData.some((it) => it.providerId === EmailAuthProvider.PROVIDER_ID);

/** Google's answer for an address that has a password, kept until that password was given once. */
let unlinked: AuthCredential | null = null;

/** Reads what the account has, adds what only this device has, and starts the sync. */
async function connect(user: User): Promise<void> {
  const { store } = open();
  const at = paths(store, user.uid);
  // Only now may the account be created. On a normal start it could bring a deleted account back.
  const existing = await getDocFromServer(at.user);
  if (!existing.exists()) await setDoc(at.user, { createdAt: serverTimestamp() });
  const [settings, themes] = await Promise.all([getDocFromServer(at.settings), getDocsFromServer(at.themes)]);
  const remote = remoteOf(settings, themes, user.uid);
  together(() => {
    setAccount({ id: user.uid, email: user.email ?? "", hasPassword: hasPassword(user), agreed: remote });
    chosen.value = join(chosen.value, remote, user.uid);
  });
  sync(user.uid);
}

async function connectOrForget(user: User): Promise<void> {
  try {
    await connect(user);
  } catch (error) {
    await close();
    throw error;
  }
}

export async function signUp(email: string, password: string): Promise<void> {
  const { user } = await createUserWithEmailAndPassword(open().auth, email, password);
  // Nobody is locked out for not confirming, so it does not matter whether this one arrives.
  sendEmailVerification(user).catch(() => {});
  await connectOrForget(user);
}

export async function signInWithPassword(email: string, password: string): Promise<void> {
  const { user } = await signInWithEmailAndPassword(open().auth, email, password);
  // From now on Google opens the same account. It is still signed in when that does not work.
  if (unlinked) await linkWithCredential(user, unlinked).catch(() => {});
  unlinked = null;
  await connectOrForget(user);
}

/** Returns the address when its account wants its password once before Google can be added to it. */
export async function signInWithGoogle(): Promise<string | null> {
  const { auth } = open();
  auth.languageCode = language.peek();
  try {
    const { user } = await signInWithPopup(auth, new GoogleAuthProvider(), browserPopupRedirectResolver);
    unlinked = null;
    await connectOrForget(user);
    return null;
  } catch (error) {
    if (!(error instanceof FirebaseError) || error.code !== AuthErrorCodes.NEED_CONFIRMATION) throw error;
    unlinked = GoogleAuthProvider.credentialFromError(error);
    const email = error.customData?.email;
    if (typeof email !== "string") throw error;
    return email;
  }
}

export async function sendNewPassword(email: string): Promise<void> {
  const { auth } = open();
  auth.languageCode = language.peek();
  await sendPasswordResetEmail(auth, email).catch((error) => {
    // An unknown address must not be told apart from a known one.
    if (error?.code !== "auth/user-not-found") throw error;
  });
}

/** Goes on after the app was opened again. */
export async function resume(): Promise<void> {
  const { value: known } = account;
  if (!known || stop) return;
  const { auth } = open();
  await auth.authStateReady();
  if (auth.currentUser?.uid !== known.id) {
    await forget();
    return;
  }
  if (known.leaving) await finishDeleting(auth.currentUser);
  else sync(known.id);
}

// Keeping the two the same

function remoteOf(settings: DocumentSnapshot, themes: QuerySnapshot, uid: string): Shared {
  const documents = themes.docs.map((it) => [it.id, it.data()] as const);
  return sharedIn(settings.data() as DocumentData | undefined, documents, uid);
}

function placesValue({ kind, ids }: Exclude<PlaceChange, { kind: "none" }>) {
  if (kind === "whole") return ids;
  return kind === "added" ? arrayUnion(...ids) : arrayRemove(...ids);
}

function sync(uid: string): void {
  if (stop) return;
  const { auth, store } = open();
  const at = paths(store, uid);
  /** Writes that the server has not answered yet. */
  let unanswered = 0;
  let isSending = false;
  let settings: DocumentSnapshot | null = null;
  let themes: QuerySnapshot | null = null;
  const pictures = new Map<string, DocumentData | null>();

  const agreed = () => account.peek()?.agreed;
  const changes = (): Changes | null => {
    const before = agreed();
    return before ? changesBetween(before, sharedOf(chosen.peek(), uid)) : null;
  };
  const agree = (to: Shared) => {
    const { value } = account;
    if (value?.id === uid) setAccount({ ...value, agreed: to });
  };

  function commit(write: (it: WriteBatch) => void): void {
    const it = writeBatch(store);
    write(it);
    unanswered++;
    it.commit()
      // What was refused is undone by the next snapshot. An edit of a theme that is gone is let go that way too.
      .catch((error) => (error?.code === "permission-denied" ? checkAccount() : undefined))
      .finally(() => {
        unanswered--;
        take();
      });
  }

  function writeSettings(it: WriteBatch, { fields, places }: Changes): void {
    const values = Object.fromEntries([...fields].map(([name, value]) => [name, value ?? deleteField()]));
    const list = places.kind === "none" ? {} : { places: placesValue(places) };
    it.set(at.settings, { ...values, ...list, updatedAt: serverTimestamp() }, { merge: true });
  }

  function write(all: Changes): void {
    const { fields, places, added, edited, removed } = all;
    const before = agreed();
    const removedInUse = removed.find((it) => it.id === before?.fields.theme && fields.get("theme") === HIMAL.id);
    if (!removedInUse && fields.size + (places.kind === "none" ? 0 : 1) > 0) commit((it) => writeSettings(it, all));
    // One batch for each theme, so that one that is refused does not hold back the others.
    for (const theme of added) {
      const picture = theme.art && pictures.get(theme.art.picture);
      commit((it) => {
        it.set(at.theme(theme.id), themeDocument(theme, !!picture));
        if (picture) it.set(at.picture(theme.id), picture);
      });
    }
    for (const edit of edited) {
      const { after, before: was } = edit;
      const isNew = after.art !== null && after.art.picture !== was.art?.picture;
      const picture = isNew && after.art ? pictures.get(after.art.picture) : null;
      commit((it) => {
        it.update(at.theme(after.id), themeChange(edit, !!picture));
        if (picture) it.set(at.picture(after.id), picture);
        else if (was.art && (!after.art || isNew)) it.delete(at.picture(after.id));
      });
    }
    for (const theme of removed) {
      commit((it) => {
        it.delete(at.theme(theme.id));
        it.delete(at.picture(theme.id));
        if (theme === removedInUse) writeSettings(it, all);
      });
    }
  }

  /** The pictures a change needs that are not ready to send. */
  const missingPictures = ({ added, edited }: Changes) =>
    [...added, ...edited.filter((it) => it.before.art?.picture !== it.after.art?.picture).map((it) => it.after)]
      .flatMap((it) => it.art?.picture ?? [])
      .filter((it) => !pictures.has(it));

  async function send(): Promise<void> {
    if (isSending) return;
    isSending = true;
    try {
      for (let all = changes(); all && !isNothing(all); all = changes()) {
        const missing = missingPictures(all);
        if (missing.length > 0) {
          for (const id of missing) pictures.set(id, await pictureDocument(id).catch(() => null));
          if (!stop) return;
          continue; // More may have changed in the meantime.
        }
        write(all);
        pictures.clear();
        const { value } = chosen;
        agree(sharedOf(value, uid));
        // A theme made while signed in belongs to the account from now on.
        const ownThemes = value.ownThemes?.map((it) => (it.account ? it : { ...it, account: uid }));
        if (ownThemes) chosen.value = { ...value, ownThemes };
      }
    } finally {
      isSending = false;
    }
  }

  /** Takes in what the server has, once it has answered everything this device sent. */
  async function take(): Promise<void> {
    if (!stop || !settings || !themes || unanswered > 0) return;
    if ([settings.metadata, themes.metadata].some((it) => it.fromCache || it.hasPendingWrites)) return;
    const before = agreed();
    if (!before) return;
    const remote = remoteOf(settings, themes, uid);
    // Settings do not vanish by themselves: perhaps the account was deleted on another device.
    const lost = !settings.exists() && (before.places !== null || Object.keys(before.fields).length > 0);
    if ((lost || remote.themes.length < before.themes.length) && !(await checkAccount())) return;
    if (!stop || unanswered > 0) return;
    together(() => {
      chosen.value = receive(chosen.value, agreed() ?? before, remote, uid);
      agree(remote);
    });
    for (const { id, art } of remote.themes) if (art) fetchPicture(id, art.picture).catch(() => {});
  }

  const fetching = new Set<string>();
  async function fetchPicture(theme: string, version: string): Promise<void> {
    if (fetching.has(version) || (await pictureFile(version))) return;
    fetching.add(version);
    try {
      const file = fileIn((await getDocFromServer(at.picture(theme))).data(), version);
      if (!file) return;
      const bitmap = await createImageBitmap(file);
      showPicture(version, toCanvas(bitmap, bitmap.width, bitmap.height));
      bitmap.close();
      await savePicture(version, file);
    } finally {
      fetching.delete(version);
    }
  }

  /** Whether the account is still there. When another device deleted it, this one signs out. */
  async function checkAccount(): Promise<boolean> {
    const user = await getDocFromServer(at.user).catch(() => null);
    if (!user || user.exists()) return true;
    if (stop) await forget();
    return false;
  }

  const unsubscribe = [
    onSnapshot(
      at.settings,
      { includeMetadataChanges: true },
      (it) => {
        settings = it;
        take();
      },
      () => checkAccount(),
    ),
    onSnapshot(
      at.themes,
      { includeMetadataChanges: true },
      (it) => {
        themes = it;
        take();
      },
      () => checkAccount(),
    ),
    onAuthStateChanged(auth, (user) => {
      if (!user && stop) forget(); // Signed out in another tab, or the account is gone.
    }),
  ];
  stop = () => {
    for (const it of unsubscribe) it();
    stopSending();
  };
  const stopSending = effect(() => {
    chosen.value;
    send();
  });
}

// Leaving

/** Signs out here and takes the account's themes along. */
async function forget(): Promise<void> {
  const { value: known } = account;
  stop?.();
  stop = null;
  if (known) {
    together(() => {
      setAccount(null);
      chosen.value = leave(chosen.value, known.id);
    });
  }
  await close();
}

const PATIENCE = 5000;

/** Whether everything has reached the server. It does not wait long. */
async function isAllSent(): Promise<boolean> {
  const waiting = waitForPendingWrites(open().store).then(() => true);
  const enough = new Promise<false>((done) => setTimeout(() => done(false), navigator.onLine ? PATIENCE : 0));
  return Promise.race([waiting, enough]);
}

/** Signs out, unless something was not sent and would be lost. Then it says so by returning false. */
export async function leaveAccount(evenIfLost: boolean): Promise<boolean> {
  await resume();
  if (!evenIfLost && !(await isAllSent())) return false;
  await forget();
  return true;
}

/** A batch may only look at so many other documents. */
const THEMES_AT_ONCE = 8;

/** Without a password, Google asks again who it is. */
export async function deleteAccount(password: string | null): Promise<void> {
  const { auth } = open();
  await auth.authStateReady();
  const { currentUser: user } = auth;
  const { value: known } = account;
  if (!user?.email || !known) throw new Error("Nobody is signed in");
  if (password === null) await reauthenticateWithPopup(user, new GoogleAuthProvider(), browserPopupRedirectResolver);
  else await reauthenticateWithCredential(user, EmailAuthProvider.credential(user.email, password));
  stop?.();
  stop = null;
  setAccount({ ...known, leaving: true });
  await finishDeleting(user);
}

/** Every step can be repeated, so a deletion that was cut short goes on from here. */
async function finishDeleting(user: User): Promise<void> {
  const { store } = open();
  const at = paths(store, user.uid);
  // Without this document no device can save anything any more.
  await writeBatch(store).delete(at.settings).delete(at.user).commit();
  const { docs } = await getDocsFromServer(at.themes);
  for (let i = 0; i < docs.length; i += THEMES_AT_ONCE) {
    const some = writeBatch(store);
    for (const { id } of docs.slice(i, i + THEMES_AT_ONCE)) some.delete(at.theme(id)).delete(at.picture(id));
    await some.commit();
  }
  await deleteUser(user);
  together(() => {
    setAccount(null);
    chosen.value = release(chosen.value, user.uid);
  });
  await close();
}
