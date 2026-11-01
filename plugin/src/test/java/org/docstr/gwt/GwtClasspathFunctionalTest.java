package org.docstr.gwt;

import static org.assertj.core.api.Assertions.assertThat;
import static org.docstr.gwt.GwtCompileTask.COMPILER_CLASS;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import org.gradle.testkit.runner.BuildResult;
import org.gradle.testkit.runner.BuildTask;
import org.gradle.testkit.runner.GradleRunner;
import org.gradle.testkit.runner.TaskOutcome;
import org.junit.jupiter.api.Test;

/**
 * Verifies GWT launches with a classpath argument file, including on Configuration Cache reuse.
 */
class GwtClasspathFunctionalTest extends AbstractGwtTest {

  @Test
  void compilesWithClasspathArgumentFileAndReusesConfigurationCache() throws IOException {
    setupSampleProject();
    Path module = Path.of("com/example/MyModule.gwt.xml");
    Path additionalSources = projectDir.toPath().resolve("additional sources");
    Files.createDirectories(additionalSources.resolve(module.getParent()));
    Files.move(projectDir.toPath().resolve("src/main/java").resolve(module),
        additionalSources.resolve(module));

    Files.writeString(projectDir.toPath().resolve("build.gradle"), """

        tasks.named('gwtCompile') {
          classpath += files('additional sources')
        }
        """, StandardOpenOption.APPEND);

    GradleRunner runner = GradleRunner.create()
        .withPluginClasspath()
        .withProjectDir(projectDir)
        .withArguments("gwtCompile", "--rerun", "--configuration-cache", "--info", "--stacktrace");

    BuildResult firstBuild = runner.build();
    assertSuccessfulCompilation(firstBuild);

    BuildResult secondBuild = runner.build();
    assertSuccessfulCompilation(secondBuild);
    assertThat(secondBuild.getOutput()).contains("Reusing configuration cache.");
  }

  private void assertSuccessfulCompilation(BuildResult result) {
    assertThat(result.task(":gwtCompile"))
        .isNotNull()
        .extracting(BuildTask::getOutcome)
        .isEqualTo(TaskOutcome.SUCCESS);
    assertThat(result.getOutput()).contains("Compilation succeeded", "Linking succeeded");
    assertThat(result.getOutput().lines()
        .filter(line -> line.startsWith("Starting process ") && line.contains(COMPILER_CLASS)))
        .singleElement()
        .satisfies(command -> assertThat(command)
            .containsPattern("@.+[/\\\\]classpath\\.args")
            .doesNotContain("gradle-javaexec-classpath"));
  }
}
