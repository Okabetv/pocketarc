#import <UIKit/UIKit.h>

NS_ASSUME_NONNULL_BEGIN

/// Posted when the player picks "Import saves" or "Export saves" in the
/// in-game menu. object = view controller to present from; userInfo
/// "action" = "import" or "export".
extern NSString *const RetrodexInGameMenuNotification;

/// On-screen gamepad over the game window (Nintendo-style, like Android).
@interface RetrodexGamepad : NSObject
+ (void)start;
+ (void)stop;
@end

NS_ASSUME_NONNULL_END
