package io.github.nepalopensystems.patro.account

import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException

/** Names the project to Google. Not a secret: Google also checks which app asks, by its signing key. */
private const val SERVER_CLIENT = "579830819815-2b5oh66m5go4pc97lr8f37cir9gua2h1.apps.googleusercontent.com"

/** Shows Google's own window over this activity. Null when the person closes it. */
suspend fun Context.askGoogle(): String? {
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(GetSignInWithGoogleOption.Builder(SERVER_CLIENT).build())
        .build()
    return try {
        val answer = CredentialManager.create(this).getCredential(this, request)
        GoogleIdTokenCredential.createFrom(answer.credential.data).idToken
    } catch (_: GetCredentialCancellationException) {
        null
    } catch (e: NoCredentialException) {
        // No Google account on this device.
        throw AccountException(Problem.NO_GOOGLE, e)
    } catch (e: GetCredentialException) {
        throw AccountException(Problem.NO_GOOGLE, e)
    } catch (e: GoogleIdTokenParsingException) {
        throw AccountException(Problem.NO_GOOGLE, e)
    }
}
