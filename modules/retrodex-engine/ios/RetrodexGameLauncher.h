// Starts the mkxp-z engine (SDL_main) on top of the React Native app.
#import <Foundation/Foundation.h>

NS_ASSUME_NONNULL_BEGIN

@interface RetrodexGameLauncher : NSObject

/// True while a game is running.
@property (class, readonly) BOOL isRunning;

/// Sets an environment variable read by the engine (RETRODEX_*).
+ (void)setEngineEnv:(NSString *)name value:(nullable NSString *)value;

/// Runs the game in `path` (the folder with Game.ini). Returns at once; the
/// engine then runs on the main thread until the game ends, and `completion`
/// gets the engine's exit code.
+ (BOOL)launchGameAtPath:(NSString *)path completion:(void (^_Nullable)(int code))completion;

@end

NS_ASSUME_NONNULL_END
