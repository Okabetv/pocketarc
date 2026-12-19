import io.github.nelloascioneweb.retrodex.engine.RomPatch;
import java.io.File;
import java.nio.file.Files;
import java.util.Arrays;

/**
 * Checks RomPatch against patches made by reference tools.
 * Usage: java RomPatchTest <rom> <patch> <expected-result> [wrong-rom]
 * With wrong-rom, also checks that the patch refuses another ROM.
 */
public class RomPatchTest {
  public static void main(String[] a) throws Exception {
    File rom = new File(a[0]);
    byte[] patch = Files.readAllBytes(new File(a[1]).toPath());
    byte[] expected = Files.readAllBytes(new File(a[2]).toPath());
    File out = File.createTempFile("rompatch", ".bin");
    RomPatch.apply(rom, patch, out);
    byte[] got = Files.readAllBytes(out.toPath());
    if (!Arrays.equals(got, expected)) {
      int i = 0;
      while (i < Math.min(got.length, expected.length) && got[i] == expected[i]) i++;
      throw new AssertionError(a[1] + ": result differs (sizes " + got.length + "/" + expected.length + ", first difference at " + i + ")");
    }
    System.out.println("OK " + RomPatch.detect(patch) + " " + a[1] + " (" + got.length + " bytes)");
    if (a.length > 3) {
      try {
        RomPatch.apply(new File(a[3]), patch, out);
        throw new AssertionError(a[1] + ": accepted the wrong ROM");
      } catch (RomPatch.WrongRomException e) {
        System.out.println("OK refused wrong ROM: " + e.getMessage());
      }
      try {
        RomPatch.apply(new File(a[2]), patch, out);
        throw new AssertionError(a[1] + ": accepted an already patched ROM");
      } catch (RomPatch.WrongRomException e) {
        if (!e.alreadyPatched) throw new AssertionError("already-patched not recognised");
        System.out.println("OK recognised already patched ROM");
      }
    }
    out.delete();
  }
}
