package com.hadiaman.callsum.fakes

import com.hadiaman.callsum.data.settings.SecretCipher

/** Reversible stand-in for the Android Keystore cipher (not available on the JVM). */
class FakeSecretCipher : SecretCipher {
    override fun encrypt(plainText: String) = "enc:" + plainText.reversed()
    override fun decrypt(cipherText: String) = cipherText.removePrefix("enc:").reversed()
}
