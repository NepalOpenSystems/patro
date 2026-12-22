package io.github.nepalopensystems.patro.account

import android.content.Context
import com.google.android.gms.tasks.Task
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseException
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseOptions
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.AuthCredential
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.Blob
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.QuerySnapshot
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.WriteBatch
import io.github.nepalopensystems.patro.BuildConfig
import io.github.nepalopensystems.patro.theme.OwnTheme
import io.github.nepalopensystems.patro.theme.PictureFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException

/**
 * Accounts and their data in Firebase, as firebase/CONTRACT.md describes them. Firebase starts the first time something
 * here is called, away from the main thread, so that it costs nothing while nobody is signed in.
 */
class FirebaseCloud(private val context: Context) : Cloud {
    private val app by lazy {
        FirebaseApp.getApps(context).firstOrNull() ?: FirebaseApp.initializeApp(context, ProjectOptions)
    }

    private val auth by lazy {
        FirebaseAuth.getInstance(app).apply { if (Emulators.isNotEmpty()) useEmulator(Emulators, 9099) }
    }

    /** Asked for each time, since leaving an account closes it for good. */
    private fun store(): FirebaseFirestore = FirebaseFirestore.getInstance(app).apply {
        if (Emulators.isNotEmpty() && firestoreSettings.host != "$Emulators:8080") useEmulator(Emulators, 8080)
    }

    private fun user(uid: String) = store().collection("users").document(uid)

    private fun settingsOf(uid: String) = user(uid).collection("settings").document("shared")

    private fun themeOf(uid: String, id: String) = user(uid).collection("themes").document(id)

    private fun pictureOf(uid: String, id: String) = user(uid).collection("pictures").document(id)

    override suspend fun signUp(email: String, password: String, language: String): String = attempt {
        auth.setLanguageCode(language)
        val user = checkNotNull(auth.createUserWithEmailAndPassword(email, password).await().user)
        // Nobody has to wait for this message, or to answer it.
        user.sendEmailVerification()
        user.uid
    }

    override suspend fun signIn(email: String, password: String): String = attempt {
        val user = checkNotNull(auth.signInWithEmailAndPassword(email, password).await().user)
        google?.let { user.linkWithCredential(it) }
        google = null
        user.uid
    }

    /** A Google account that waits to join one with a password. */
    private var google: AuthCredential? = null

    override suspend fun signInWithGoogle(token: String): Pair<String, Boolean> = attempt {
        val credential = GoogleAuthProvider.getCredential(token, null)
        try {
            val result = auth.signInWithCredential(credential).await()
            checkNotNull(result.user).uid to (result.additionalUserInfo?.isNewUser == true)
        } catch (e: FirebaseAuthUserCollisionException) {
            google = credential
            throw AccountException(Problem.HAS_PASSWORD, e)
        }
    }

    override suspend fun sendPasswordReset(email: String, language: String): Unit = attempt {
        auth.setLanguageCode(language)
        try {
            auth.sendPasswordResetEmail(email).await()
        } catch (_: FirebaseAuthInvalidUserException) {
            // Whether an address has an account is nobody else's business.
        }
    }

    override suspend fun login(uid: String): Login? = attempt {
        auth.currentUser?.takeIf { it.uid == uid }?.let { user ->
            Login(user.email.orEmpty(), user.providerData.any { it.providerId == EmailAuthProvider.PROVIDER_ID })
        }
    }

    override suspend fun open(uid: String): Unit = attempt {
        val account = user(uid)
        if (!account.get(Source.SERVER).await().exists()) {
            account.set(mapOf("createdAt" to FieldValue.serverTimestamp())).await()
        }
    }

    override suspend fun settings(uid: String): Map<String, Any?> = attempt {
        settingsOf(uid).get(Source.SERVER).await().data.orEmpty()
    }

    override suspend fun themes(uid: String): List<OwnTheme> = attempt {
        user(uid).collection("themes").get(Source.SERVER).await().toThemes(uid)
    }

    override fun news(uid: String): Flow<News> = flow {
        // Starts Firebase away from the main thread.
        attempt { store() }
        emitAll(listen(uid))
    }

    private fun listen(uid: String): Flow<News> = callbackFlow {
        // The device has its own copy already, so only what the server confirms is news.
        val account = user(uid).addSnapshotListener(MetadataChanges.INCLUDE) { found, error ->
            if (error?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) trySend(News.Gone)
            if (found != null && !found.metadata.isFromCache && !found.exists()) trySend(News.Gone)
        }
        val settings = settingsOf(uid).addSnapshotListener(MetadataChanges.INCLUDE) { found, _ ->
            if (found != null && !found.metadata.isFromCache && found.exists()) {
                trySend(News.Settings(found.data.orEmpty()))
            }
        }
        val themes = user(uid).collection("themes").addSnapshotListener(MetadataChanges.INCLUDE) { found, _ ->
            if (found != null && !found.metadata.isFromCache) trySend(News.Themes(found.toThemes(uid)))
        }
        awaitClose {
            account.remove()
            settings.remove()
            themes.remove()
        }
    }

    override suspend fun save(uid: String, changes: Map<String, Change>): Unit = attempt {
        val fields = changes.mapValues { (_, change) ->
            when (change) {
                is Change.Put -> change.value
                Change.Clear -> FieldValue.delete()
                is Change.Add -> FieldValue.arrayUnion(change.place)
                is Change.Remove -> FieldValue.arrayRemove(change.place)
            }
        }
        settingsOf(uid).set(fields + Now, SetOptions.merge())
    }

    override suspend fun create(uid: String, theme: OwnTheme, picture: PictureFile?): Unit = attempt {
        // Without its file a picture cannot be shared, but the theme still can.
        val fields = (if (picture == null) theme.copy(picture = null) else theme).fields()
        store().runBatch {
            it.set(themeOf(uid, theme.id), fields + Now + ("createdAt" to FieldValue.serverTimestamp()))
            if (picture != null) it.setPicture(pictureOf(uid, theme.id), picture)
        }
    }

    override suspend fun update(uid: String, before: OwnTheme, after: OwnTheme, picture: PictureFile?): Unit = attempt {
        val fields = after.changedFields(before)
        if (fields.isEmpty()) return@attempt
        store().runBatch {
            it.update(themeOf(uid, after.id), fields.mapValues { (_, value) -> value ?: FieldValue.delete() } + Now)
            if (picture != null) it.setPicture(pictureOf(uid, after.id), picture)
            if (before.picture != null && after.picture == null) it.delete(pictureOf(uid, after.id))
        }
    }

    private fun WriteBatch.setPicture(at: DocumentReference, picture: PictureFile) {
        set(
            at,
            mapOf(
                "version" to picture.version,
                "type" to picture.type,
                "width" to picture.width,
                "height" to picture.height,
                "data" to Blob.fromBytes(picture.bytes),
            ) + Now,
        )
    }

    override suspend fun delete(uid: String, theme: OwnTheme): Unit = attempt { deleteThemes(uid, listOf(theme.id)) }

    private fun deleteThemes(uid: String, ids: List<String>): Task<Void> = store().runBatch {
        for (id in ids) {
            it.delete(themeOf(uid, id))
            it.delete(pictureOf(uid, id))
        }
    }

    override suspend fun picture(uid: String, theme: OwnTheme): ByteArray? = attempt {
        val found = pictureOf(uid, theme.id).get(Source.SERVER).await()
        found.getBlob("data")?.toBytes()?.takeIf { found.getString("version") == theme.picture }
    }

    override suspend fun isAllSent(): Boolean = attempt {
        withTimeoutOrNull(PATIENCE) {
            store().waitForPendingWrites().await()
            true
        } ?: false
    }

    override suspend fun leave(): Unit = attempt {
        auth.signOut()
        val store = store()
        store.terminate().await()
        store.clearPersistence().await()
    }

    override suspend fun confirm(proof: Proof): Unit = attempt {
        val user = auth.currentUser ?: throw AccountException(Problem.NOT_RIGHT)
        val credential = when (proof) {
            is Proof.Password -> EmailAuthProvider.getCredential(user.email.orEmpty(), proof.value)
            is Proof.Google -> GoogleAuthProvider.getCredential(proof.token, null)
        }
        user.reauthenticate(credential).await()
    }

    override suspend fun deleteAccount(uid: String): Unit = attempt {
        // Once the account's own document is gone, no device can save anything more.
        store().runBatch {
            it.delete(settingsOf(uid))
            it.delete(user(uid))
        }.await()
        val themes = user(uid).collection("themes").get(Source.SERVER).await()
        for (some in themes.map { it.id }.chunked(THEMES_AT_ONCE)) deleteThemes(uid, some).await()
        auth.currentUser?.delete()?.await()
    }

    private suspend fun <T> attempt(block: suspend () -> T): T = withContext(Dispatchers.Default) {
        try {
            block()
        } catch (e: FirebaseException) {
            throw AccountException(problemIn(e), e)
        } catch (e: IOException) {
            throw AccountException(Problem.OFFLINE, e)
        }
    }

    private companion object {
        const val PATIENCE = 5_000L
        const val THEMES_AT_ONCE = 8

        /** The host of the emulators, for a debug build made with -PfirebaseEmulators=127.0.0.1 and adb reverse. */
        val Emulators: String = BuildConfig.FIREBASE_EMULATORS

        val Now = mapOf("updatedAt" to FieldValue.serverTimestamp())

        /** These name the project and are no secret: firestore.rules is what protects the data. */
        val ProjectOptions: FirebaseOptions = FirebaseOptions.Builder()
            .setProjectId(if (Emulators.isEmpty()) "patro-7481f" else "demo-patro")
            .setApplicationId("1:579830819815:android:b433f5926b7ee23143ab42")
            .setApiKey("AIzaSyCnFaAhXdWSrg6pJPdiPmcMFEo843F0ykU")
            .build()
    }
}

private fun QuerySnapshot.toThemes(owner: String): List<OwnTheme> =
    sortedByDescending { it.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        .mapNotNull { ownTheme(it.id, owner, it.data) }

private fun problemIn(e: FirebaseException): Problem = when (e) {
    is FirebaseNetworkException -> Problem.OFFLINE
    is FirebaseTooManyRequestsException -> Problem.TOO_MANY
    is FirebaseAuthWeakPasswordException -> Problem.WEAK_PASSWORD
    is FirebaseAuthUserCollisionException -> Problem.TAKEN
    is FirebaseAuthInvalidUserException -> Problem.NOT_RIGHT
    is FirebaseAuthInvalidCredentialsException -> if (e.isBadEmail) Problem.BAD_EMAIL else Problem.NOT_RIGHT
    is FirebaseFirestoreException -> if (e.isOffline) Problem.OFFLINE else Problem.UNKNOWN
    else -> Problem.UNKNOWN
}

private val FirebaseAuthException.isBadEmail get() = errorCode == "ERROR_INVALID_EMAIL"

private val FirebaseFirestoreException.isOffline get() = code == FirebaseFirestoreException.Code.UNAVAILABLE
