import SwiftUI
import UIKit
import AnimeLogShared

@main
struct AnimeLogApp: App {
    var body: some Scene {
        WindowGroup {
            ComposeView().ignoresSafeArea(.all)
        }
    }
}

/// Hosts the shared Compose UI. The edge swipe goes back (Compose's UIKitBackGestureRecognizer -> NavDisplay).
private struct ComposeView: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> UIViewController {
        MainViewControllerKt.MainViewController(secureStore: KeychainSecureStore())
    }

    func updateUIViewController(_ uiViewController: UIViewController, context: Context) {}
}
