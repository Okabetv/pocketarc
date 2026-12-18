#import <UIKit/UIKit.h>

NS_ASSUME_NONNULL_BEGIN

/// On-screen gamepad over the game window (Nintendo-style, like Android).
@interface RetrodexGamepad : NSObject
+ (void)start;
+ (void)stop;
@end

NS_ASSUME_NONNULL_END
