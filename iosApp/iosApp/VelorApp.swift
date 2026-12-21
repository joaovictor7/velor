import SwiftUI
import Shared

@main
struct VelorApp: App {
    @UIApplicationDelegateAdaptor(AppDelegate.self) private var appDelegate

    var body: some Scene {
        WindowGroup {
            ContentView()
                .onOpenURL { url in
                    _ = OpenUrlKt.handleOpenUrl(url: url)
                }
        }
    }
}
