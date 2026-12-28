package com.jvn.editor.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.jvn.fx.testkit.FxToolkit;
import com.jvn.fx.testkit.FxToolkitExtension;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Objects;
import java.util.Properties;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.function.Predicate;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.SplitPane;
import javafx.scene.control.TabPane;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.TitledPane;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.BorderPane;
import javafx.stage.Popup;
import javafx.stage.Stage;
import javafx.stage.Window;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** Uses the controls of the three image tools on a small project, to check what they have in common. */
@ExtendWith(FxToolkitExtension.class)
class ImageToolsFxTest {
  private static final String EYES = "assets/characters/hero/eyes/";
  private static final String MOUTH = "assets/characters/hero/mouth/";
  private static final String ROOM = "assets/backgrounds/room.png";

  @TempDir Path project;

  /** Creates a character with two eyes and three mouths, and a background. */
  @BeforeEach
  void createImages() throws Exception {
    for (String image : List.of(EYES + "angry.png", EYES + "calm.png",
        MOUTH + "frown.png", MOUTH + "open.png", MOUTH + "smile.png", ROOM)) {
      Path file = project.resolve(image);
      Files.createDirectories(file.getParent());
      ImageIO.write(new BufferedImage(4, 4, BufferedImage.TYPE_INT_ARGB), "png", file.toFile());
    }
  }

  @Test
  void typedAttributesAndShortformsSelectImages() throws Exception {
    checkTypedAttributes(openAttributes());
    checkTypedAttributes(openVisualizer());
  }

  private static void checkTypedAttributes(BorderPane tool) throws Exception {
    FxToolkit.runFx(() -> {
      TextField typed = field(tool, "eyes=angry");
      typed.setText("eye=calm lips:smile");
      assertEquals("calm", chosen(tool, "calm"));
      assertEquals("smile", chosen(tool, "smile"));
      typed.setText("eyes=none mouth=smi");
      assertEquals("(none)", chosen(tool, "calm"));
      assertEquals("smile", chosen(tool, "smile"));
      typed.setText("hat=red mouth=unknown");
      assertEquals("smile", chosen(tool, "smile"));

      only(tool, TextArea.class, area -> area.getText().contains("# happy"))
          .setText("# comment\nupset = eyes_angry mouth_frown\nhappy = eyes=calm mouth=open");
      ComboBox<?> shortforms = only(tool, ComboBox.class, box -> "Shortform".equals(box.getPromptText()));
      assertEquals(List.of("upset", "happy"), List.copyOf(shortforms.getItems()));
      shortforms.getSelectionModel().select(1);
      button(tool, "Apply selected shortform").fire();
      assertEquals("calm", chosen(tool, "calm"));
      assertEquals("open", chosen(tool, "smile"));
      assertTrue(shows(tool, "Applied shortform: happy"));
      return null;
    });
  }

  @Test
  void filterShowsGroupsByNameOrImage() throws Exception {
    for (BorderPane tool : List.of(openAttributes(), openVisualizer())) {
      FxToolkit.runFx(() -> {
        TextField filter = field(tool, "Filter attributes");
        filter.setText("eyes");
        assertEquals(1, optionBoxes(tool).size());
        filter.setText("Smile");
        assertEquals("smile", label(optionBoxes(tool).getFirst(), 3));
        filter.setText("nothing like this");
        assertTrue(optionBoxes(tool).isEmpty());
        filter.setText("");
        assertEquals(2, optionBoxes(tool).size());
        return null;
      });
    }
  }

  @Test
  void nextFromNoneStartsAtTheFirstImage() throws Exception {
    BorderPane attributes = openAttributes();
    BorderPane visualizer = openVisualizer();
    FxToolkit.runFx(() -> {
      checkCycling(attributes, "Next option", "Previous option");
      checkCycling(visualizer, "Cycle this group forward", "Cycle this group backward");
      checkSwapping(attributes, "Mark all groups for swapping", "Swap marked groups to next option");
      checkSwapping(visualizer, null, "Swap next on marked groups");
      return null;
    });
  }

  private static void checkCycling(BorderPane tool, String next, String previous) {
    field(tool, "Filter attributes").setText("mouth");
    ComboBox<?> box = optionBoxes(tool).getFirst();
    box.getSelectionModel().select(0);
    button(tool, next).fire();
    assertEquals("frown", label(box, box.getSelectionModel().getSelectedIndex()));
    button(tool, previous).fire();
    assertEquals("smile", label(box, box.getSelectionModel().getSelectedIndex()));
    button(tool, next).fire();
    assertEquals("frown", label(box, box.getSelectionModel().getSelectedIndex()));
  }

  private static void checkSwapping(BorderPane tool, String markAll, String swap) {
    if (markAll != null) {
      button(tool, markAll).fire();
    } else {
      find(tool, CheckBox.class, check -> check.getTooltip() != null
          && "Mark this group for quick swapping".equals(check.getTooltip().getText())).forEach(check -> check.setSelected(true));
    }
    ComboBox<?> box = optionBoxes(tool).getFirst();
    box.getSelectionModel().select(0);
    button(tool, swap).fire();
    assertEquals("frown", label(box, box.getSelectionModel().getSelectedIndex()));
  }

  @Test
  void quickExportsWriteToTheRememberedFolder() throws Exception {
    Path folder = project.resolve("exports/new");
    checkExports(openVisualizer(folder), ".jvn/layered-image-visualizer.properties", folder,
        List.of("PNG", "Layer Setup", "Save Charpreset", "PNG + Setup"), Set.of("png", "layersetup", "vns"));
    Path second = project.resolve("exports/light");
    checkExports(openStudio(second), ".jvn/image-tint-tool.properties", second,
        List.of("PNG", "Setup", "Stage", "PNG + Setup + Stage"), Set.of("png", "tintsetup", "stagepreset"));
  }

  private void checkExports(BorderPane tool, String stateFile, Path folder, List<String> buttons, Set<String> types)
      throws Exception {
    FxToolkit.runFx(() -> {
      for (String text : buttons) {
        only(tool, Button.class, button -> text.equals(button.getText())).fire();
        assertTrue(find(tool, Label.class, label -> label.getText().startsWith("Exported ")
            && label.getText().contains("exports/")).size() > 0, text);
      }
      try (var files = Files.list(folder)) {
        assertEquals(types, files.map(file -> file.toString().replaceAll(".*\\.", ""))
            .collect(java.util.stream.Collectors.toSet()));
      }
      assertTrue(field(tool, "Project root").getText().startsWith("exports/"));
      dispose(tool);
      return null;
    });
    Properties state = new Properties();
    try (var in = Files.newInputStream(project.resolve(stateFile))) {
      state.load(in);
    }
    assertEquals(folder.toFile(), new java.io.File(state.getProperty("global.exportDir")));
  }

  @Test
  void studioTagListCanBeSearchedWithTheKeyboard() throws Exception {
    BorderPane studio = openStudio(null);
    FxToolkit.runFx(() -> {
      Stage stage = new Stage();
      try {
        stage.setScene(new Scene(studio, 1200, 800));
        stage.show();
        ComboBox<?> box = only(studio, ComboBox.class, combo -> "Background image tag".equals(combo.getPromptText()));
        press(box, KeyCode.F4);
        Popup popup = openPopup();
        TextField search = (TextField) popup.getContent().getFirst().lookup(".text-field");
        ListView<?> list = (ListView<?>) popup.getContent().getFirst().lookup(".list-view");
        assertEquals("Search assets...", search.getPromptText());
        assertEquals(box.getItems(), list.getItems());
        search.setText("calm");
        assertEquals(List.of(EYES + "calm.png"), List.copyOf(list.getItems()));
        search.setText("no such asset");
        assertTrue(list.getItems().isEmpty());
        press(search, KeyCode.ENTER);
        assertTrue(popup.isShowing());
        search.setText("ROOM");
        press(search, KeyCode.ENTER);
        assertFalse(popup.isShowing());
        assertEquals(ROOM, box.getValue());

        press(box, KeyCode.F4);
        press((TextField) openPopup().getContent().getFirst().lookup(".text-field"), KeyCode.ESCAPE);
        assertTrue(Window.getWindows().stream().noneMatch(Popup.class::isInstance));
        assertEquals(ROOM, box.getValue());

        press(box, KeyCode.F4);
        dispose(studio);
        assertTrue(Window.getWindows().stream().noneMatch(Popup.class::isInstance));
      } finally {
        stage.close();
      }
      return null;
    });
  }

  @ParameterizedTest
  @EnumSource(value = KeyCode.class, names = {"UP", "DOWN", "SPACE", "ENTER", "F4"})
  void openingAListWithTheKeyboardKeepsTheSelection(KeyCode key) throws Exception {
    BorderPane studio = openStudio(null);
    FxToolkit.runFx(() -> {
      Stage stage = new Stage();
      try {
        stage.setScene(new Scene(studio, 1200, 800));
        stage.show();
        ComboBox<?> box = only(studio, ComboBox.class, combo -> "Background image tag".equals(combo.getPromptText()));
        box.getSelectionModel().select(2);
        Object selected = box.getValue();
        press(box, key);
        assertTrue(openPopup().isShowing());
        assertEquals(selected, box.getValue());
      } finally {
        dispose(studio);
        stage.close();
      }
      return null;
    });
  }

  private BorderPane openAttributes() throws Exception {
    return FxToolkit.runFx((Callable<BorderPane>) () -> {
      var tool = new ImageAttributesToolView();
      tool.setProjectRoot(project.toFile());
      return tool;
    });
  }

  private BorderPane openVisualizer() throws Exception {
    return openVisualizer(null);
  }

  private BorderPane openVisualizer(Path exportFolder) throws Exception {
    rememberExportFolder(".jvn/layered-image-visualizer.properties", exportFolder);
    BorderPane tool = FxToolkit.runFx((Callable<BorderPane>) () -> {
      var view = new LayeredImageVisualizerView();
      view.setProjectRoot(project.toFile());
      return view;
    });
    waitFor(() -> optionBoxes(tool).size() == 2);
    return tool;
  }

  private BorderPane openStudio(Path exportFolder) throws Exception {
    rememberExportFolder(".jvn/image-tint-tool.properties", exportFolder);
    BorderPane tool = FxToolkit.runFx((Callable<BorderPane>) () -> {
      var view = new ImageTintToolView();
      view.setProjectRoot(project.toFile());
      return view;
    });
    waitFor(() -> shows(tool, "Scan complete."));
    return tool;
  }

  private void rememberExportFolder(String stateFile, Path folder) throws Exception {
    if (folder == null) return;
    Properties state = new Properties();
    state.setProperty("global.exportDir", folder.toString());
    Path file = project.resolve(stateFile);
    Files.createDirectories(file.getParent());
    try (var out = Files.newOutputStream(file)) {
      state.store(out, null);
    }
  }

  /** Waits for a background scan, checking on the JavaFX thread. */
  private static void waitFor(Callable<Boolean> condition) throws Exception {
    long end = System.nanoTime() + 20_000_000_000L;
    while (!FxToolkit.runFx(condition)) {
      assertTrue(System.nanoTime() < end, "The scan did not finish");
      Thread.sleep(20);
    }
  }

  private static void dispose(BorderPane tool) {
    if (tool instanceof ImageTintToolView studio) studio.dispose();
    if (tool instanceof LayeredImageVisualizerView visualizer) visualizer.dispose();
  }

  private static void press(Node node, KeyCode key) {
    node.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", key, false, false, false, false));
  }

  private static Popup openPopup() {
    return Window.getWindows().stream().filter(Popup.class::isInstance).map(Popup.class::cast).findFirst().orElseThrow();
  }

  /** Returns the label of the image chosen in the group that offers {@code option}. */
  private static String chosen(BorderPane tool, String option) {
    ComboBox<?> box = optionBoxes(tool).stream()
        .filter(candidate -> java.util.stream.IntStream.range(0, candidate.getItems().size())
            .anyMatch(i -> option.equals(label(candidate, i))))
        .findFirst().orElseThrow();
    return label(box, box.getItems().indexOf(box.getValue()));
  }

  /** Returns the visible boxes that choose an image of a group. */
  private static List<ComboBox<?>> optionBoxes(BorderPane tool) {
    return find(tool, ComboBox.class, box -> !box.getItems().isEmpty() && !(box.getItems().getFirst() instanceof String)
        && box.getConverter() != null && "(none)".equals(label(box, 0))).stream().<ComboBox<?>>map(box -> box).toList();
  }

  @SuppressWarnings("unchecked")
  private static String label(ComboBox<?> box, int index) {
    return ((ComboBox<Object>) box).getConverter().toString(box.getItems().get(index));
  }

  private static TextField field(BorderPane tool, String prompt) {
    return only(tool, TextField.class, field -> Objects.toString(field.getPromptText(), "").startsWith(prompt));
  }

  private static Button button(BorderPane tool, String tooltip) {
    return find(tool, Button.class, button -> button.getTooltip() != null
        && tooltip.equals(button.getTooltip().getText())).getFirst();
  }

  private static boolean shows(BorderPane tool, String text) {
    return !find(tool, Label.class, label -> text.equals(label.getText())).isEmpty();
  }

  private static <T extends Node> T only(BorderPane tool, Class<T> type, Predicate<T> filter) {
    List<T> found = find(tool, type, filter);
    assertEquals(1, found.size(), type.getSimpleName());
    return found.getFirst();
  }

  /** Finds controls, including those in tabs and sections that aren't open. */
  private static <T extends Node> List<T> find(Node root, Class<T> type, Predicate<T> filter) {
    Set<Node> nodes = Collections.newSetFromMap(new IdentityHashMap<>());
    List<T> found = new java.util.ArrayList<>();
    collect(root, nodes, type, filter, found);
    return found;
  }

  private static <T extends Node> void collect(Node node, Set<Node> seen, Class<T> type, Predicate<T> filter, List<T> found) {
    if (node == null || !seen.add(node)) return;
    if (type.isInstance(node) && filter.test(type.cast(node))) found.add(type.cast(node));
    if (node instanceof TabPane tabs) tabs.getTabs().forEach(tab -> collect(tab.getContent(), seen, type, filter, found));
    if (node instanceof TitledPane pane) collect(pane.getContent(), seen, type, filter, found);
    if (node instanceof ScrollPane pane) collect(pane.getContent(), seen, type, filter, found);
    if (node instanceof SplitPane pane) pane.getItems().forEach(item -> collect(item, seen, type, filter, found));
    if (node instanceof Parent parent) {
      parent.getChildrenUnmodifiable().forEach(child -> collect(child, seen, type, filter, found));
    }
  }
}
