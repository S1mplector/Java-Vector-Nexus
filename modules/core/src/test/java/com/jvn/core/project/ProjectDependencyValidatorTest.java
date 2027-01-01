package com.jvn.core.project;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ProjectDependencyValidatorTest {

  @Test
  void releasePatternsAreNotPlayerAssets(@TempDir Path root) throws Exception {
    write(root.resolve("jvn.project"), "name=Demo\nversion=1.0.0\nentryVns=scripts/main.vns\n");
    write(root.resolve("scripts/main.vns"), "Narrator \"Ready.\"\n");
    write(root.resolve("config/release/jvn-release.properties"),
        "variant.demo.exclude.1=assets/bonus/**\nprofile.release.update.privateKey=keys/private.pem\n");
    write(root.resolve("config/ui.properties"), "background=assets/missing.png\n");
    var findings = ProjectDependencyValidator.inspect(root).findings();
    assertFalse(findings.stream().anyMatch(f -> f.location().startsWith("config/release/")));
    assertTrue(findings.stream().anyMatch(f -> f.location().equals("config/ui.properties:1")));
  }

  @Test
  void reportsMissingUnusedAndBrokenRuntimeReferences() throws Exception {
    Path root = Files.createTempDirectory("jvn-dependency-scan-");
    write(root.resolve("jvn.project"), """
        name=Dependency Scan Demo
        version=1.0.0
        type=vn
        entryVns=story/prologue.vns
        """);
    write(root.resolve("config/locales/en.properties"), "hello=Hello\n");
    write(root.resolve("config/menu/menu.registry"), "menus=main\n");
    write(root.resolve("config/menu/menus/main.menu"), """
        layout=default
        defaultItemStyle=default
        items=gallery
        item.gallery.label=Gallery
        item.gallery.action=open_menu
        item.gallery.target=missing_gallery
        """);
    write(root.resolve("scripts/story/prologue.vns"), """
        @background park assets/backgrounds/park.png
        @background missing assets/backgrounds/missing.png
        @charimg hero neutral assets/characters/hero.png
        @charlayer hero base assets/characters/hero_base.png
        @chargroup hero head pivot=0.5,0.28 \\
          $base | \\
          assets/characters/hero_head.png
        @charpreset hero special $base | assets/characters/hero_smile.png
        @stagepreset sunset config/stage/sunset.stagepreset

        [stage missing_stage]
        [bgm "assets/audio/bgm/theme.ogg"]
        [sfx "assets/audio/sfx/click.ogg"]
        [call jes_timeline missing_timeline]
        Hero "Ready."
        """);
    write(root.resolve("scripts/story/config/stage/sunset.stagepreset"), """
        jvn.stagePreset.id=sunset
        background=park
        lights=0
        """);
    write(root.resolve("scripts/timelines/hero_intro.jes"), """
        timeline {
          playAudio "assets/audio/sfx/hit.ogg" {
            channel: sfx
          }
        }
        """);
    write(root.resolve("assets/backgrounds/park.png"), "");
    write(root.resolve("assets/backgrounds/unused.png"), "");
    write(root.resolve("assets/characters/hero.png"), "");
    write(root.resolve("assets/characters/hero_base.png"), "");
    write(root.resolve("assets/characters/hero_head.png"), "");
    write(root.resolve("assets/characters/hero_smile.png"), "");
    write(root.resolve("assets/audio/bgm/theme.ogg"), "");
    write(root.resolve("assets/audio/sfx/click.ogg"), "");
    write(root.resolve("assets/audio/sfx/hit.ogg"), "");

    ProjectDependencyValidator.Report report = ProjectDependencyValidator.inspect(root);

    assertFalse(report.hasBlockingIssues());
    assertTrue(hasFinding(report, ProjectDependencyValidator.Severity.WARNING, "asset",
        "assets/backgrounds/missing.png"));
    assertTrue(hasFinding(report, ProjectDependencyValidator.Severity.INFO, "asset",
        "assets/backgrounds/unused.png"));
    assertTrue(hasFinding(report, ProjectDependencyValidator.Severity.WARNING, "stage-preset",
        "missing_stage"));
    assertTrue(hasFinding(report, ProjectDependencyValidator.Severity.WARNING, "timeline",
        "missing_timeline"));
    assertTrue(hasFinding(report, ProjectDependencyValidator.Severity.WARNING, "menu",
        "missing_gallery"));
    assertFalse(hasFinding(report, ProjectDependencyValidator.Severity.INFO, "asset",
        "assets/characters/hero_head.png"));
    assertFalse(report.findings().stream().anyMatch(f ->
        f.target() != null && f.target().contains("pivot=0.5")));
  }

  @Test
  void treatsMissingEntryScriptAsPackagingBlocker() throws Exception {
    Path root = Files.createTempDirectory("jvn-dependency-packaging-");
    write(root.resolve("jvn.project"), """
        name=Broken Demo
        version=1.0.0
        type=vn
        entryVns=story/missing.vns
        """);
    write(root.resolve("config/locales/en.properties"), "hello=Hello\n");

    ProjectDependencyValidator.Report report = ProjectDependencyValidator.inspect(root);

    assertTrue(report.hasBlockingIssues());
    assertTrue(hasFinding(report, ProjectDependencyValidator.Severity.ERROR, "packaging",
        "story/missing.vns"));
  }

  @Test
  void reportsInlineJavaCompilerRequirementOnceWithSourceLocation() throws Exception {
    Path root = Files.createTempDirectory("jvn-dependency-inline-java-");
    write(root.resolve("jvn.project"), """
        name=Inline Java Demo
        type=vn
        entryVns=story/main.vns
        """);
    write(root.resolve("scripts/story/main.vns"), """
        @scenario main
        [java]
        state.setVariable("ready", true);
        [/java]
        $ state.setVariable("score", 1);
        """);

    ProjectDependencyValidator.Report report = ProjectDependencyValidator.inspect(root);

    assertTrue(hasFinding(report, ProjectDependencyValidator.Severity.WARNING, "packaging",
        "jdk.compiler"));
    long compilerFindings = report.findings().stream()
        .filter(f -> "jdk.compiler".equals(f.target()))
        .count();
    assertTrue(compilerFindings == 1);
    assertTrue(report.findings().stream().anyMatch(f ->
        "jdk.compiler".equals(f.target()) && f.location().equals("scripts/story/main.vns:2")));
  }

  @Test
  void followsBranchesChoicesRecursionAndLocalGoto(@TempDir Path root) throws Exception {
    write(root.resolve("jvn.project"), "type=vn\nentryVns=main.vns\n");
    write(root.resolve("scripts/main.vns"), """
        @scenario route
        [if flag goto alternative]
        [call setup]
        [goto options]
        @label abandoned
        [end]
        @label setup
        [if repeat]
        [call setup]
        [endif]
        [return]
        @label alternative
        [jump options]
        @label options
        > Left -> one
        > Right -> two
        @label skipped
        [end]
        @label one
        [jump options]
        @label two
        [goto missing]
        [end]
        """);

    var report = ProjectDependencyValidator.inspect(root);
    assertFalse(report.hasBlockingIssues(), report.findings().toString());
    var flow = report.findings().stream().filter(f -> "flow".equals(f.category())).toList();
    assertEquals(3, flow.size(), flow.toString());
    assertTrue(flow.stream().anyMatch(f -> f.location().equals("scripts/main.vns:5")
        && f.target().equals("abandoned") && f.severity() == ProjectDependencyValidator.Severity.INFO));
    assertTrue(flow.stream().anyMatch(f -> f.target().equals("skipped")));
    assertTrue(flow.stream().anyMatch(f -> f.target().equals("missing")
        && f.severity() == ProjectDependencyValidator.Severity.WARNING));
  }

  @Test
  void reportsAllBrokenTargetsAtTheirActualSourceLines(@TempDir Path root) throws Exception {
    write(root.resolve("jvn.project"), "type=vn\nentryVns=main.vns\n");
    write(root.resolve("scripts/main.vns"), """
        @scenario route
        @include shared/scene.vns
        [call other]
        """);
    write(root.resolve("scripts/shared/scene.vns"), "[jump absent]\n> Next -> wrong\n");
    var report = ProjectDependencyValidator.inspect(root);
    var errors = report.bySeverity(ProjectDependencyValidator.Severity.ERROR);
    assertEquals(3, errors.size(), errors.toString());
    assertTrue(errors.stream().anyMatch(f -> f.location().equals("scripts/shared/scene.vns:1")
        && f.message().contains("absent")));
    assertTrue(errors.stream().anyMatch(f -> f.location().equals("scripts/shared/scene.vns:2")
        && f.message().contains("wrong")));
    assertTrue(errors.stream().anyMatch(f -> f.location().equals("scripts/main.vns:3")
        && f.message().contains("other")));
  }

  @Test
  void fragmentCanJumpToLabelInParentButCannotBeAnIndependentEntry(@TempDir Path root) throws Exception {
    write(root.resolve("jvn.project"), "type=vn\nentryVns=main.vns\n");
    write(root.resolve("scripts/main.vns"), "@include fragment.vns\n@label done\n[end]\n");
    write(root.resolve("scripts/fragment.vns"), "[jump done]\n");
    var report = ProjectDependencyValidator.inspect(root);
    assertFalse(report.hasBlockingIssues(), report.findings().toString());
    write(root.resolve("jvn.project"), "type=vn\nentryVns=fragment.vns\n");
    assertTrue(ProjectDependencyValidator.inspect(root).hasBlockingIssues());
  }

  @Test
  void checksExportNamesCaseAndJesEntryWithoutRequiringVns(@TempDir Path root) throws Exception {
    write(root.resolve("jvn.project"), "type=jes\nentryJes=scripts/main.jes\n");
    write(root.resolve("scripts/main.jes"), "");
    write(root.resolve("assets/images/Title.png"), "");
    write(root.resolve("config/theme.properties"), "image=assets/images/title.png\n");
    if (root.getFileSystem().getSeparator().equals("/")) {
      write(root.resolve("assets/images/CON.png"), "");
    }
    boolean distinct = Files.notExists(root.resolve("assets/images/TITLE.png"));
    if (distinct) write(root.resolve("assets/images/TITLE.png"), "");

    var report = ProjectDependencyValidator.inspect(root);
    assertFalse(report.hasBlockingIssues(), report.findings().toString());
    assertTrue(report.findings().stream().anyMatch(f -> f.message().contains("different filename casing")));
    if (distinct) {
      assertTrue(report.findings().stream().anyMatch(f -> f.message().contains("differ only in case")));
    }
    if (root.getFileSystem().getSeparator().equals("/")) {
      assertTrue(hasFinding(report, ProjectDependencyValidator.Severity.WARNING, "packaging", "assets/images/CON.png"));
    }
  }

  @Test
  void matchesQuotedPathsWithHashAndIgnoresTrailingComments(@TempDir Path root) throws Exception {
    write(root.resolve("jvn.project"), "type=vn\nentryVns=main.vns\n");
    write(root.resolve("scripts/main.vns"), """
        @background room "assets/backgrounds/room #1.png" # day
        @charimg ari happy "assets/characters/ari/happy eyes.png" # eyes
        [end]
        """);
    write(root.resolve("assets/backgrounds/room #1.png"), "");
    write(root.resolve("assets/characters/ari/happy eyes.png"), "");
    var report = ProjectDependencyValidator.inspect(root);
    assertEquals(report.knownAssets(), report.referencedAssets());
    assertTrue(report.referencedAssets().contains("assets/backgrounds/room #1.png"));
    assertFalse(report.findings().stream().anyMatch(f -> f.category().equals("asset")),
        report.findings().toString());
  }

  private static boolean hasFinding(
      ProjectDependencyValidator.Report report,
      ProjectDependencyValidator.Severity severity,
      String category,
      String target
  ) {
    return report.findings().stream().anyMatch(f ->
        f.severity() == severity
            && category.equals(f.category())
            && target.equals(f.target()));
  }

  private static void write(Path file, String content) throws Exception {
    Files.createDirectories(file.getParent());
    Files.writeString(file, content);
  }
}
