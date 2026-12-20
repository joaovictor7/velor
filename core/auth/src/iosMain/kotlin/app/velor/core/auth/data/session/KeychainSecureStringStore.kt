@file:OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)

package app.velor.core.auth.data.session

import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.alloc
import kotlinx.cinterop.allocArrayOf
import kotlinx.cinterop.convert
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.value
import platform.CoreFoundation.CFDictionaryCreate
import platform.CoreFoundation.CFDictionaryRef
import platform.CoreFoundation.CFRelease
import platform.CoreFoundation.CFStringCreateWithCString
import platform.CoreFoundation.CFStringRef
import platform.CoreFoundation.CFTypeRef
import platform.CoreFoundation.CFTypeRefVar
import platform.CoreFoundation.kCFAllocatorDefault
import platform.CoreFoundation.kCFBooleanTrue
import platform.CoreFoundation.kCFStringEncodingUTF8
import platform.CoreFoundation.kCFTypeDictionaryKeyCallBacks
import platform.CoreFoundation.kCFTypeDictionaryValueCallBacks
import platform.Foundation.CFBridgingRelease
import platform.Foundation.CFBridgingRetain
import platform.Foundation.NSData
import platform.Foundation.NSString
import platform.Foundation.NSUserDefaults
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.create
import platform.Foundation.dataUsingEncoding
import platform.Security.SecItemAdd
import platform.Security.SecItemCopyMatching
import platform.Security.SecItemDelete
import platform.Security.SecItemUpdate
import platform.Security.errSecItemNotFound
import platform.Security.errSecSuccess
import platform.Security.kSecAttrAccessible
import platform.Security.kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly
import platform.Security.kSecAttrAccount
import platform.Security.kSecAttrService
import platform.Security.kSecClass
import platform.Security.kSecClassGenericPassword
import platform.Security.kSecMatchLimit
import platform.Security.kSecMatchLimitOne
import platform.Security.kSecReturnData
import platform.Security.kSecValueData

internal class KeychainSecureStringStore(
    private val service: String = SERVICE,
    private val account: String = ACCOUNT,
    private val firstLaunchKey: String = FIRST_LAUNCH_DONE_KEY,
) : SecureStringStore {

    override val isPersistent = true

    init {
        clearOnFirstLaunch()
    }

    override suspend fun get(): String? = withIdentity(
        kSecReturnData to kCFBooleanTrue,
        kSecMatchLimit to kSecMatchLimitOne,
    ) { query ->
        memScoped {
            val result = alloc<CFTypeRefVar>()
            val status = SecItemCopyMatching(query, result.ptr)
            if (status == errSecItemNotFound) return@memScoped null
            check(status == errSecSuccess) { "Keychain read failed with status $status" }
            val data = CFBridgingRelease(result.value) as? NSData ?: return@memScoped null
            NSString.create(data = data, encoding = NSUTF8StringEncoding)?.toString()
        }
    }

    override suspend fun put(value: String) {
        val data = checkNotNull(NSString.create(string = value).dataUsingEncoding(NSUTF8StringEncoding)) {
            "The session could not be encoded"
        }
        val cfData = CFBridgingRetain(data)
        try {
            var status = withIdentity { query ->
                withDictionary(kSecValueData to cfData) { attributes -> SecItemUpdate(query, attributes) }
            }
            if (status == errSecItemNotFound) {
                status = withIdentity(
                    kSecValueData to cfData,
                    kSecAttrAccessible to kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly,
                ) { query -> SecItemAdd(query, null) }
            }
            check(status == errSecSuccess) { "Keychain write failed with status $status" }
        } finally {
            CFRelease(cfData)
        }
    }

    override suspend fun remove() {
        val status = deleteItem()
        check(status == errSecSuccess || status == errSecItemNotFound) { "Keychain delete failed with status $status" }
    }

    private fun deleteItem(): Int = withIdentity { query -> SecItemDelete(query) }

    private fun clearOnFirstLaunch() {
        val defaults = NSUserDefaults.standardUserDefaults
        if (defaults.boolForKey(firstLaunchKey)) return
        deleteItem()
        defaults.setBool(true, forKey = firstLaunchKey)
    }

    private fun <T> withIdentity(
        vararg extra: Pair<CFStringRef?, CFTypeRef?>,
        block: (CFDictionaryRef?) -> T,
    ): T {
        val service = CFStringCreateWithCString(kCFAllocatorDefault, service, kCFStringEncodingUTF8)
        val account = CFStringCreateWithCString(kCFAllocatorDefault, account, kCFStringEncodingUTF8)
        try {
            return withDictionary(
                kSecClass to kSecClassGenericPassword,
                kSecAttrService to service,
                kSecAttrAccount to account,
                *extra,
                block = block,
            )
        } finally {
            CFRelease(service)
            CFRelease(account)
        }
    }

    private fun <T> withDictionary(
        vararg entries: Pair<CFStringRef?, CFTypeRef?>,
        block: (CFDictionaryRef?) -> T,
    ): T = memScoped {
        val keys = allocArrayOf(*entries.map { it.first }.toTypedArray())
        val values = allocArrayOf(*entries.map { it.second }.toTypedArray())
        val dictionary = CFDictionaryCreate(
            kCFAllocatorDefault,
            keys.reinterpret(),
            values.reinterpret(),
            entries.size.convert(),
            kCFTypeDictionaryKeyCallBacks.ptr,
            kCFTypeDictionaryValueCallBacks.ptr,
        )
        try {
            block(dictionary)
        } finally {
            CFRelease(dictionary)
        }
    }

    companion object {
        const val SERVICE = "app.velor.session"
        const val ACCOUNT = "session"
        const val FIRST_LAUNCH_DONE_KEY = "velor.keychain.cleared"
        const val LAST_ACCESS_SERVICE = "app.velor.lastaccess"
        const val LAST_ACCESS_ACCOUNT = "snapshot"
        const val LAST_ACCESS_FIRST_LAUNCH_KEY = "velor.keychain.lastaccess.cleared"

        const val NOTICES_SERVICE = "app.velor.notices"
        const val NOTICES_ACCOUNT = "notices"
        const val NOTICES_FIRST_LAUNCH_KEY = "velor.keychain.notices.cleared"
    }
}
