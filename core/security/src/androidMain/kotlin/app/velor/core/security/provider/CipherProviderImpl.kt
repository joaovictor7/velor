package app.velor.core.security.provider

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import java.security.KeyStoreException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.IvParameterSpec

internal class CipherProviderImpl(keyAlias: String) : CipherProvider {

    private val keyStore by lazy {
        KeyStore.getInstance(ANDROID_KEY_STORE).apply { load(null) }
    }
    private val keys = SecretKeyProvider(AndroidKeyVault(), keyAlias)

    override fun encrypt(decryptedData: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, keys.forEncrypt())
        val encryptedBytes = cipher.doFinal(decryptedData.toByteArray())
        val iv = cipher.iv
        val encryptedDataWithIV = ByteArray(iv.size + encryptedBytes.size)
        System.arraycopy(iv, 0, encryptedDataWithIV, 0, iv.size)
        System.arraycopy(encryptedBytes, 0, encryptedDataWithIV, iv.size, encryptedBytes.size)
        return Base64.encodeToString(encryptedDataWithIV, Base64.DEFAULT)
    }

    override fun decrypt(encryptedData: String): String {
        if (encryptedData.isBlank()) return String()
        val encryptedDataWithIV = Base64.decode(encryptedData, Base64.DEFAULT)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        val iv = encryptedDataWithIV.copyOfRange(0, cipher.blockSize)
        cipher.init(Cipher.DECRYPT_MODE, keys.forDecrypt(), IvParameterSpec(iv))
        val encryptedBytes = encryptedDataWithIV.copyOfRange(
            cipher.blockSize,
            encryptedDataWithIV.size
        )
        val decryptedBytes = cipher.doFinal(encryptedBytes)
        return String(decryptedBytes, Charsets.UTF_8)
    }

    private inner class AndroidKeyVault : KeyVault {
        override fun contains(alias: String): Boolean = keyStore.containsAlias(alias)

        override fun get(alias: String): SecretKey =
            keyStore.getKey(alias, null) as? SecretKey ?: throw KeyStoreException("The entry is not a secret key")

        override fun create(alias: String): SecretKey {
            val purposes = KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            val spec = KeyGenParameterSpec.Builder(alias, purposes)
                .setBlockModes(BLOCK_MODE)
                .setEncryptionPaddings(PADDING)
                .setUserAuthenticationRequired(false)
                .setRandomizedEncryptionRequired(true)
                .setKeySize(KEY_SIZE)
                .build()
            return KeyGenerator.getInstance(AES_ALGORITHM).apply { init(spec) }.generateKey()
        }
    }

    private companion object {
        const val ANDROID_KEY_STORE = "AndroidKeyStore"
        const val KEY_SIZE = 256
        const val AES_ALGORITHM = KeyProperties.KEY_ALGORITHM_AES
        const val BLOCK_MODE = KeyProperties.BLOCK_MODE_CBC
        const val PADDING = KeyProperties.ENCRYPTION_PADDING_PKCS7
        const val TRANSFORMATION = "$AES_ALGORITHM/$BLOCK_MODE/$PADDING"
    }
}