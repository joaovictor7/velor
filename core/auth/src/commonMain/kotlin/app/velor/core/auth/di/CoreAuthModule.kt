package app.velor.core.auth.di

import app.velor.core.auth.data.remote.PublicAuthApi
import app.velor.core.auth.data.remote.SecuredAuthApi
import app.velor.core.auth.data.repository.AccountNoticeRepositoryImpl
import app.velor.core.auth.data.repository.AccountRepositoryImpl
import app.velor.core.auth.data.repository.AuthRepositoryImpl
import app.velor.core.auth.data.repository.KeepSignedInRepositoryImpl
import app.velor.core.auth.data.repository.LastAccessSnapshotRepositoryImpl
import app.velor.core.auth.data.session.SessionApplicationRunner
import app.velor.core.auth.data.session.SessionManager
import app.velor.core.auth.data.session.SessionStorage
import app.velor.core.auth.usecase.AcceptConsentsUseCase
import app.velor.core.auth.usecase.AccountDataCleanup
import app.velor.core.auth.usecase.ConfirmEmailVerifiedUseCase
import app.velor.core.auth.usecase.DeleteUserAccountUseCase
import app.velor.core.auth.usecase.InvalidateSessionUseCase
import app.velor.core.auth.usecase.ObserveAuthStateUseCase
import app.velor.core.auth.usecase.ResendEmailVerificationUseCase
import app.velor.core.auth.usecase.ResolveStartDestinationUseCase
import app.velor.core.auth.usecase.SendPasswordResetUseCase
import app.velor.core.auth.usecase.SignInUseCase
import app.velor.core.auth.usecase.SignInWithGoogleUseCase
import app.velor.core.auth.usecase.SignOutUseCase
import app.velor.core.auth.usecase.SignUpUseCase
import app.velor.core.auth.usecase.SyncAccountBestEffortUseCase
import app.velor.core.auth.usecase.SyncAccountUseCase
import app.velor.core.auth.usecase.WarmUpServerUseCase
import app.velor.core.auth.util.GoogleNonceGenerator
import app.velor.core.common.application.ApplicationRunner
import app.velor.core.common.provider.DispatcherProvider
import app.velor.core.domain.provider.AuthTokenProvider
import app.velor.core.domain.repository.AccountNoticeRepository
import app.velor.core.domain.repository.AccountRepository
import app.velor.core.domain.repository.AuthRepository
import app.velor.core.domain.repository.ConsentRepository
import app.velor.core.domain.repository.KeepSignedInRepository
import app.velor.core.domain.repository.LastAccessSnapshotRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import org.koin.core.module.Module
import org.koin.core.module.dsl.singleOf
import org.koin.core.qualifier.named
import org.koin.dsl.bind
import org.koin.dsl.binds
import org.koin.dsl.module

internal expect val coreAuthPlatformModule: Module

internal const val LAST_ACCESS_STORE = "core_auth_last_access_store"
internal const val NOTICES_STORE = "core_auth_notices_store"

private val coreAuthCommonModule = module {
    singleOf(::PublicAuthApi)
    singleOf(::SecuredAuthApi)
    singleOf(::SessionStorage)
    single { SessionManager(get(), get(), get(), getOrNull()) } bind AuthTokenProvider::class
    single<ApplicationRunner>(named("core_auth_session")) {
        SessionApplicationRunner(get(), get(), get(), get(), get(), getOrNull())
    }

    singleOf(::KeepSignedInRepositoryImpl) bind KeepSignedInRepository::class
    singleOf(::AuthRepositoryImpl) bind AuthRepository::class
    single<AccountNoticeRepository> { AccountNoticeRepositoryImpl(get(named(NOTICES_STORE))) }
    singleOf(::AccountRepositoryImpl) binds arrayOf(AccountRepository::class, ConsentRepository::class)
    single<LastAccessSnapshotRepository> { LastAccessSnapshotRepositoryImpl(get(named(LAST_ACCESS_STORE))) }

    singleOf(::AccountDataCleanup)
    singleOf(::GoogleNonceGenerator)
    singleOf(::AcceptConsentsUseCase)
    singleOf(::SignInUseCase)
    singleOf(::SignInWithGoogleUseCase)
    singleOf(::SignUpUseCase)
    singleOf(::ResendEmailVerificationUseCase)
    singleOf(::ConfirmEmailVerifiedUseCase)
    singleOf(::SendPasswordResetUseCase)
    singleOf(::SignOutUseCase)
    singleOf(::DeleteUserAccountUseCase)
    singleOf(::InvalidateSessionUseCase)
    singleOf(::ObserveAuthStateUseCase)
    singleOf(::SyncAccountUseCase)
    singleOf(::SyncAccountBestEffortUseCase)
    singleOf(::ResolveStartDestinationUseCase)
    single { WarmUpServerUseCase(get(), CoroutineScope(SupervisorJob() + get<DispatcherProvider>().default)) }
}

/** Provides the `AuthTokenProvider` that `coreNetworkModule` needs; both must always be loaded together. */
val coreAuthModule = module {
    includes(coreAuthCommonModule, coreAuthPlatformModule)
}
