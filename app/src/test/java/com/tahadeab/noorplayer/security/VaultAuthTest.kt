package com.tahadeab.noorplayer.security

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VaultAuthTest {

    @Test
    fun derivesSaltedHashAndVerifiesPin() {
        val salt = VaultAuth.newSalt()
        val hash = VaultAuth.derive("4821", salt)
        assertTrue(VaultAuth.verify("4821", salt, hash))
        assertFalse(VaultAuth.verify("1234", salt, hash))
        assertFalse(VaultAuth.verify("4821", VaultAuth.newSalt(), hash))
    }

    @Test
    fun rejectsEmptyOrShortPins() {
        assertFalse(VaultAuth.verify("", "abcd", ""))
        assertFalse(VaultAuth.isValidPin("123"))
        assertFalse(VaultAuth.isValidPin("123456789"))
        assertFalse(VaultAuth.isValidPin("12ab"))
        assertTrue(VaultAuth.isValidPin("1234"))
        assertTrue(VaultAuth.isValidPin("87654321"))
    }
}
