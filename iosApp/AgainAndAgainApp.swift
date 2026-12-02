import AgainAndAgain
import SwiftUI

@main
struct AgainAndAgainApp: App {
    var body: some Scene {
        WindowGroup {
            WheelView().ignoresSafeArea()
        }
    }
}

private struct WheelView: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> UIViewController {
        IosWheel.shared.makeViewController()
    }

    func updateUIViewController(_ viewController: UIViewController, context: Context) {}
}
