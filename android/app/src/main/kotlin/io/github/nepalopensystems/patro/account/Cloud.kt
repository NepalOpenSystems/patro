package io.github.nepalopensystems.patro.account

import io.github.nepalopensystems.patro.theme.OwnTheme
import io.github.nepalopensystems.patro.theme.PictureFile
import kotlinx.coroutines.flow.Flow

/** Why something about an account did not work, in terms a person can do something about. */
enum class Problem {
    NOT_RIGHT,
    TAKEN,

    /** The address of a Google account already has a password here. It signs in once, and Google joins it. */
    HAS_PASSWORD,
    WEAK_PASSWORD,
    BAD_EMAIL,
    NO_GOOGLE,
    OFFLINE,
    TOO_MANY,
    UNKNOWN,
}

class AccountException(val problem: Problem, cause: Throwable? = null) : Exception(problem.name, cause)

/** How an account is signed in to. */
class Login(val email: String, val hasPassword: Boolean)

/** That it is really the person who asks to delete the account. */
sealed interface Proof {
    class Password(val value: String) : Proof

    class Google(val token: String) : Proof
}

/** What the account tells this device. */
sealed interface News {
    class Settings(val fields: Map<String, Any?>) : News

    class Themes(val themes: List<OwnTheme>) : News

    /** The account was deleted, or signed out for good. */
    data object Gone : News
}

/**
 * Accounts and their data somewhere else. Functions that can fail throw [AccountException]. The saves return once a
 * change waits to be sent, which works without a network too.
 */
interface Cloud {
    /** Returns the id of the new account. */
    suspend fun signUp(email: String, password: String, language: String): String

    suspend fun signIn(email: String, password: String): String

    /** Signs in or up with what Google says about the person. True with the id when the account is new. */
    suspend fun signInWithGoogle(token: String): Pair<String, Boolean>

    suspend fun sendPasswordReset(email: String, language: String)

    /** Null if nobody is signed in any more. */
    suspend fun login(uid: String): Login?

    /** Makes sure the account's own document exists. Only right after signing in. */
    suspend fun open(uid: String)

    suspend fun settings(uid: String): Map<String, Any?>

    suspend fun themes(uid: String): List<OwnTheme>

    fun news(uid: String): Flow<News>

    suspend fun save(uid: String, changes: Map<String, Change>)

    suspend fun create(uid: String, theme: OwnTheme, picture: PictureFile?)

    /** [picture] only if it is a new one. */
    suspend fun update(uid: String, before: OwnTheme, after: OwnTheme, picture: PictureFile?)

    suspend fun delete(uid: String, theme: OwnTheme)

    suspend fun picture(uid: String, theme: OwnTheme): ByteArray?

    /** True once nothing waits to be sent, false if that takes too long. */
    suspend fun isAllSent(): Boolean

    /** Signs out and forgets everything kept on this device. */
    suspend fun leave()

    /** Checks again who it is, as deleting needs. */
    suspend fun confirm(proof: Proof)

    /** Deletes the data and then the account. Safe to run again after being cut short. */
    suspend fun deleteAccount(uid: String)
}
