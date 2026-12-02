package wtf.emulator.exec;

import com.android.build.api.variant.BuiltArtifact;
import com.android.build.api.variant.BuiltArtifacts;
import com.android.build.api.variant.BuiltArtifactsLoader;
import com.android.build.api.variant.FilterConfiguration;
import com.android.build.api.variant.VariantOutputConfiguration;
import org.gradle.api.file.Directory;
import org.gradle.api.file.FileCollection;
import org.gradle.api.provider.ListProperty;
import org.gradle.api.provider.Property;
import org.gradle.api.provider.Provider;
import wtf.emulator.DeviceModel;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public class EwWorkParameterUtils {
  /**
   * Wires an output apk from the folder into the output path, using the loader.
   */
  public static void configureApk(BuiltArtifactsLoader loader, ListProperty<Map<String, String>> devices, Provider<Directory> folder, Property<String> path) {
    if (folder.isPresent()) {
      final var apk = selectArtifact(loader, devices, folder.get());
      path.set(apk.getOutputFile());
    }
  }

  public static void configureApkFromFileCollection(BuiltArtifactsLoader loader, ListProperty<Map<String, String>> devices, Provider<FileCollection> files, Property<String> path) {
    if (files.isPresent()) {
      final var apk = selectArtifact(loader, devices, files.get());
      path.set(apk.getOutputFile());
    }
  }

  private static BuiltArtifact selectArtifact(BuiltArtifactsLoader loader, ListProperty<Map<String, String>> devices, Directory directory) {
    final var artifacts = loader.load(directory);
    if (artifacts == null) {
      throw new IllegalStateException("Artifacts folder " + directory + " does not exist");
    }

    return selectArtifact(devices, artifacts);
  }

  private static BuiltArtifact selectArtifact(BuiltArtifactsLoader loader, ListProperty<Map<String, String>> devices, FileCollection files) {
    final var artifacts = loader.load(files);
    if (artifacts == null) {
      throw new IllegalStateException("Failed to load artifacts does not exist");
    }

    return selectArtifact(devices, artifacts);
  }

  private static BuiltArtifact selectArtifact(ListProperty<Map<String, String>> devices, BuiltArtifacts artifacts) {
    final var elements = artifacts.getElements();

    // prefer single if present
    final var single = elements.stream()
      .filter(it -> it.getOutputType().equals(VariantOutputConfiguration.OutputType.SINGLE))
      .filter(it -> it.getFilters().isEmpty())
      .findFirst();
    if (single.isPresent()) {
      return single.get();
    }

    // figure out architecture from devices
    final var configuredDevices = devices.get();
    final List<List<String>> deviceArchitectures = configuredDevices.isEmpty()
      // no devices configured, fall back to the default device
      ? List.of(deviceToAbis(Map.of()))
      : configuredDevices.stream().map(EwWorkParameterUtils::deviceToAbis).distinct().toList();

    // find apks that match all available architectures
    final var matchingSplits = elements.stream()
      .filter(artifact -> deviceArchitectures.stream().allMatch(architectures ->
        artifact.getFilters().stream().anyMatch(it ->
          it.getFilterType() == FilterConfiguration.FilterType.ABI && architectures.contains(it.getIdentifier())
        )
      ))
      .toList();

    // pick the split in device ABI preference order (x86_64/x86 come first in DeviceModel.getAbis)
    final var preferredSplit = deviceArchitectures.get(0).stream()
      .flatMap(abi -> matchingSplits.stream().filter(it -> hasAbiFilter(it, abi)).limit(1))
      .findFirst();

    // universal fallback
    final var universal = elements.stream()
      .filter(it -> it.getOutputType().equals(VariantOutputConfiguration.OutputType.UNIVERSAL))
      .filter(it -> it.getFilters().isEmpty())
      .findFirst();

    // prefer matching split, then universal
    return preferredSplit
      .or(() -> universal)
      .orElseThrow(() -> new IllegalArgumentException(buildArchitectureMismatchMessage(deviceArchitectures)));
  }

  private static boolean hasAbiFilter(BuiltArtifact artifact, String abi) {
    return artifact.getFilters().stream().anyMatch(it ->
      it.getFilterType() == FilterConfiguration.FilterType.ABI && abi.equals(it.getIdentifier())
    );
  }

  private static String buildArchitectureMismatchMessage(List<List<String>> desiredArchitectures) {
    if (desiredArchitectures.size() > 1 || desiredArchitectures.get(0).size() > 1) {
      final var archLines = desiredArchitectures.stream().map(it -> (
        "- " + String.join(", ", it)
      )).collect(Collectors.joining("\n"));
      return "No matching apk split found that satisfies required architectures:\n" + archLines + "\n" +
        "You may need to enable universal APK generation in your build configuration.";
    }

    // we will always have exactly one architecture here
    final var arch = desiredArchitectures.iterator().next().iterator().next();

    return "No matching apk split found for " + arch + ".\n" +
      "You may need to enable an apk split for this architecture or turn on universal APK generation in your build configuration.";
  }

  private static List<String> deviceToAbis(Map<String, String> device) {
    final var modelName = device.getOrDefault("model", "Pixel7");
    final var model = Arrays.stream(DeviceModel.values())
      .filter(it -> it.getCliValue().equals(modelName))
      .findFirst()
      .orElse(DeviceModel.PIXEL_7);

    final var version = Integer.parseInt(device.getOrDefault("version", "30"));

    return model.getAbis(version);
  }
}
