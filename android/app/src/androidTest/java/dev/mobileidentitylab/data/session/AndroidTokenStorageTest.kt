package dev.mobileidentitylab.data.session

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.mobileidentitylab.data.remote.BackendOrigin
import dev.mobileidentitylab.domain.model.TokenStorageMode
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AndroidTokenStorageTest {
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    private fun storageFor(url: String = "https://example.test") =
        AndroidTokenStorage(context, AndroidKeystoreTokenCipher(), BackendOrigin().apply { configure(url) })

    @Test fun persistedPairIsDiscardedWhenTheBackendChanges() = runBlocking {
        for (mode in listOf(TokenStorageMode.DATASTORE, TokenStorageMode.KEYSTORE_ENCRYPTED_DATASTORE)) {
            storageFor().save("access-test", "refresh-test", mode)
            val restarted = storageFor("https://example.test:8443")
            assertNull(restarted.restore())
            assertNull(restarted.accessToken())
            assertNull(restarted.refreshToken())
            assertNull(storageFor().restore())
        }
    }

    @Before fun clearStoredSession() = runBlocking {
        storageFor().clear()
    }

    @Test fun datastorePairSurvivesStorageRecreationAndClearPreservesSelection() = runBlocking {
        val storage = storageFor()
        storage.selectMode(TokenStorageMode.DATASTORE)
        storage.save("access-test", "refresh-test", TokenStorageMode.DATASTORE)

        val restored = storageFor()
        assertEquals("access-test", restored.restore()?.accessToken)
        assertEquals("refresh-test", restored.refreshToken())
        restored.clear()
        assertNull(restored.restore())
        assertEquals(TokenStorageMode.DATASTORE, restored.selectedMode())
    }

    @Test fun inMemoryModeDoesNotRestoreTokensAfterStorageRecreation() = runBlocking {
        storageFor().save(
            "temporary-access", "temporary-refresh", TokenStorageMode.IN_MEMORY,
        )

        assertNull(storageFor().restore())
    }

    @Test fun keystoreEncryptedPairSurvivesStorageRecreation() = runBlocking {
        val storage = storageFor()
        storage.selectMode(TokenStorageMode.KEYSTORE_ENCRYPTED_DATASTORE)
        storage.save("access-secret", "refresh-secret", TokenStorageMode.KEYSTORE_ENCRYPTED_DATASTORE)

        val restored = storageFor().restore()
        assertEquals("access-secret", restored?.accessToken)
        assertEquals("refresh-secret", restored?.refreshToken)
        assertEquals(TokenStorageMode.KEYSTORE_ENCRYPTED_DATASTORE, restored?.mode)
    }

    @Test fun keystoreCipherAuthenticatesCiphertext() {
        val cipher = AndroidKeystoreTokenCipher()
        val plain = "access\u0000refresh".toByteArray()
        val encrypted = cipher.encrypt(plain)
        assertArrayEquals(plain, cipher.decrypt(encrypted))
        encrypted[encrypted.lastIndex] = (encrypted.last().toInt() xor 1).toByte()
        runCatching { cipher.decrypt(encrypted) }.onSuccess { error("Tampered ciphertext was accepted") }
    }
}
