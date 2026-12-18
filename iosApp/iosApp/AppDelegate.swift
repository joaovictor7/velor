import UIKit
import BackgroundTasks
import Shared

final class AppDelegate: NSObject, UIApplicationDelegate {
    private static let masterDispatcherTaskId = "kmp_master_dispatcher_task"
    private static let chainExecutorTaskId = "kmp_chain_executor_task"

    func application(
        _ application: UIApplication,
        didFinishLaunchingWithOptions launchOptions: [UIApplication.LaunchOptionsKey: Any]? = nil
    ) -> Bool {
        InitKoin_iosKt.doInitKoin()
        InitAppKt.doInitApp()
        registerBackgroundTasks()
        return true
    }

    private func registerBackgroundTasks() {
        guard KmpWorkManager.shared.isInitialized() else { return }
        let workManager = KmpWorkManager.shared.getInstance()
        let scheduler = workManager.backgroundTaskScheduler
        let dispatcher = workManager.dynamicTaskDispatcher
        let chainExecutor = workManager.chainExecutor

        BGTaskScheduler.shared.register(
            forTaskWithIdentifier: Self.masterDispatcherTaskId,
            using: nil
        ) { task in
            IosBackgroundTaskHandler.shared.handleMasterDispatcherTask(
                task: task,
                dispatcher: dispatcher,
                scheduler: scheduler
            )
        }

        BGTaskScheduler.shared.register(
            forTaskWithIdentifier: Self.chainExecutorTaskId,
            using: nil
        ) { task in
            IosBackgroundTaskHandler.shared.handleChainExecutorTask(
                task: task,
                chainExecutor: chainExecutor
            )
        }
    }
}
