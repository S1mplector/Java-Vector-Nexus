package com.jvn.editor.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.jvn.editor.ui.build.BuildArtifactExporter;
import com.jvn.editor.ui.build.BuildArtifactService;
import com.jvn.editor.ui.build.BuildArtifactService.ArtifactSummary;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class GameBuildPublisherViewExportTest {
  private static final String NAME = "My Game.zip";
  private static final String SHA256 = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad";
  private static final String CHECKSUM = SHA256 + "  " + NAME + "\n";
  @TempDir Path temp;
  private Path output;
  private Path destination;
  private Path file;
  private Path checksum;
  private ArtifactSummary selected;

  @BeforeEach void setUp() throws Exception {
    output = Files.createDirectory(temp.resolve("output"));
    destination = temp.resolve("export");
    file = Files.writeString(output.resolve(NAME), "abc");
    checksum = Files.writeString(output.resolve(NAME + ".sha256"), CHECKSUM);
    selected = BuildArtifactService.summarizeArtifacts(output.toFile()).getFirst();
  }

  @Test void exportsOnlyTheSelectedPackageAndMatchingChecksum() throws Exception {
    Files.writeString(output.resolve("old.zip"), "old");
    Files.writeString(output.resolve("old.zip.sha256"), "old checksum");
    Files.writeString(output.resolve("report.json"), "metadata");
    Path result = BuildArtifactExporter.export(output, selected, destination);
    assertEquals("abc", Files.readString(result));
    assertEquals(CHECKSUM, Files.readString(destination.resolve(checksum.getFileName())));
    try (var entries = Files.list(destination)) {
      assertEquals(List.of(NAME, NAME + ".sha256"), entries.map(p -> p.getFileName().toString()).sorted().toList());
    }
  }

  @Test void acceptsAnExistingEmptyFolderAndPreservesWindowsLineEndings() throws Exception {
    Files.createDirectory(destination);
    String windows = SHA256.toUpperCase(java.util.Locale.ROOT) + "  " + NAME + "\r\n";
    Files.writeString(checksum, windows);
    BuildArtifactExporter.export(output, selected, destination);
    assertEquals(windows, Files.readString(destination.resolve(checksum.getFileName())));
  }

  @Test void checksBytesEvenWhenSizeAndTimestampHaveNotChanged() throws Exception {
    Files.createDirectory(destination);
    var stamp = Files.getLastModifiedTime(file);
    Files.writeString(file, "bad");
    Files.setLastModifiedTime(file, stamp);
    var failure = assertThrows(IOException.class, () -> BuildArtifactExporter.export(output, selected, destination));
    assertTrue(failure.getMessage().contains("SHA-256 mismatch"));
    try (var entries = Files.list(destination)) {
      assertEquals(0L, entries.count());
    }
  }

  @Test void refusesMissingMalformedMislabeledAndMultiFileChecksums() throws Exception {
    for (String invalid : List.of("bad", SHA256 + "  Other.zip", CHECKSUM + CHECKSUM, "x".repeat(5000))) {
      Files.writeString(checksum, invalid);
      assertThrows(IOException.class, () -> BuildArtifactExporter.export(output, selected, destination));
    }
    Files.delete(checksum);
    assertThrows(IOException.class, () -> BuildArtifactExporter.export(output, selected, destination));
    assertFalse(Files.exists(destination));
  }

  @Test void protectsExistingPackagesAndUnrelatedHiddenFiles() throws Exception {
    Files.createDirectory(destination);
    for (String name : List.of(NAME, NAME + ".sha256", ".notes")) {
      Path existing = Files.writeString(destination.resolve(name), "keep");
      assertThrows(IOException.class, () -> BuildArtifactExporter.export(output, selected, destination));
      assertEquals("keep", Files.readString(existing));
      Files.delete(existing);
    }
  }

  @Test void refusesStaleSelectionTraversalAndDestinationsInsideTheBuildOutput() throws Exception {
    Path nested = output.resolve("share");
    assertThrows(IOException.class, () -> BuildArtifactExporter.export(output, selected, nested));
    assertFalse(Files.exists(nested));
    var forged = new ArtifactSummary("../" + NAME, selected.bytes(), selected.lastModifiedMillis(), true);
    assertThrows(IOException.class, () -> BuildArtifactExporter.export(output, forged, destination));
    Files.writeString(file, "rebuilt");
    assertThrows(IOException.class, () -> BuildArtifactExporter.export(output, selected, destination));
    assertFalse(Files.exists(destination));
  }

  @Test void neverFollowsSymbolicPackageOrChecksumLinks() throws Exception {
    Path actual = Files.move(checksum, temp.resolve("external-checksum"));
    try {
      Files.createSymbolicLink(checksum, actual);
    } catch (UnsupportedOperationException | IOException unavailable) {
      return; // Windows may require additional permissions to create symbolic links.
    }
    assertThrows(IOException.class, () -> BuildArtifactExporter.export(output, selected, destination));
    Files.delete(checksum);
    Files.move(actual, checksum);
    Files.createSymbolicLink(file, Files.move(file, temp.resolve("external-package")));
    assertThrows(IOException.class, () -> BuildArtifactExporter.export(output, selected, destination));
    assertFalse(Files.exists(destination));
  }
}
