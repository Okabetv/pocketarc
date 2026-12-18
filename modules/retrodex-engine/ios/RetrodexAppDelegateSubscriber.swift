import ExpoModulesCore
import UIKit

// The app's screens are portrait only, the games landscape only: while a game
// runs, allow landscape (SDL's window then turns), otherwise portrait.
public class RetrodexAppDelegateSubscriber: ExpoAppDelegateSubscriber {
  static var gameRunning = false

  public func application(_ application: UIApplication, supportedInterfaceOrientationsFor window: UIWindow?) -> UIInterfaceOrientationMask {
    RetrodexAppDelegateSubscriber.gameRunning ? .landscape : .portrait
  }
}
