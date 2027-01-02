package com.jvn.editor.ui;

import javafx.geometry.Orientation;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.SplitPane;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TitledPane;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;

/**
 * The lists beside the viewport of the Scene Lighting Studio in its wide layout: lights and shadow casters in
 * one tab, and the scene's entities in another.
 *
 * <p>The lists aren't copies. The same controls belong to the compact inspector in the narrow layout, and
 * {@link #setDocked} moves them between the two. This keeps their selection and listeners, and a control can
 * only be shown in one place at a time anyway.
 */
final class LightingStudioOutliner extends TabPane {
  private final BorderPane compactLights;
  private final BorderPane compactCasters;
  private final TitledPane compactScene;
  private final ListView<?> lights;
  private final ListView<?> casters;
  private final Node sceneEntities;
  private final BorderPane lightSection;
  private final BorderPane casterSection;
  private final Tab sceneTab = new Tab("Scene");
  private final double compactLightHeight;
  private final double compactCasterHeight;
  private boolean docked;

  /**
   * Creates the outliner without content. The lists stay in the compact inspector until {@link #setDocked} is
   * called.
   *
   * <p>In the wide layout, the inspector shows the settings of one kind of entry at a time. It is therefore
   * told to switch when one of the lists gets the focus or an entry is added.
   *
   * @param compactLights place of the list of lights in the compact inspector
   * @param lights the list of lights
   * @param inspectLight shows the settings of lights in the inspector
   * @param addLight adds a light
   * @param compactCasters place of the list of shadow casters in the compact inspector
   * @param casters the list of shadow casters
   * @param inspectCaster shows the settings of shadow casters in the inspector
   * @param addCaster adds a shadow caster
   * @param compactScene section of the compact inspector whose content becomes the tab {@code Scene}
   */
  LightingStudioOutliner(BorderPane compactLights, ListView<?> lights, Runnable inspectLight, Runnable addLight,
      BorderPane compactCasters, ListView<?> casters, Runnable inspectCaster, Runnable addCaster,
      TitledPane compactScene) {
    this.compactLights = compactLights;
    this.compactCasters = compactCasters;
    this.compactScene = compactScene;
    this.lights = lights;
    this.casters = casters;
    this.sceneEntities = compactScene.getContent();
    compactLightHeight = lights.getMaxHeight();
    compactCasterHeight = casters.getMaxHeight();
    lightSection = section("Lights", "Add light", inspectLight, addLight);
    casterSection = section("Shadow casters", "Add shadow caster", inspectCaster, addCaster);
    lights.focusedProperty().addListener((obs, old, focused) -> { if (docked && focused) inspectLight.run(); });
    casters.focusedProperty().addListener((obs, old, focused) -> { if (docked && focused) inspectCaster.run(); });
    SplitPane lists = new SplitPane(lightSection, casterSection);
    lists.setOrientation(Orientation.VERTICAL);
    setTabClosingPolicy(TabClosingPolicy.UNAVAILABLE);
    getTabs().addAll(new Tab("Outliner", lists), sceneTab);
    getStyleClass().add("lighting-outliner");
    setId("lighting-outliner");
    setPrefWidth(224);
  }

  /**
   * Moves the lists into this outliner or back to the compact inspector. Nothing happens if they are already
   * there.
   *
   * <p>In the outliner, the lists fill the space they get. Back in the inspector, they have the limited height
   * that they had when this object was created. The inspector's scene section is hidden while its content is
   * elsewhere.
   *
   * @param wide whether the wide layout is used and the lists belong in this outliner
   */
  void setDocked(boolean wide) {
    if (wide == docked) return;
    docked = wide;
    if (wide) {
      compactLights.setCenter(null);
      compactCasters.setCenter(null);
      compactScene.setContent(null);
      lightSection.setCenter(lights);
      casterSection.setCenter(casters);
      sceneTab.setContent(sceneEntities);
    } else {
      lightSection.setCenter(null);
      casterSection.setCenter(null);
      sceneTab.setContent(null);
      compactLights.setCenter(lights);
      compactCasters.setCenter(casters);
      compactScene.setContent(sceneEntities);
    }
    lights.setMaxHeight(wide ? Double.MAX_VALUE : compactLightHeight);
    casters.setMaxHeight(wide ? Double.MAX_VALUE : compactCasterHeight);
    compactScene.setManaged(!wide);
    compactScene.setVisible(!wide);
  }

  /**
   * Creates a section with a title and a button that adds an entry. The space for the list stays empty until
   * the lists are moved here.
   *
   * @param name title of the section
   * @param action what the button does, for its tooltip and for screen readers
   * @param inspect runs before {@code add}, so that the settings of the new entry are visible
   * @param add adds an entry
   */
  private static BorderPane section(String name, String action, Runnable inspect, Runnable add) {
    Label title = new Label(name);
    Region spacer = new Region();
    HBox.setHgrow(spacer, Priority.ALWAYS);
    Button button = new Button("", CssIcon.plus());
    button.setAccessibleText(action);
    button.setTooltip(new Tooltip(action));
    button.setOnAction(event -> { inspect.run(); add.run(); });
    HBox header = new HBox(6, title, spacer, button);
    header.setAlignment(Pos.CENTER_LEFT);
    header.getStyleClass().add("lighting-outliner-header");
    BorderPane section = new BorderPane();
    section.setTop(header);
    return section;
  }
}
