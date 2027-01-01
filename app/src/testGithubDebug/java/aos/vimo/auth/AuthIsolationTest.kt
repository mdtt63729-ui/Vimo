package aos.vimo.auth

import aos.vimo.BuildConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class AuthIsolationTest {
    @Test
    fun `the github build carries no sign-in code`() {
        for (name in listOf(
            "aos.vimo.auth.session.SessionManager",
            "aos.vimo.auth.store.KeystoreSessionStore",
            "aos.vimo.auth.account.YouTubeAccounts",
        )) {
            assertThrows(name, ClassNotFoundException::class.java) { Class.forName(name) }
        }
    }

    @Test
    fun `the github build is not the auth build`() {
        assertEquals("github", BuildConfig.FLAVOR)
    }
}
