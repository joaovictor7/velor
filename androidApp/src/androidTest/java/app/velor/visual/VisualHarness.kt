package app.velor.visual

import android.content.Context
import app.velor.core.domain.finance.repository.FinanceStorage
import app.velor.core.domain.finance.repository.FinanceStorageState
import app.velor.core.domain.model.auth.AuthProvider
import app.velor.core.domain.model.auth.AuthUser
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.koin.core.context.GlobalContext
import org.koin.core.context.loadKoinModules
import org.koin.dsl.module
import java.io.File

/**
 * Process-wide state of the visual checks: the fictional session, the real storage and the bookkeeping that lets the
 * run remove only what it created (database files and database keys of the fictional user).
 */
object VisualHarness {

    /** Catalog of institutions offered to the accounts form; unavailable (no network) unless a test sets a list. */
    val institutions = kotlinx.coroutines.flow.MutableStateFlow<app.velor.core.domain.finance.model.InstitutionCatalog>(
        app.velor.core.domain.finance.model.InstitutionCatalog.Unavailable,
    )

    val auth = FakeAuthRepository(
        AuthUser(
            userId = "visual-test-user",
            email = "usuario.teste@example.invalid",
            displayName = "Usuário de Teste",
            emailVerified = true,
            providers = listOf(AuthProvider.PASSWORD),
        )
    )

    private const val KEYS_PREFERENCES = "velor_database_keys"

    private lateinit var appContext: Context
    private lateinit var realStorage: FinanceStorage
    private var filesBefore = emptySet<String>()
    private var keysBefore = emptySet<String>()

    fun snapshotStorage(context: Context) {
        appContext = context
        filesBefore = databaseFiles()
        keysBefore = keyPreferences().all.keys
    }

    fun captureRealStorage() {
        realStorage = GlobalContext.get().get()
    }

    fun koin() = GlobalContext.get()

    fun useFakeStorage(state: FinanceStorageState): FakeFinanceStorage =
        FakeFinanceStorage(state).also { fake -> loadKoinModules(module { single<FinanceStorage> { fake } }) }

    fun useRealStorage() {
        loadKoinModules(module { single<FinanceStorage> { realStorage } })
    }

    fun realState() = realStorage.state.value

    fun awaitRealState(timeoutMs: Long = 15_000, accept: (FinanceStorageState) -> Boolean) = runBlocking {
        withTimeout(timeoutMs) { realStorage.state.first(accept) }
    }

    /**
     * Makes the stored database unreadable the same way a lost key does: signs the user out so the file closes, drops
     * the key created by this run and signs in again. The file stays on disk.
     */
    fun makeDatabaseUnreadable() {
        awaitRealState { it == FinanceStorageState.Ready }
        auth.signOutLocal()
        awaitRealState { it == FinanceStorageState.NoUser }
        removeNewKeys()
        auth.signInLocal()
        awaitRealState { it == FinanceStorageState.Unreadable }
    }

    /**
     * Starts the fictional user from a brand new device: signs out, deletes the database files and keys created by
     * this run and signs in again, so the next opening finds an empty database (default categories not seeded yet).
     */
    fun wipeDatabaseForNewDevice() {
        awaitRealState { it == FinanceStorageState.Ready }
        auth.signOutLocal()
        awaitRealState { it == FinanceStorageState.NoUser }
        Thread.sleep(500)
        val dir = databaseDirectory()
        (databaseFiles() - filesBefore).forEach { File(dir, it).delete() }
        removeNewKeys()
        auth.signInLocal()
        awaitRealState { it == FinanceStorageState.Ready }
    }

    /** Removes everything this run created. Safe to call more than once. */
    fun cleanup() {
        useRealStorage()
        auth.signOutLocal()
        runCatching { awaitRealState(5_000) { it == FinanceStorageState.NoUser } }
        Thread.sleep(500)
        val dir = databaseDirectory()
        (databaseFiles() - filesBefore).forEach { File(dir, it).delete() }
        removeNewKeys()
    }

    private fun removeNewKeys() {
        val editor = keyPreferences().edit()
        (keyPreferences().all.keys - keysBefore).forEach { editor.remove(it) }
        editor.commit()
    }

    private fun keyPreferences() = appContext.getSharedPreferences(KEYS_PREFERENCES, Context.MODE_PRIVATE)

    private fun databaseDirectory() = checkNotNull(appContext.getDatabasePath("x").parentFile)

    private fun databaseFiles() = databaseDirectory().list()?.toSet().orEmpty()
}
