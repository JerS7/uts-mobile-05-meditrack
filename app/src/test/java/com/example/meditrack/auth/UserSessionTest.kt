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
        assertEquals("M", user.initial)
        assertEquals(user, firstLaunch.user.value)

        // Simulates closing and reopening the app offline: session reloads from local storage.
        val offlineRelaunch = UserSessionManager(store)
        assertEquals(user, offlineRelaunch.user.value)

        offlineRelaunch.signOut()
        assertNull(offlineRelaunch.user.value)
        assertNull(UserSessionManager(store).user.value)
    }
}
