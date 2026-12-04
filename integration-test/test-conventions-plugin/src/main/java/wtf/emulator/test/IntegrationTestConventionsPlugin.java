package wtf.emulator.test;

import org.gradle.api.GradleException;
import org.gradle.api.Plugin;
import org.gradle.api.Project;
import org.gradle.api.Task;
import org.gradle.api.file.Directory;
import org.gradle.api.tasks.ClasspathNormalizer;
import org.gradle.api.tasks.PathSensitivity;
import org.gradle.api.tasks.TaskProvider;

import java.io.File;
import java.util.stream.Stream;

class IntegrationTestConventionsPlugin implements Plugin<Project> {
  @Override
  public void apply(Project project) {
    TaskProvider<Task> validateBaselineProfile = project.getTasks().register("validateBaselineProfile");
    validateBaselineProfile.configure(task -> {
      task.setGroup("verification");
      task.setDescription("Fails if baseline profile files are missing or empty");

      Directory profilesDirProvider = project.getLayout().getProjectDirectory().dir("src/release/generated/baselineProfiles");

      task.dependsOn(project.getTasks().named("generateBaselineProfile"));

      task.getInputs().dir(profilesDirProvider)
        .withPathSensitivity(PathSensitivity.RELATIVE)
        .withNormalizer(ClasspathNormalizer.class);

      task.doLast(it -> {
        File actualProfilesDir = profilesDirProvider.getAsFile();
        Stream<String> filesToCheck = Stream.of("baseline-prof.txt", "startup-prof.txt");

        filesToCheck.forEach(fileName -> {
          File file = new File(actualProfilesDir, fileName);
          if (!file.exists()) {
            throw new GradleException("❌ " + fileName + " was not generated in directory: " + actualProfilesDir.getAbsolutePath());
          }
          if (file.length() == 0L) {
            throw new GradleException("❌ " + fileName + " is empty in directory: " + actualProfilesDir.getAbsolutePath());
          }
        });

        task.getLogger().lifecycle("✅ Baseline profiles look good in " + actualProfilesDir.getAbsolutePath());
      });
    });
  }
}
