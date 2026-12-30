package com.tahadeab.noorplayer.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Android Keystore backed AES-256-GCM. The key material never leaves the Keystore; only opaque
 * IV + ciphertext blobs are written to app-private storage.
 */
object VaultCrypto {
    private const val KEYSTORE = "AndroidKeyStore"
    private const val KEY_ALIAS = "noor_vault_master_key_v1"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val IV_BYTES = 12
    private const val TAG_BITS = 128

    @Synchronized
    private fun key(): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        (keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    /** Returns 12-byte IV followed by ciphertext+tag. */
    fun encryptChunk(plain: ByteArray, offset: Int, length: Int): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(plain, offset, length)
        return ByteArray(IV_BYTES + ciphertext.size).also {
            System.arraycopy(iv, 0, it, 0, IV_BYTES)
            System.arraycopy(ciphertext, 0, it, IV_BYTES, ciphertext.size)
        }
    }

    /** Input is 12-byte IV followed by ciphertext+tag. Throws AEADBadTagException on tampering. */
    fun decryptChunk(blob: ByteArray, offset: Int, length: Int): ByteArray {
        require(length > IV_BYTES) { "Invalid vault record" }
        val iv = blob.copyOfRange(offset, offset + IV_BYTES)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(TAG_BITS, iv))
        return cipher.doFinal(blob, offset + IV_BYTES, length - IV_BYTES)
    }
}
