package com.jvn.editor.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class WhatsNewCatalogTest {

  @Test
  void requestsPopupOnlyWhenVersionChanges() {
    assertTrue(WhatsNewCatalog.shouldShow("v0.5.0", ""));
    assertTrue(WhatsNewCatalog.shouldShow("v0.5.0", "v0.4.3.1"));
    assertTrue(WhatsNewCatalog.shouldShow("v0.5.0", "v0.5.0 Beta"));
    assertFalse(WhatsNewCatalog.shouldShow("v0.5.0", " v0.5.0 "));
    assertFalse(WhatsNewCatalog.shouldShow("", "v0.4.1"));
  }

  @Test
  void assetLabelingReleaseContainsCuratedDetailedNotes() {
    WhatsNewCatalog.Release release = WhatsNewCatalog.forVersion("v0.5.0");

    assertTrue(release.curated());
    assertEquals("v0.5.0", release.versionLabel());
    assertTrue(release.summary().contains("asset labeling"));
    assertEquals(4, release.sections().size());
    assertTrue(release.sections().get(0).title().contains("asset labels"));
  }

  @Test
  void packagedEngineHasCuratedNotes() throws java.io.IOException {
    String version = com.jvn.licensing.LicenseTerms.applicationVersion();
    var release = WhatsNewCatalog.forVersion("v" + version);
    assertTrue(release.curated(), "Missing release notes for " + version);
  }

  @Test
  void publishedWorkspaceNotesIncludePackagedPreviews() {
    var release = WhatsNewCatalog.forVersion("v0.9.0");
    assertEquals("Run workspace", release.sections().getFirst().title());
    var patch = WhatsNewCatalog.forVersion("v0.9.1");
    assertEquals("Build & Publish", patch.sections().getFirst().title());
    for (var section : java.util.stream.Stream.concat(release.sections().stream(), patch.sections().stream()).toList()) {
      if (section.preview() != null) {
        org.junit.jupiter.api.Assertions.assertNotNull(
            WhatsNewDialog.class.getResource("release/" + section.preview()), section.title());
      }
    }
  }

  @Test
  void maturityBuildUsesNumericReleaseNotesButKeepsFullLabel() {
    WhatsNewCatalog.Release release = WhatsNewCatalog.forVersion("v0.5.0 Beta");

    assertTrue(release.curated());
    assertEquals("v0.5.0 Beta", release.versionLabel());
  }

  @Test
  void unknownVersionStillGetsGracefulVersionSpecificScreen() {
    WhatsNewCatalog.Release release = WhatsNewCatalog.forVersion("v9.1.0");

    assertFalse(release.curated());
    assertEquals("v9.1.0", release.versionLabel());
    assertFalse(release.sections().isEmpty());
  }
}
