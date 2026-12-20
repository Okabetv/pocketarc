// Tiny DS program for the iOS simulator check (built in CI with devkitARM).
// Top screen: a frame counter and the buttons held; bottom screen: the last
// touch. Screenshots show that the DS core runs, reads the pad and the touch.
#include <nds.h>
#include <stdio.h>

int main(int argc, char *argv[]) {
	PrintConsole top, bottom;
	videoSetMode(MODE_0_2D);
	videoSetModeSub(MODE_0_2D);
	vramSetBankA(VRAM_A_MAIN_BG);
	vramSetBankC(VRAM_C_SUB_BG);
	consoleInit(&top, 3, BgType_Text4bpp, BgSize_T_256x256, 31, 0, true, true);
	consoleInit(&bottom, 3, BgType_Text4bpp, BgSize_T_256x256, 31, 0, false, true);

	unsigned frame = 0, presses = 0;
	int tx = -1, ty = -1;
	while (pmMainLoop()) {
		swiWaitForVBlank();
		scanKeys();
		u32 held = keysHeld();
		if (keysDown() & (KEY_A | KEY_START)) presses++;
		if (held & KEY_TOUCH) {
			touchPosition t;
			touchRead(&t);
			tx = t.px; ty = t.py;
		}
		frame++;
		consoleSelect(&top);
		printf("\x1b[2;2HRetrodex DS test");
		printf("\x1b[4;2Hframe %u      ", frame);
		printf("\x1b[6;2Hpresses %u    ", presses);
		printf("\x1b[8;2Hkeys %08lx", (unsigned long)held);
		consoleSelect(&bottom);
		printf("\x1b[2;2HTouch screen");
		printf("\x1b[4;2Htouch %3d,%3d", tx, ty);
	}
	return 0;
}
