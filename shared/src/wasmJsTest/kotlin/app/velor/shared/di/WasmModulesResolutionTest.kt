package app.velor.shared.di

import androidx.lifecycle.SavedStateHandle
import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.common.application.ApplicationRunner
import app.velor.core.data.background.BackgroundScheduler
import app.velor.core.domain.finance.provider.FinanceClock
import app.velor.core.domain.finance.provider.IdGenerator
import app.velor.core.domain.finance.repository.CategoryRepository
import app.velor.core.domain.finance.repository.FinanceDataRepository
import app.velor.core.domain.finance.repository.FinanceStorage
import app.velor.core.domain.finance.repository.FinancialAccountRepository
import app.velor.core.domain.finance.repository.FinancialTransactionRepository
import app.velor.core.domain.finance.repository.LedgerReadingRepository
import app.velor.core.domain.finance.repository.SyncLocalStore
import app.velor.core.domain.finance.repository.TransactionSeriesRepository
import app.velor.core.domain.finance.sync.SyncTrigger
import app.velor.core.domain.finance.usecase.AdjustAccountBalanceUseCase
import app.velor.core.domain.finance.usecase.ApplyFinanceImportUseCase
import app.velor.core.domain.finance.usecase.ArchiveAccountUseCase
import app.velor.core.domain.finance.usecase.AwaitFirstSyncUseCase
import app.velor.core.domain.finance.usecase.CompleteMonthlyOccurrencesUseCase
import app.velor.core.domain.finance.usecase.ConvertToSeriesUseCase
import app.velor.core.domain.finance.usecase.CreateSeriesUseCase
import app.velor.core.domain.finance.usecase.DeleteAccountUseCase
import app.velor.core.domain.finance.usecase.DeleteCategoryUseCase
import app.velor.core.domain.finance.usecase.DeleteSeriesOccurrenceUseCase
import app.velor.core.domain.finance.usecase.EditBalanceAdjustmentUseCase
import app.velor.core.domain.finance.usecase.EditSeriesOccurrenceUseCase
import app.velor.core.domain.finance.usecase.ExportFinanceDataUseCase
import app.velor.core.domain.finance.usecase.GetCategoryUsageUseCase
import app.velor.core.domain.finance.usecase.GetDefaultEntryAccountUseCase
import app.velor.core.domain.finance.usecase.ObserveLedgerUseCase
import app.velor.core.domain.finance.usecase.ObserveSyncStatusUseCase
import app.velor.core.domain.finance.usecase.ObserveUnsentCategoriesUseCase
import app.velor.core.domain.finance.usecase.PrepareFinanceImportUseCase
import app.velor.core.domain.finance.usecase.RecordLastAccessUseCase
import app.velor.core.domain.finance.usecase.SaveAccountUseCase
import app.velor.core.domain.finance.usecase.SaveCategoryUseCase
import app.velor.core.domain.finance.usecase.SaveTransactionUseCase
import app.velor.core.domain.finance.usecase.SeedDefaultCategoriesUseCase
import app.velor.core.domain.finance.usecase.SetTransactionSettledUseCase
import app.velor.core.domain.finance.usecase.SettleEntryUseCase
import app.velor.core.domain.finance.usecase.StopSeriesRepeatingUseCase
import app.velor.core.domain.finance.usecase.SyncNowUseCase
import app.velor.core.domain.finance.usecase.UndoCreateSeriesUseCase
import app.velor.core.domain.finance.usecase.UndoSaveTransactionUseCase
import app.velor.core.domain.finance.usecase.UndoSeriesChangeUseCase
import app.velor.core.domain.provider.AppCheckTokenProvider
import app.velor.core.domain.provider.AuthTokenProvider
import app.velor.core.domain.provider.BuildConfigProvider
import app.velor.core.domain.repository.AuthRepository
import app.velor.core.domain.repository.KeepSignedInRepository
import app.velor.core.domain.repository.UserDataEraser
import app.velor.core.router.navkey.accounts.AccountEditNavKey
import app.velor.core.router.navkey.categories.CategoryEditNavKey
import app.velor.core.router.navkey.insights.CategoryInsightNavKey
import app.velor.core.router.navkey.tags.TagEditNavKey
import app.velor.core.router.navkey.tags.TagReportNavKey
import app.velor.core.router.navkey.transactions.TransactionEditNavKey
import app.velor.core.security.biometric.BiometricAvailabilityProvider
import app.velor.shared.presentation.ui.main.viewmodel.MainViewModel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.assertNotNull
import kotlin.test.assertSame
import org.koin.core.annotation.KoinInternalApi
import org.koin.core.parameter.parametersOf
import org.koin.core.qualifier.named
import org.koin.dsl.koinApplication

class WasmModulesResolutionTest {

    @Test
    fun `GIVEN shared and platform modules WHEN resolving the main definitions THEN all of them are created`() {
        val koinApp = koinApplication { modules(sharedModules + platformModules) }
        try {
            val koin = koinApp.koin

            assertNotNull(koin.get<BuildConfigProvider>().buildConfig)
            assertNotNull(koin.get<AnalyticSender>())
            assertNotNull(koin.get<AuthRepository>())
            assertTrue(koin.get<KeepSignedInRepository>().isAvailable)
            assertNotNull(koin.get<AuthTokenProvider>())
            assertNotNull(koin.get<AppCheckTokenProvider>())
            assertNotNull(koin.get<BackgroundScheduler>())
            assertNotNull(koin.get<BiometricAvailabilityProvider>())
            assertNotNull(koin.get<MainViewModel> { parametersOf(SavedStateHandle()) })
            assertNotNull(koin.get<IdGenerator>())
            assertNotNull(koin.get<FinanceClock>())
        } finally {
            koinApp.close()
        }
    }

    @Test
    fun `GIVEN shared and platform modules WHEN resolving the finance definitions THEN all of them are created`() {
        val koinApp = koinApplication { modules(sharedModules + platformModules) }
        try {
            val koin = koinApp.koin

            assertNotNull(koin.get<FinanceStorage>())
            assertNotNull(koin.get<FinancialAccountRepository>())
            assertNotNull(koin.get<CategoryRepository>())
            assertNotNull(koin.get<FinancialTransactionRepository>())
            assertNotNull(koin.get<TransactionSeriesRepository>())
            assertNotNull(koin.get<FinanceDataRepository>())
            assertNotNull(koin.get<LedgerReadingRepository>())
            assertNotNull(koin.get<SyncLocalStore>())
            assertNotNull(koin.get<UserDataEraser>())
            assertNotNull(koin.get<SyncTrigger>())
            assertNotNull(koin.get<AwaitFirstSyncUseCase>())
            assertNotNull(koin.get<ObserveLedgerUseCase>())
            assertNotNull(koin.get<RecordLastAccessUseCase>())
            assertNotNull(koin.get<SeedDefaultCategoriesUseCase>())
            assertNotNull(koin.get<SaveAccountUseCase>())
            assertNotNull(koin.get<ArchiveAccountUseCase>())
            assertNotNull(koin.get<DeleteAccountUseCase>())
            assertNotNull(koin.get<AdjustAccountBalanceUseCase>())
            assertNotNull(koin.get<GetCategoryUsageUseCase>())
            assertNotNull(koin.get<SaveCategoryUseCase>())
            assertNotNull(koin.get<DeleteCategoryUseCase>())
            assertNotNull(koin.get<SaveTransactionUseCase>())
            assertNotNull(koin.get<UndoSaveTransactionUseCase>())
            assertNotNull(koin.get<SetTransactionSettledUseCase>())
            assertNotNull(koin.get<SettleEntryUseCase>())
            assertNotNull(koin.get<CreateSeriesUseCase>())
            assertNotNull(koin.get<UndoCreateSeriesUseCase>())
            assertNotNull(koin.get<ConvertToSeriesUseCase>())
            assertNotNull(koin.get<EditBalanceAdjustmentUseCase>())
            assertNotNull(koin.get<EditSeriesOccurrenceUseCase>())
            assertNotNull(koin.get<DeleteSeriesOccurrenceUseCase>())
            assertNotNull(koin.get<StopSeriesRepeatingUseCase>())
            assertNotNull(koin.get<UndoSeriesChangeUseCase>())
            assertNotNull(koin.get<CompleteMonthlyOccurrencesUseCase>())
            assertNotNull(koin.get<ExportFinanceDataUseCase>())
            assertNotNull(koin.get<PrepareFinanceImportUseCase>())
            assertNotNull(koin.get<ApplyFinanceImportUseCase>())
            assertNotNull(koin.get<GetDefaultEntryAccountUseCase>())
            assertNotNull(koin.get<SyncNowUseCase>())
            assertNotNull(koin.get<ObserveSyncStatusUseCase>())
            assertNotNull(koin.get<ObserveUnsentCategoriesUseCase>())
        } finally {
            koinApp.close()
        }
    }

    // The view models are internal to their features, so their types come from the registered definitions.
    @OptIn(KoinInternalApi::class)
    @Test
    fun `GIVEN shared and platform modules WHEN resolving the finance view models THEN all of them are created`() {
        val koinApp = koinApplication { modules(sharedModules + platformModules) }
        try {
            val koin = koinApp.koin
            val types = koin.instanceRegistry.instances.values
                .map { it.beanDefinition.primaryType }
                .filter { it.simpleName in financeViewModels }
                .toSet()

            assertEquals(financeViewModels, types.mapNotNull { it.simpleName }.toSet())
            types.forEach { type ->
                assertNotNull(
                    koin.get<Any>(type) {
                        parametersOf(
                            "id",
                            TransactionEditNavKey(),
                            AccountEditNavKey(),
                            CategoryEditNavKey(),
                            CategoryInsightNavKey("id"),
                            TagEditNavKey(),
                            TagReportNavKey("id"),
                            SavedStateHandle(),
                        )
                    },
                )
            }
        } finally {
            koinApp.close()
        }
    }

    private val financeViewModels = setOf(
        "AccountDetailViewModel",
        "AccountEditViewModel",
        "AccountsViewModel",
        "CategoriesViewModel",
        "CategoryEditViewModel",
        "CategoryInsightViewModel",
        "HomeViewModel",
        "InsightsViewModel",
        "LedgerViewModel",
        "RootViewModel",
        "SyncViewModel",
        "TagEditViewModel",
        "TagReportViewModel",
        "TagsViewModel",
        "TransactionDetailViewModel",
        "TransactionEditViewModel",
    )

    @Test
    fun `GIVEN the web modules WHEN resolving the synchronization THEN the trigger and its runner are one instance`() {
        val koinApp = koinApplication { modules(sharedModules + platformModules) }
        try {
            val koin = koinApp.koin

            assertSame<Any>(koin.get<SyncTrigger>(), koin.get<ApplicationRunner>(named("core_data_sync")))
        } finally {
            koinApp.close()
        }
    }
}
