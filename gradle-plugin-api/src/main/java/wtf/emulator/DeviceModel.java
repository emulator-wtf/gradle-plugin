package wtf.emulator;

import java.util.List;

/**
 * Device model (screen size, density) to use for executing tests.
 */
public enum DeviceModel {
  PIXEL_2("Pixel2", 420, false),
  PIXEL_2_ATD("Pixel2Atd", 420, true),
  PIXEL_7("Pixel7", 420, false),
  PIXEL_7_ATD("Pixel7Atd", 420, true),
  TABLET_10("Tablet10", 240, false),
  TABLET_10_ATD("Tablet10Atd", 240, true),
  NEXUS_LOW_RES("NexusLowRes", 160, false),
  NEXUS_LOW_RES_ATD("NexusLowResAtd", 160, true),
  MONITOR("Monitor", 213, false);

  private final String cliValue;
  private final int density;
  private final boolean atd;

  DeviceModel(String cliValue, int density, boolean atd) {
    this.cliValue = cliValue;
    this.density = density;
    this.atd = atd;
  }

  public String getCliValue() {
    return cliValue;
  }

  public int getDensity() {
    return density;
  }

  public boolean isAtd() {
    return atd;
  }

  /**
   * Returns the list of supported ABIs for the given DeviceModel - Android version combination.
   */
  @SuppressWarnings("DuplicateBranchesInSwitch")
  public List<String> getAbis(int version) {
    // based on https://docs.emulator.wtf/emulators#supported-abis

    if (isAtd()) {
      // atd devices only support x86_64
      return List.of("x86_64");
    }

    return switch (version) {
      case 21, 23, 24, 25, 26 -> List.of("x86_64", "x86");
      case 27 -> List.of("x86");
      case 28, 29 -> List.of("x86_64", "x86");
      case 30 -> List.of("x86_64", "x86", "arm64-v8a", "armeabi-v7a", "armeabi");
      case 31, 32 -> List.of("x86_64", "arm64-v8a");
      case 33 -> List.of("x86_64");
      case 34, 35, 36, 37 -> List.of("x86_64", "arm64-v8a");
      default -> List.of("x86_64", "arm64-v8a");
    };
  }
}
