package com.jvn.core.localization;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;

import com.jvn.core.assets.AssetCatalog;
import com.jvn.core.assets.ClasspathAssetManager;
import com.jvn.core.assets.FilesystemAssetManager;

class LocalizationTest {

  @Test
  void loadsProjectRootStringTablesThroughAssetCatalogOverlay() throws Exception {
    Path root = Files.createTempDirectory("jvn-localization-");
    Files.createDirectories(root.resolve("game/strings"));
    Files.writeString(root.resolve("game/strings/ja.properties"), "menu.start=Start JA\n");

    AssetCatalog.setDefaultManager(new FilesystemAssetManager(root));
    try {
      Localization.init("ja", Thread.currentThread().getContextClassLoader());
      assertEquals("Start JA", Localization.t("menu.start"));
    } finally {
      AssetCatalog.setDefaultManager(new ClasspathAssetManager());
      Localization.init("en", Thread.currentThread().getContextClassLoader());
    }
  }

  @Test
  void sourceKeysMatchThoseInExistingCatalogs() {
    for (int repeat = 0; repeat < 2; repeat++) {
      assertEquals("source.365f992a0a10", Localization.sourceKey("Start Game"));
      assertEquals("source.365f992a0a10", Localization.sourceKey("  Start Game\n"));
      assertEquals("source.185849a6d750", Localization.sourceKey("The rain\r\nstopped"));
      assertEquals("source.a9a2f1573398", Localization.sourceKey("\u00e9 \u30b2\u30fc\u30e0"));
    }
    assertEquals(Localization.sourceKey(""), Localization.sourceKey(null));
    String longText = "word ".repeat(2000);
    assertEquals(Localization.sourceKey(longText.trim()), Localization.sourceKey(longText));
  }

  @Test
  void translationsOfAnEarlierLocaleAreNotKept() throws Exception {
    Path root = Files.createTempDirectory("jvn-localization-switch-");
    Files.createDirectories(root.resolve("config/locales"));
    String key = Localization.sourceKey("Start Game");
    Files.writeString(root.resolve("config/locales/de.properties"), key + "=Spiel starten\n");
    Files.writeString(root.resolve("config/locales/fr.properties"), key + "=Commencer\n");

    AssetCatalog.setDefaultManager(new FilesystemAssetManager(root));
    try {
      Localization.init("de", Thread.currentThread().getContextClassLoader());
      assertEquals("Spiel starten", Localization.translateText("Start Game"));
      Localization.init("fr", Thread.currentThread().getContextClassLoader());
      assertEquals("Commencer", Localization.translateText("Start Game"));
    } finally {
      AssetCatalog.setDefaultManager(new ClasspathAssetManager());
      Localization.init("en", Thread.currentThread().getContextClassLoader());
    }
  }

  @Test
  void loadsUtf8ConfigLocalesAndTranslatesSourceText() throws Exception {
    Path root = Files.createTempDirectory("jvn-localization-config-");
    Files.createDirectories(root.resolve("config/locales"));
    String key = Localization.sourceKey("Start Game");
    Files.writeString(root.resolve("config/locales/ja.properties"), key + "=ゲーム開始\nmenu.start=始める\n");

    AssetCatalog.setDefaultManager(new FilesystemAssetManager(root));
    try {
      Localization.init("ja", Thread.currentThread().getContextClassLoader());
      assertEquals("始める", Localization.t("menu.start"));
      assertEquals("ゲーム開始", Localization.tSource("Start Game"));
      assertEquals("ゲーム開始", Localization.translateText("Start Game"));
    } finally {
      AssetCatalog.setDefaultManager(new ClasspathAssetManager());
      Localization.init("en", Thread.currentThread().getContextClassLoader());
    }
  }

  @Test
  void textsMissingInAProjectFileComeFromTheOtherFiles() throws Exception {
    Path root = Files.createTempDirectory("jvn-localization-layers-");
    Files.createDirectories(root.resolve("config/locales"));
    Files.createDirectories(root.resolve("game/strings"));
    Files.writeString(root.resolve("config/locales/ja.properties"), "menu.start=始める\nmenu.main.hints=\n");
    Files.writeString(root.resolve("config/locales/en.properties"), "menu.start=Start\nmenu.main.hints=Enter\nchapter=Chapter\n");
    Files.writeString(root.resolve("game/strings/en.properties"), "chapter=Old chapter\nhud.skip=SKIP\n");

    AssetCatalog.setDefaultManager(new FilesystemAssetManager(root));
    try {
      Localization.init("ja", null);
      assertEquals("始める", Localization.t("menu.start"));
      assertEquals("Chapter", Localization.t("chapter"));
      assertEquals("SKIP", Localization.t("hud.skip"));
      assertEquals("", Localization.t("menu.main.hints"), "an author can hide a text on purpose");
      assertEquals("no.such.key", Localization.t("no.such.key"));
    } finally {
      AssetCatalog.setDefaultManager(new ClasspathAssetManager());
      Localization.init("en", Thread.currentThread().getContextClassLoader());
    }
  }

  @Test
  void projectFilesDontHideTheTextsOfTheEngine() throws Exception {
    Path root = Files.createTempDirectory("jvn-localization-engine-");
    Files.createDirectories(root.resolve("game/strings"));
    Files.writeString(root.resolve("game/strings/en.properties"), "menu.start=Begin\n");
    Path engine = Files.createTempDirectory("jvn-localization-classpath-");
    Files.createDirectories(engine.resolve("game/strings"));
    Files.writeString(engine.resolve("game/strings/en.properties"), "menu.start=Start\ncommon.back=Back\n");

    AssetCatalog.setDefaultManager(new FilesystemAssetManager(root));
    try (var classpath = new java.net.URLClassLoader(new java.net.URL[] {engine.toUri().toURL()}, null)) {
      Localization.init("en", classpath);
      assertEquals("Begin", Localization.t("menu.start"));
      assertEquals("Back", Localization.t("common.back"));
    } finally {
      AssetCatalog.setDefaultManager(new ClasspathAssetManager());
      Localization.init("en", Thread.currentThread().getContextClassLoader());
    }
  }

  @Test
  void untranslatedStoryTextStaysInItsOriginalLanguage() throws Exception {
    Path root = Files.createTempDirectory("jvn-localization-empty-");
    Files.createDirectories(root.resolve("config/locales"));
    String done = Localization.sourceKey("Guten Morgen.");
    String empty = Localization.sourceKey("Bis morgen.");
    String absent = Localization.sourceKey("Gute Nacht.");
    Files.writeString(root.resolve("config/locales/ja.properties"), done + "=おはよう。\n" + empty + "=\n");
    Files.writeString(root.resolve("config/locales/en.properties"),
        done + "=Good morning.\n" + empty + "=See you.\n" + absent + "=Good night.\n");

    AssetCatalog.setDefaultManager(new FilesystemAssetManager(root));
    try {
      Localization.init("ja", null);
      assertEquals("おはよう。", Localization.translateText("Guten Morgen."));
      assertEquals("Bis morgen.", Localization.translateText("Bis morgen."));
      assertEquals("Gute Nacht.", Localization.translateText("Gute Nacht."));
    } finally {
      AssetCatalog.setDefaultManager(new ClasspathAssetManager());
      Localization.init("en", Thread.currentThread().getContextClassLoader());
    }
  }

  @Test
  void aDamagedFileDoesNotStopTheGame() throws Exception {
    Path root = Files.createTempDirectory("jvn-localization-damaged-");
    Files.createDirectories(root.resolve("config/locales"));
    Files.writeString(root.resolve("config/locales/ja.properties"), "menu.start=\\u12\n");
    Files.writeString(root.resolve("config/locales/en.properties"), "menu.start=Start\n");

    AssetCatalog.setDefaultManager(new FilesystemAssetManager(root));
    try {
      Localization.init("ja", null);
      assertEquals("Start", Localization.t("menu.start"));
    } finally {
      AssetCatalog.setDefaultManager(new ClasspathAssetManager());
      Localization.init("en", Thread.currentThread().getContextClassLoader());
    }
  }
}
