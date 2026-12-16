package com.example.meditrack.auth

import org.junit.Assert.*
import org.junit.Test

class UserSessionTest {
    private class MemorySessionStore(initial: SignedInUser? = null) : AuthSessionStore {
        var saved: SignedInUser? = initial
        override fun load(): SignedInUser? = saved
        override fun save(user: SignedInUser) { saved = user }
        override fun clear() { saved = null }
    }

    @Test
    fun displayNameIsDerivedCleanlyFromEmailWhenMissing() {
        assertEquals("Jeremis7 Lng", displayNameFromEmail("jeremis7.lng@gmail.com"))
        assertEquals("Yoga Pratama", displayNameFromEmail("yoga_pratama@student.machung.ac.id"))
        assertEquals("User", displayNameFromEmail("user@gmail.com"))
    }

    @Test
    fun signInPersistsSessionForOfflineRelaunchAndSignOutClearsIt() {
        val store = MemorySessionStore()
        val firstLaunch = UserSessionManager(store)
        assertNull(firstLaunch.user.value)

        val user = firstLaunch.signIn(email = "  mahasiswa@gmail.com ", displayName = null, nowMillis = 1234L)
        assertEquals("mahasiswa@gmail.com", user.email)
        assertEquals("Mahasiswa", user.displayName)
        assertEquals(AuthProvider.GOOGLE, user.provider)
        assertEquals("M", user.initial)
        assertEquals(user, firstLaunch.user.value)

        val offlineRelaunch = UserSessionManager(store)
        assertEquals(user, offlineRelaunch.user.value)

        offlineRelaunch.signOut()
        assertNull(offlineRelaunch.user.value)
        assertNull(UserSessionManager(store).user.value)
    }

    @Test
    fun localEmailRegistrationHashesPasswordAndValidatesSignIn() {
        val sessionStore = MemorySessionStore()
        val accountStore = InMemoryLocalAccountStore()
        val manager = UserSessionManager(sessionStore, accountStore)

        assertEquals(LocalAuthOutcome.InvalidEmail, manager.registerWithEmail("bukan-email", "rahasia123"))
        assertEquals(LocalAuthOutcome.PasswordTooShort, manager.registerWithEmail("rian@gmail.com", "12345"))

        val registered = manager.registerWithEmail("  Rian@gmail.com ", "rahasia123", displayName = "Rian")
        assertTrue(registered is LocalAuthOutcome.Success)
        assertEquals("Rian", manager.user.value?.displayName)
        assertEquals(AuthProvider.EMAIL, manager.user.value?.provider)

        // Plaintext password is never stored.
        val rawStored = accountStore.find("rian@gmail.com")!!
        assertNotEquals("rahasia123", rawStored.passwordHash)

        // Duplicate registration is rejected case-insensitively.
        assertEquals(LocalAuthOutcome.EmailAlreadyRegistered, manager.registerWithEmail("rian@gmail.com", "rahasia999"))

        manager.signOut()
        assertNull(manager.user.value)

        assertEquals(LocalAuthOutcome.AccountNotFound, manager.signInWithEmail("lain@gmail.com", "rahasia123"))
        assertEquals(LocalAuthOutcome.WrongPassword, manager.signInWithEmail("rian@gmail.com", "salah123"))

        val signedIn = manager.signInWithEmail("RIAN@gmail.com", "rahasia123")
        assertTrue(signedIn is LocalAuthOutcome.Success)
        assertEquals("Rian", manager.user.value?.displayName)
    }
}
