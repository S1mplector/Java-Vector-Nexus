package com.jvn.licensing;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AgreementPageTest {
  @Test void oneReceiptAcrossBothWindows(@TempDir Path directory) throws Exception {
    var store = new AcceptanceStore(directory.resolve("legal"));
    var terms = LicenseTerms.bundled();
    var hub = new AgreementPage(store, terms, "test", "hub-checkbox-v1");
    var editor = new AgreementPage(store, terms, "test", "editor-checkbox-v1");
    assertEquals(hub.details(), editor.details());
    assertThrows(IllegalArgumentException.class, () -> hub.save("Reader", "", false));
    assertThrows(IllegalArgumentException.class, () -> editor.save("  ", "", true));
    assertFalse(Files.exists(store.root()));
    var copy = editor.saveDocuments(directory);
    assertEquals(terms.license(), Files.readString(copy.resolve("LICENSE.md")));
    assertEquals(terms.terms(), Files.readString(copy.resolve("TERMS.md")));
    hub.save("Reader", "", true);
    assertEquals(AcceptanceStore.State.CURRENT, editor.status().state());
    assertEquals(hub.status().receipt(), editor.status().receipt());
  }
}
