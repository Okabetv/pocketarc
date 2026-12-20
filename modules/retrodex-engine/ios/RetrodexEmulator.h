// GBA / GB / GBC and DS games on iPhone: a small libretro frontend for the
// mGBA and melonDS DS cores (built by .github/workflows/emulators-ios.yml),
// the iOS twin of the Android HandheldActivity.
#import <Foundation/Foundation.h>

NS_ASSUME_NONNULL_BEGIN

@interface RetrodexEmulator : NSObject

/// True when both cores are inside the app.
+ (BOOL)coresInstalled;

/// True while a game is running.
@property (class, readonly) BOOL isRunning;

/// Starts `rom` ("gba", "gb", "gbc" or "nds") full screen. `saveDir` holds
/// the cartridge save (game.sav) and the save states. Returns NO (with a
/// reason) when the game cannot start. `completion` runs when the player
/// goes back to the Library.
+ (BOOL)launchRom:(NSString *)rom
           system:(NSString *)system
            title:(NSString *)title
          saveDir:(NSString *)saveDir
       completion:(void (^_Nullable)(void))completion
            error:(NSString *_Nullable *_Nullable)error;

@end

NS_ASSUME_NONNULL_END
