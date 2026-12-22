import SwiftUI
import FirebaseCore
import ComposeApp

@main
struct iOSApp: App {
    init() {
        if let path = Bundle.main.path(forResource: "GoogleService-Info", ofType: "plist"),
           NSDictionary(contentsOfFile: path)?["GOOGLE_APP_ID"] != nil {
            FirebaseApp.configure()
        }
        InitKoinKt.doInitKoin(
            liveActivityController: MetronomeLiveActivityManager(),
            inAppReviewRequester: IosInAppReviewRequester()
        )
    }

    var body: some Scene {
        WindowGroup {
            ContentView()
        }
    }
}
