package io.github.nepalopensystems.patro.account

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import io.github.nepalopensystems.patro.calendar.Language
import io.github.nepalopensystems.patro.data.Settings
import io.github.nepalopensystems.patro.theme.MAX_OWN_THEMES
import io.github.nepalopensystems.patro.theme.OwnTheme
import io.github.nepalopensystems.patro.theme.ThemeShelf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/** Who is signed in on this device. [isLeaving] is set while the account is being deleted. */
data class SignedIn(val uid: String, val isLeaving: Boolean = false)

/** The settings of the device, which the account is a copy of. */
interface SettingsHolder {
    val settings: Settings

    /** Takes settings that come from the account, and does not send them back. */
    fun receive(settings: Settings)
}

/**
 * The person's account, for the screens. Nothing here is needed to use Patro: without an account, or without a network,
 * every change is made on the device first and at once.
 */
@Stable
class Account(
    private val cloud: Cloud?,
    signedIn: SignedIn?,
    private val device: SettingsHolder,
    private val themes: ThemeShelf,
    private val scope: CoroutineScope,
    private val onSignedIn: (SignedIn?) -> Unit = {},
) {
    private var user by mutableStateOf(signedIn)

    val canSignUp: Boolean get() = cloud != null
    val isSignedIn: Boolean get() = user != null

    /** Deleting was cut short, and needs the password once more. */
    val isLeaving: Boolean get() = user?.isLeaving == true

    var login by mutableStateOf<Login?>(null)
        private set

    /** Something is being asked of the server that the person waits for. */
    var isBusy by mutableStateOf(false)
        private set
    var problem by mutableStateOf<Problem?>(null)

    /** Changes that have not reached the account stood in the way of signing out. */
    var hasUnsent by mutableStateOf(false)

    /** Changes on their way out, in the order they were made. */
    private val outbox = Channel<suspend (Cloud, String) -> Unit>(Channel.UNLIMITED)

    init {
        themes.owner = signedIn?.uid
        themes.onChange = ::themeChanged
        if (cloud != null) {
            scope.launch {
                for (send in outbox) {
                    val uid = user?.takeIf { !it.isLeaving }?.uid ?: continue
                    try {
                        send(cloud, uid)
                    } catch (_: AccountException) {
                        // The device keeps its change, and the next news from the account settles it.
                    }
                }
            }
        }
    }

    // What the person changed

    internal fun settingsChanged(before: Settings, after: Settings) {
        if (user == null) return
        val changes = changes(before, after)
        if (changes.isNotEmpty()) outbox.trySend { cloud, uid -> cloud.save(uid, changes) }
    }

    private fun themeChanged(before: OwnTheme?, after: OwnTheme?) {
        val owner = user?.uid ?: return
        if ((after ?: before)?.owner != owner) return
        outbox.trySend { cloud, uid ->
            when {
                after == null -> if (before != null) cloud.delete(uid, before)

                before == null -> cloud.create(uid, after, after.picture?.let { themes.file(it) })

                else -> {
                    val isNew = after.picture != null && after.picture != before.picture
                    cloud.update(uid, before, after, if (isNew) themes.file(after.picture) else null)
                }
            }
        }
    }

    // What the account tells

    /** Follows the account for as long as it runs, which is while the app is on screen. */
    suspend fun follow() {
        if (cloud == null) return
        snapshotFlow { user }.collectLatest { signedIn ->
            if (signedIn == null) return@collectLatest
            login = cloud.login(signedIn.uid) ?: return@collectLatest forget(keepThemes = signedIn.isLeaving)
            if (signedIn.isLeaving) return@collectLatest
            cloud.news(signedIn.uid).collect { news ->
                when (news) {
                    is News.Settings -> device.receive(device.settings.receive(news.fields))

                    is News.Themes -> {
                        themes.receive(news.themes + themes.own.filter { it.owner == null })
                        scope.launch { fetchPictures(cloud, signedIn.uid) }
                    }

                    News.Gone -> {
                        cloud.leave()
                        forget(keepThemes = false)
                    }
                }
            }
        }
    }

    private var isFetching = false

    /** Gets the pictures this device does not have yet, the one of the theme in use first. */
    private suspend fun fetchPictures(cloud: Cloud, uid: String) {
        if (isFetching) return
        isFetching = true
        try {
            val tried = HashSet<String>()
            while (user?.uid == uid) {
                val next = themes.own
                    .filter { it.owner == uid && it.picture != null && it.picture !in tried }
                    .sortedByDescending { it.id == device.settings.theme }
                    .firstOrNull { !themes.hasFile(it.picture.orEmpty()) }
                    ?: break
                val version = next.picture ?: break
                tried += version
                val bytes = cloud.picture(uid, next) ?: continue
                themes.arrived(version, bytes)
                if (next.id == device.settings.theme) themes.prepare(next.id)
            }
        } catch (_: AccountException) {
            // Without a network the pictures come the next time the account has news.
        } finally {
            isFetching = false
        }
    }

    // What the person asks for

    /** An address that already has an account signs in instead, if the password is right. */
    fun signUp(email: String, password: String, onDone: (isNew: Boolean) -> Unit) = ask { cloud ->
        check(email, password)
        var isNew = true
        val uid = try {
            cloud.signUp(email.trim(), password, languageCode)
        } catch (taken: AccountException) {
            if (taken.problem != Problem.TAKEN) throw taken
            isNew = false
            try {
                cloud.signIn(email.trim(), password)
            } catch (wrong: AccountException) {
                throw if (wrong.problem == Problem.NOT_RIGHT) taken else wrong
            }
        }
        meet(cloud, uid)
        onDone(isNew)
    }

    fun signIn(email: String, password: String, onDone: () -> Unit) = ask { cloud ->
        check(email, password = null)
        meet(cloud, cloud.signIn(email.trim(), password))
        onDone()
    }

    /** [token] asks Google who the person is. Null when they changed their mind. */
    fun signInWithGoogle(token: suspend () -> String?, onDone: (isNew: Boolean) -> Unit) = ask { cloud ->
        val (uid, isNew) = cloud.signInWithGoogle(token() ?: return@ask)
        meet(cloud, uid)
        onDone(isNew)
    }

    fun sendPasswordReset(email: String, onDone: () -> Unit) = ask { cloud ->
        check(email, password = null)
        cloud.sendPasswordReset(email.trim(), languageCode)
        onDone()
    }

    /** Stops at changes that were not sent yet, unless [evenUnsent]. */
    fun signOut(evenUnsent: Boolean = false, onDone: () -> Unit) = ask { cloud ->
        if (!evenUnsent && !cloud.isAllSent()) {
            hasUnsent = true
            return@ask
        }
        cloud.leave()
        forget(keepThemes = false)
        onDone()
    }

    /** What is on this device stays, and belongs to nobody. */
    fun delete(proof: suspend () -> Proof?, onDone: () -> Unit) = ask { cloud ->
        val uid = user?.uid ?: return@ask
        cloud.confirm(proof() ?: return@ask)
        become(SignedIn(uid, isLeaving = true))
        cloud.deleteAccount(uid)
        cloud.leave()
        forget(keepThemes = true)
        onDone()
    }

    private val languageCode get() = if (device.settings.language == Language.NEPALI) "ne" else "en"

    private fun check(email: String, password: String?) {
        if (!Email.matches(email.trim())) throw AccountException(Problem.BAD_EMAIL)
        if (password != null && password.length < SHORTEST_PASSWORD) throw AccountException(Problem.WEAK_PASSWORD)
    }

    private fun ask(block: suspend (Cloud) -> Unit) {
        if (cloud == null || isBusy) return
        isBusy = true
        problem = null
        hasUnsent = false
        scope.launch {
            try {
                block(cloud)
            } catch (e: AccountException) {
                problem = e.problem
            } finally {
                isBusy = false
            }
        }
    }

    /** The first meeting of this device and the account: what the account has wins, what only the device has is added. */
    private suspend fun meet(cloud: Cloud, uid: String) = try {
        merge(cloud, uid)
    } catch (e: AccountException) {
        cloud.leave()
        throw e
    }

    private suspend fun merge(cloud: Cloud, uid: String) {
        cloud.open(uid)
        val remote = cloud.settings(uid)
        val theirs = cloud.themes(uid)
        val (settings, missing) = device.settings.meet(remote)
        if (missing.isNotEmpty()) cloud.save(uid, missing.mapValues { Change.Put(it.value) })
        val known = theirs.mapTo(HashSet()) { it.id }
        // More than an account can hold stay on this device alone.
        val (mine, left) = themes.own.filter { it.owner == null && it.id !in known }
            .withIndex().partition { it.index < MAX_OWN_THEMES - theirs.size }
            .let { (fit, rest) -> fit.map { it.value.copy(owner = uid) } to rest.map { it.value } }
        for (theme in mine.asReversed()) cloud.create(uid, theme, theme.picture?.let { themes.file(it) })
        themes.receive(mine + theirs + left)
        become(SignedIn(uid))
        device.receive(settings)
        themes.prepare(settings.theme)
    }

    private fun become(signedIn: SignedIn?) {
        user = signedIn
        themes.owner = signedIn?.uid
        onSignedIn(signedIn)
    }

    private fun forget(keepThemes: Boolean) {
        val left = if (keepThemes) themes.own.map { it.copy(owner = null) } else themes.own.filter { it.owner == null }
        val settings = device.settings
        val isLosing = themes.find(settings.theme) != null && left.none { it.id == settings.theme }
        become(null)
        login = null
        themes.receive(left)
        if (isLosing) device.receive(settings.copy(theme = Settings().theme))
    }

    companion object {
        const val SHORTEST_PASSWORD = 8
        private val Email = Regex("[^\\s@]+@[^\\s@]+\\.[^\\s@]+")
    }
}
