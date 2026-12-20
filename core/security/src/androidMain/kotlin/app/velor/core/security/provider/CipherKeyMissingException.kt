package app.velor.core.security.provider

import java.security.GeneralSecurityException

/** Thrown when decrypting while the keystore certainly has no key for the alias; the data can no longer be read. */
class CipherKeyMissingException : GeneralSecurityException("The cipher key does not exist")
