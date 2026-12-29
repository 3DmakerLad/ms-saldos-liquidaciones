package com.mssaldos.liquidaciones.data.security

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PasswordHasherTest {

    private val hasher = PasswordHasher()

    @Test
    fun hash_isDeterministicForSameSaltAndVerifiesCorrectPassword() {
        val salt = hasher.newSalt()
        val hash = hasher.hash("admin123", salt)

        assertTrue(hasher.verify("admin123", salt, hash))
        assertFalse(hasher.verify("admin124", salt, hash))
        assertFalse(hasher.verify("ADMIN123", salt, hash))
    }

    @Test
    fun samePasswordWithDifferentSalts_producesDifferentHashes() {
        val saltA = hasher.newSalt()
        val saltB = hasher.newSalt()

        assertNotEquals(saltA, saltB)
        val hashA = hasher.hash("admin123", saltA)
        val hashB = hasher.hash("admin123", saltB)
        assertNotEquals(hashA, hashB)
        assertTrue(hasher.verify("admin123", saltA, hashA))
        assertTrue(hasher.verify("admin123", saltB, hashB))
    }

    @Test
    fun hash_doesNotContainPlainPassword() {
        val salt = hasher.newSalt()
        val hash = hasher.hash("secreto", salt)
        assertFalse(hash.contains("secreto"))
        assertTrue(hash.length > 20)
    }
}
