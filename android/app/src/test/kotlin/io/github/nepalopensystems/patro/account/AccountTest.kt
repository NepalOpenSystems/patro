package io.github.nepalopensystems.patro.account

import io.github.nepalopensystems.patro.data.Settings
import io.github.nepalopensystems.patro.theme.OwnTheme
import io.github.nepalopensystems.patro.theme.PictureFile
import io.github.nepalopensystems.patro.theme.ThemeShelf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

private const val EMAIL = "sita@example.com"
private const val PASSWORD = "namaste-123"

class AccountTest {
    private val cloud = FakeCloud()
    private val device = FakeDevice(Settings(theme = "phewa", chosen = setOf("theme")))
    private val mine = OwnTheme("theme-0001", "Gaun", 22, true)
    private val shelf = ThemeShelf(listOf(mine))
    private var kept: SignedIn? = null
    private val account =
        Account(cloud, null, device, shelf, CoroutineScope(Dispatchers.Unconfined)) { kept = it }

    @Test
    fun `signing up takes along what is on the device`() {
        var wasNew = false
        account.signUp(EMAIL, PASSWORD) { wasNew = it }

        assertTrue(wasNew)
        assertTrue(account.isSignedIn)
        assertEquals("phewa", cloud.settings["theme"])
        assertEquals(listOf(mine.copy(owner = "me")), cloud.themes)
        assertEquals(cloud.themes, shelf.own)
        assertEquals(SignedIn("me"), kept)
    }

    @Test
    fun `signing up again signs in`() {
        cloud.password = PASSWORD
        var wasNew = true
        account.signUp(EMAIL, PASSWORD) { wasNew = it }

        assertFalse(wasNew)
        assertTrue(account.isSignedIn)
    }

    @Test
    fun `a taken address with another password says so`() {
        cloud.password = "something else"
        account.signUp(EMAIL, PASSWORD) { }

        assertEquals(Problem.TAKEN, account.problem)
        assertFalse(account.isSignedIn)
    }

    @Test
    fun `nothing is asked of the server about a bad address or a short password`() {
        account.signUp("sita", PASSWORD) { }
        assertEquals(Problem.BAD_EMAIL, account.problem)
        account.signUp(EMAIL, "short") { }
        assertEquals(Problem.WEAK_PASSWORD, account.problem)
        assertEquals(0, cloud.calls)
    }

    @Test
    fun `closing Google's window changes nothing`() {
        account.signInWithGoogle({ null }) { }

        assertFalse(account.isBusy || account.isSignedIn || account.problem != null)
    }

    @Test
    fun `a first meeting that fails signs out again`() {
        cloud.failure = Problem.OFFLINE
        account.signUp(EMAIL, PASSWORD) { }

        assertEquals(Problem.OFFLINE, account.problem)
        assertFalse(account.isSignedIn)
        assertTrue(cloud.hasLeft)
        assertEquals(listOf(mine), shelf.own)
    }

    @Test
    fun `changes are sent, but not what comes from the account`() {
        account.signUp(EMAIL, PASSWORD) { }
        shelf.remove(mine.id)
        assertTrue(cloud.themes.isEmpty())

        shelf.put(mine)
        assertEquals("me", cloud.themes.single().owner)

        shelf.receive(emptyList())
        assertEquals(1, cloud.themes.size)
    }

    @Test
    fun `signing out takes the account's themes off the device`() {
        account.signUp(EMAIL, PASSWORD) { }
        device.settings = device.settings.copy(theme = mine.id)
        account.signOut { }

        assertFalse(account.isSignedIn)
        assertTrue(shelf.own.isEmpty())
        assertEquals("himal", device.settings.theme)
        assertEquals(null, kept)
    }

    @Test
    fun `signing out stops at changes that were not sent`() {
        account.signUp(EMAIL, PASSWORD) { }
        cloud.isSent = false
        account.signOut { }
        assertTrue(account.hasUnsent && account.isSignedIn)

        account.signOut(evenUnsent = true) { }
        assertFalse(account.isSignedIn)
    }

    @Test
    fun `deleting keeps everything on the device`() {
        account.signUp(EMAIL, PASSWORD) { }
        account.delete({ Proof.Password(PASSWORD) }) { }

        assertTrue(cloud.isDeleted)
        assertFalse(account.isSignedIn)
        assertEquals(listOf(mine), shelf.own)
    }

    @Test
    fun `a deletion that is cut short can be finished`() {
        account.signUp(EMAIL, PASSWORD) { }
        cloud.failure = Problem.OFFLINE
        account.delete({ Proof.Password(PASSWORD) }) { }
        assertTrue(account.isLeaving)
        assertEquals(SignedIn("me", isLeaving = true), kept)

        cloud.failure = null
        account.delete({ Proof.Password(PASSWORD) }) { }
        assertFalse(account.isSignedIn)
    }

    @Test
    fun `a wrong password deletes nothing`() {
        account.signUp(EMAIL, PASSWORD) { }
        account.delete({ Proof.Password("wrong") }) { }

        assertEquals(Problem.NOT_RIGHT, account.problem)
        assertFalse(account.isLeaving || cloud.isDeleted)
    }
}

private class FakeDevice(override var settings: Settings) : SettingsHolder {
    override fun receive(settings: Settings) {
        this.settings = settings
    }
}

/** One account, "me", in memory. [failure] makes its data unreachable. */
private class FakeCloud : Cloud {
    var password: String? = null
    var failure: Problem? = null
    var isSent = true
    var calls = 0
    var hasLeft = false
    var isDeleted = false
    val settings = mutableMapOf<String, Any?>()
    val themes = mutableListOf<OwnTheme>()

    override suspend fun signUp(email: String, password: String, language: String): String {
        calls++
        if (this.password != null) throw AccountException(Problem.TAKEN)
        this.password = password
        return "me"
    }

    override suspend fun signIn(email: String, password: String): String {
        calls++
        if (this.password != password) throw AccountException(Problem.NOT_RIGHT)
        return "me"
    }

    override suspend fun signInWithGoogle(token: String) = "me" to true

    override suspend fun sendPasswordReset(email: String, language: String) = Unit

    override suspend fun login(uid: String) = Login(EMAIL, hasPassword = true)

    override suspend fun open(uid: String) = failure?.let { throw AccountException(it) } ?: Unit

    override suspend fun settings(uid: String): Map<String, Any?> = settings

    override suspend fun themes(uid: String): List<OwnTheme> = themes.toList()

    override fun news(uid: String): Flow<News> = emptyFlow()

    override suspend fun save(uid: String, changes: Map<String, Change>) {
        for ((name, change) in changes) settings[name] = (change as Change.Put).value
    }

    override suspend fun create(uid: String, theme: OwnTheme, picture: PictureFile?) {
        themes.add(0, theme)
    }

    override suspend fun update(uid: String, before: OwnTheme, after: OwnTheme, picture: PictureFile?) {
        themes.replaceAll { if (it.id == after.id) after else it }
    }

    override suspend fun delete(uid: String, theme: OwnTheme) {
        themes.removeAll { it.id == theme.id }
    }

    override suspend fun picture(uid: String, theme: OwnTheme): ByteArray? = null

    override suspend fun isAllSent() = isSent

    override suspend fun leave() {
        hasLeft = true
    }

    override suspend fun confirm(proof: Proof) {
        if ((proof as Proof.Password).value != password) throw AccountException(Problem.NOT_RIGHT)
    }

    override suspend fun deleteAccount(uid: String) {
        open(uid)
        isDeleted = true
    }
}
