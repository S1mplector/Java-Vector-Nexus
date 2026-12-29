package com.jvn.editor.ui;

import com.jvn.core.physics.RigidBody2D;
import com.jvn.core.scene2d.Entity2D;
import com.jvn.core.scene2d.Label2D;
import com.jvn.core.scene2d.Panel2D;
import com.jvn.core.scene2d.ParticleEmitter2D;
import com.jvn.core.scene2d.Sprite2D;
import com.jvn.editor.commands.CommandStack;
import com.jvn.editor.commands.FunctionalCommand;
import com.jvn.editor.commands.SetDoublePropertyCommand;
import com.jvn.scripting.jes.runtime.JesScene2D;
import com.jvn.scripting.jes.runtime.PhysicsBodyEntity2D;
import java.util.Locale;
import java.util.Objects;
import java.util.OptionalDouble;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleSupplier;
import java.util.function.Supplier;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ColorPicker;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;

/**
 * Shows and changes the properties of the entity that is selected in a JES scene. Which fields there are
 * depends on the kind of entity.
 *
 * <p>A field applies its value on Enter or when it loses the focus, and Esc restores the value of the entity.
 * With a {@link CommandStack}, changes can be undone. The scene's file isn't changed. The fields don't follow
 * changes that are made elsewhere; call {@link #setSelection} to read the values again.
 */
public class InspectorView extends VBox {
  private static final double PROPERTY_LABEL_WIDTH = 108;

  private final Consumer<String> setStatus;
  private final Label selectionLabel = new Label("No entity selected");
  private final Label feedbackLabel = new Label("Select an entity in the JES viewport to edit it.");
  private final TextField search = new TextField();
  private final Label noResults = new Label("No matching properties. Press Esc to clear.");
  private final VBox content = new VBox(8);

  @SuppressWarnings("unused")
  private JesScene2D scene;
  private Entity2D selected;
  private CommandStack commands;

  /**
   * Creates the panel with no entity selected.
   *
   * @param setStatus receives each message for the status bar; may be {@code null}
   */
  public InspectorView(Consumer<String> setStatus) {
    this.setStatus = setStatus == null ? ignored -> {} : setStatus;
    getStyleClass().add("sidebar-tool-root");
    setSpacing(0);
    setFillWidth(true);

    Label title = new Label("Inspector");
    title.getStyleClass().add("sidebar-tool-title");
    HBox titleRow = SidebarToolLayout.heading(title, SidebarToolHelp.button(this, "Inspector", """
        The Inspector edits the entity selected in the JES scene viewport.

        Fields are grouped by purpose and change with the selected entity type. Press Enter or
        leave a text/number field to apply it. Valid changes participate in editor undo/redo;
        unchanged values do not create undo entries.

        Invalid numbers are rejected and restored to the current scene value. Alpha values are
        normally between 0 and 1, origins are normalized pivot coordinates, and particle ranges
        should keep minimum values at or below their corresponding maximums."""));

    selectionLabel.getStyleClass().add("sidebar-tool-summary");
    feedbackLabel.getStyleClass().add("sidebar-tool-status");
    selectionLabel.setWrapText(true);
    feedbackLabel.setWrapText(true);

    SidebarToolLayout.filter(this, search, "Find a property or section");
    search.textProperty().addListener((obs, old, text) -> filterProperties());
    noResults.setWrapText(true);
    noResults.getStyleClass().add("sidebar-tool-summary");
    VBox header = SidebarToolLayout.header(titleRow, selectionLabel, search);
    content.setPadding(new Insets(10));
    VBox footer = new VBox(feedbackLabel);
    footer.setPadding(new Insets(8, 10, 10, 10));
    footer.getStyleClass().add("sidebar-tool-footer");
    var properties = new ScrollPane(content);
    properties.setFitToWidth(true);
    properties.getStyleClass().add("sidebar-tool-scroll");
    VBox.setVgrow(properties, Priority.ALWAYS);
    getChildren().addAll(header, properties, footer);
    rebuild();
  }

  public void setScene(JesScene2D scene) {
    this.scene = scene;
  }

  /**
   * Shows the properties of an entity, with values as they are now.
   *
   * @param entity the entity, or {@code null} for none
   */
  public void setSelection(Entity2D entity) {
    selected = entity;
    rebuild();
  }

  /** Sets where changes are recorded for undo. With {@code null}, they are applied without it. */
  public void setCommandStack(CommandStack stack) {
    commands = stack;
  }

  /** Creates all fields for the selected entity again. */
  private void rebuild() {
    content.getChildren().clear();
    search.setDisable(selected == null);
    if (selected == null) {
      selectionLabel.setText("No entity selected");
      feedbackLabel.setText("Select an entity in the JES viewport to edit it.");
      Label empty = new Label("Nothing to inspect");
      empty.getStyleClass().add("sidebar-tool-subtitle");
      content.getChildren().add(empty);
      return;
    }

    Entity2D target = selected;
    selectionLabel.setText(friendlyTypeName(target));
    feedbackLabel.setText("Enter applies a change. Esc restores the current value.");
    addSection("Transform");
    content.getChildren().addAll(
        makeNumberFieldCmd("X", target::getX, value -> target.setPosition(value, target.getY())),
        makeNumberFieldCmd("Y", target::getY, value -> target.setPosition(target.getX(), value)),
        makeNumberFieldCmd("Rotation", target::getRotationDeg, target::setRotationDeg),
        makeNumberFieldCmd("Scale X", target::getScaleX,
            value -> target.setScale(value, target.getScaleY())),
        makeNumberFieldCmd("Scale Y", target::getScaleY,
            value -> target.setScale(target.getScaleX(), value)),
        makeNumberFieldCmd("Origin X", target::getOriginX,
            value -> target.setOrigin(value, target.getOriginY())),
        makeNumberFieldCmd("Origin Y", target::getOriginY,
            value -> target.setOrigin(target.getOriginX(), value)));

    addSection("Rendering");
    content.getChildren().addAll(
        makeNumberFieldCmd("Depth (Z)", target::getZ, target::setZ),
        makeBooleanField("Visible", target.isVisible(), target::isVisible, target::setVisible),
        makeNumberFieldCmd("Parallax X", target::getParallaxX,
            value -> target.setParallax(value, target.getParallaxY())),
        makeNumberFieldCmd("Parallax Y", target::getParallaxY,
            value -> target.setParallax(target.getParallaxX(), value)),
        makeNumberFieldCmd("Blur", target::getBlurRadius, target::setBlurRadius),
        makeNumberFieldCmd("Brightness", target::getBrightness, target::setBrightness));

    if (target instanceof Panel2D panel) {
      addSection("Panel");
      content.getChildren().addAll(
          makeNumberFieldCmd("Width", panel::getWidth, value -> panel.setSize(value, panel.getHeight())),
          makeNumberFieldCmd("Height", panel::getHeight, value -> panel.setSize(panel.getWidth(), value)));
    } else if (target instanceof PhysicsBodyEntity2D physicsEntity) {
      addPhysicsFields(physicsEntity);
    } else if (target instanceof Label2D label) {
      addLabelFields(label);
    } else if (target instanceof Sprite2D sprite) {
      addSpriteFields(sprite);
    } else if (target instanceof ParticleEmitter2D emitter) {
      addParticleFields(emitter);
    }
    content.getChildren().add(noResults);
    filterProperties();
  }

  /**
   * Shows only the properties whose section and name together contain the text in the search field, in any
   * case. Sections without a property are hidden.
   */
  private void filterProperties() {
    if (selected == null) return;
    String query = search.getText().strip().toLowerCase(java.util.Locale.ROOT);
    Label section = null;
    boolean any = false;
    for (var node : content.getChildren()) {
      if (node == noResults) continue;
      if (node instanceof Label heading) {
        section = heading;
        heading.setVisible(false);
        heading.setManaged(false);
        continue;
      }
      String name = node instanceof CheckBox check ? check.getText() : node.getAccessibleText();
      String key = (section == null ? "" : section.getText()) + " " + name;
      boolean show = key.toLowerCase(java.util.Locale.ROOT).contains(query);
      node.setVisible(show);
      node.setManaged(show);
      if (show && section != null) {
        section.setVisible(true);
        section.setManaged(true);
      }
      any |= show;
    }
    noResults.setVisible(!any);
    noResults.setManaged(!any);
  }

  /** Adds the fields for a physics body, or shows a message if the entity has none. */
  private void addPhysicsFields(PhysicsBodyEntity2D physicsEntity) {
    RigidBody2D body = physicsEntity.getBody();
    if (body == null) {
      setFeedback("This physics entity does not currently have a rigid body.");
      return;
    }
    addSection("Physics Body");
    content.getChildren().addAll(
        makeNumberFieldCmd("Mass", body::getMass, body::setMass),
        makeNumberFieldCmd("Restitution", body::getRestitution, body::setRestitution),
        makeBooleanField("Static", body.isStatic(), body::isStatic, body::setStatic),
        makeBooleanField("Sensor", body.isSensor(), body::isSensor, body::setSensor),
        makeNumberFieldCmd("Velocity X", body::getVx, value -> body.setVelocity(value, body.getVy())),
        makeNumberFieldCmd("Velocity Y", body::getVy, value -> body.setVelocity(body.getVx(), value)));
  }

  /** Adds the fields for a text. */
  private void addLabelFields(Label2D label) {
    addSection("Text");
    content.getChildren().addAll(
        makeTextFieldCmd("Text", () -> nullToEmpty(label.getText()), label::setText),
        makeNumberFieldCmd("Font Size", label::getSize,
            value -> label.setFont(label.getFontFamily(), value, label.isBold())),
        makeBooleanField("Bold", label.isBold(), label::isBold,
            value -> label.setFont(label.getFontFamily(), label.getSize(), value)));

    ComboBox<Label2D.Align> alignment = new ComboBox<>();
    alignment.getItems().addAll(Label2D.Align.values());
    alignment.getSelectionModel().select(label.getAlign());
    alignment.setMaxWidth(Double.MAX_VALUE);
    alignment.setOnAction(event -> {
      Label2D.Align oldValue = label.getAlign();
      Label2D.Align newValue = alignment.getValue();
      if (newValue == null || newValue == oldValue) return;
      execute("Change text alignment", () -> label.setAlign(newValue), () -> label.setAlign(oldValue));
      setFeedback("Updated alignment = " + newValue);
    });
    content.getChildren().add(propertyRow("Alignment", alignment));

    ColorPicker color = new ColorPicker(new Color(
        label.getColorR(), label.getColorG(), label.getColorB(), label.getAlpha()));
    color.setMaxWidth(Double.MAX_VALUE);
    color.setOnAction(event -> {
      double oldR = label.getColorR();
      double oldG = label.getColorG();
      double oldB = label.getColorB();
      double oldA = label.getAlpha();
      Color next = color.getValue();
      if (sameColor(oldR, oldG, oldB, oldA, next)) return;
      execute("Change text color",
          () -> label.setColor(next.getRed(), next.getGreen(), next.getBlue(), next.getOpacity()),
          () -> label.setColor(oldR, oldG, oldB, oldA));
      setFeedback("Updated text color.");
    });
    content.getChildren().addAll(
        propertyRow("Color", color),
        makeNumberFieldCmd("Alpha", label::getAlpha,
            value -> label.setColor(label.getColorR(), label.getColorG(), label.getColorB(), value)));
  }

  /** Adds the fields for a picture. */
  private void addSpriteFields(Sprite2D sprite) {
    addSection("Sprite");
    content.getChildren().addAll(
        makeTextFieldCmd("Image", () -> nullToEmpty(sprite.getImagePath()), sprite::setImagePath),
        makeNumberFieldCmd("Width", sprite::getWidth, value -> sprite.setSize(value, sprite.getHeight())),
        makeNumberFieldCmd("Height", sprite::getHeight, value -> sprite.setSize(sprite.getWidth(), value)),
        makeNumberFieldCmd("Alpha", sprite::getAlpha, sprite::setAlpha));
  }

  /** Adds the fields for a particle emitter. */
  private void addParticleFields(ParticleEmitter2D emitter) {
    addSection("Emission");
    content.getChildren().addAll(
        makeNumberFieldCmd("Emission Rate", emitter::getEmissionRate, emitter::setEmissionRate),
        makeNumberFieldCmd("Minimum Life", emitter::getMinLife,
            value -> emitter.setLifeRange(value, emitter.getMaxLife())),
        makeNumberFieldCmd("Maximum Life", emitter::getMaxLife,
            value -> emitter.setLifeRange(emitter.getMinLife(), value)),
        makeNumberFieldCmd("Minimum Size", emitter::getMinSize,
            value -> emitter.setSizeRange(value, emitter.getMaxSize(), emitter.getEndSizeScale())),
        makeNumberFieldCmd("Maximum Size", emitter::getMaxSize,
            value -> emitter.setSizeRange(emitter.getMinSize(), value, emitter.getEndSizeScale())),
        makeNumberFieldCmd("End Size Scale", emitter::getEndSizeScale,
            value -> emitter.setSizeRange(emitter.getMinSize(), emitter.getMaxSize(), value)),
        makeNumberFieldCmd("Minimum Speed", emitter::getMinSpeed,
            value -> emitter.setSpeedRange(value, emitter.getMaxSpeed())),
        makeNumberFieldCmd("Maximum Speed", emitter::getMaxSpeed,
            value -> emitter.setSpeedRange(emitter.getMinSpeed(), value)),
        makeNumberFieldCmd("Minimum Angle", emitter::getMinAngle,
            value -> emitter.setAngleRange(value, emitter.getMaxAngle())),
        makeNumberFieldCmd("Maximum Angle", emitter::getMaxAngle,
            value -> emitter.setAngleRange(emitter.getMinAngle(), value)),
        makeNumberFieldCmd("Gravity Y", emitter::getGravityY, emitter::setGravity));

    addSection("Appearance");
    content.getChildren().addAll(
        makeParticleColorField("Start Color", emitter, true),
        makeParticleColorField("End Color", emitter, false),
        makeTextFieldCmd("Texture", () -> nullToEmpty(emitter.getTexture()), emitter::setTexture),
        makeBooleanField("Additive", emitter.isAdditive(), emitter::isAdditive, emitter::setAdditive));
  }

  /**
   * Creates the color field for the beginning or end of a particle's life.
   *
   * @param start whether it is the color at the beginning
   */
  private HBox makeParticleColorField(String name, ParticleEmitter2D emitter, boolean start) {
    double oldR = start ? emitter.getStartR() : emitter.getEndR();
    double oldG = start ? emitter.getStartG() : emitter.getEndG();
    double oldB = start ? emitter.getStartB() : emitter.getEndB();
    double oldA = start ? emitter.getStartA() : emitter.getEndA();
    ColorPicker picker = new ColorPicker(new Color(oldR, oldG, oldB, oldA));
    picker.setMaxWidth(Double.MAX_VALUE);
    picker.setOnAction(event -> {
      Color next = picker.getValue();
      double currentR = start ? emitter.getStartR() : emitter.getEndR();
      double currentG = start ? emitter.getStartG() : emitter.getEndG();
      double currentB = start ? emitter.getStartB() : emitter.getEndB();
      double currentA = start ? emitter.getStartA() : emitter.getEndA();
      if (sameColor(currentR, currentG, currentB, currentA, next)) return;
      Runnable apply = start
          ? () -> emitter.setStartColor(next.getRed(), next.getGreen(), next.getBlue(), next.getOpacity())
          : () -> emitter.setEndColor(next.getRed(), next.getGreen(), next.getBlue(), next.getOpacity());
      Runnable undo = start
          ? () -> emitter.setStartColor(currentR, currentG, currentB, currentA)
          : () -> emitter.setEndColor(currentR, currentG, currentB, currentA);
      execute("Change " + name.toLowerCase(Locale.ROOT), apply, undo);
      setFeedback("Updated " + name.toLowerCase(Locale.ROOT) + ".");
    });
    return propertyRow(name, picker);
  }

  /**
   * Creates a field for a number.
   *
   * @param label name, also used in messages and for undo
   * @param getter reads the value of the entity
   * @param setter changes the value of the entity
   */
  private HBox makeNumberFieldCmd(String label, DoubleSupplier getter, DoubleConsumer setter) {
    TextField field = new TextField(formatNumber(getter.getAsDouble()));
    field.setAccessibleText(label);
    field.setTooltip(new Tooltip("Press Enter or leave the field to apply " + label.toLowerCase(Locale.ROOT)));
    Runnable commit = () -> commitNumber(label, field, getter, setter);
    field.setOnAction(event -> commit.run());
    field.setOnKeyPressed(event -> {
      if (event.getCode() == javafx.scene.input.KeyCode.ESCAPE) {
        field.setText(formatNumber(getter.getAsDouble()));
        field.selectAll();
        event.consume();
      }
    });
    field.focusedProperty().addListener((observable, wasFocused, focused) -> {
      if (wasFocused && !focused) commit.run();
    });
    return propertyRow(label, field);
  }

  /**
   * Applies the number in a field. If it isn't a finite number, the field gets the entity's value back. Without
   * a change, nothing is recorded.
   */
  private void commitNumber(String label, TextField field, DoubleSupplier getter, DoubleConsumer setter) {
    OptionalDouble parsed = parseFiniteDouble(field.getText());
    if (parsed.isEmpty()) {
      field.setText(formatNumber(getter.getAsDouble()));
      setFeedback("Invalid " + label.toLowerCase(Locale.ROOT) + ": enter a finite number.");
      return;
    }
    double oldValue = getter.getAsDouble();
    double newValue = parsed.getAsDouble();
    if (Double.compare(oldValue, newValue) == 0) {
      field.setText(formatNumber(oldValue));
      return;
    }
    if (commands != null) {
      commands.pushAndExecute(new SetDoublePropertyCommand(
          getter, setter, newValue, "Adjust " + label));
    } else {
      setter.accept(newValue);
    }
    field.setText(formatNumber(getter.getAsDouble()));
    setFeedback("Updated " + label.toLowerCase(Locale.ROOT) + " = " + field.getText());
  }

  /** Creates a field for a text. {@code null} is shown as an empty text. */
  private HBox makeTextFieldCmd(String label, Supplier<String> getter, Consumer<String> setter) {
    TextField field = new TextField(nullToEmpty(getter.get()));
    field.setAccessibleText(label);
    field.setTooltip(new Tooltip("Press Enter or leave the field to apply " + label.toLowerCase(Locale.ROOT)));
    Runnable commit = () -> {
      String oldValue = nullToEmpty(getter.get());
      String newValue = nullToEmpty(field.getText());
      if (Objects.equals(oldValue, newValue)) return;
      execute("Change " + label, () -> setter.accept(newValue), () -> setter.accept(oldValue));
      setFeedback("Updated " + label.toLowerCase(Locale.ROOT) + ".");
    };
    field.setOnAction(event -> commit.run());
    field.setOnKeyPressed(event -> {
      if (event.getCode() == javafx.scene.input.KeyCode.ESCAPE) {
        field.setText(nullToEmpty(getter.get()));
        field.selectAll();
        event.consume();
      }
    });
    field.focusedProperty().addListener((observable, wasFocused, focused) -> {
      if (wasFocused && !focused) commit.run();
    });
    return propertyRow(label, field);
  }

  /** Creates a check box that applies its value immediately. */
  private CheckBox makeBooleanField(
      String label, boolean initialValue, Supplier<Boolean> getter, Consumer<Boolean> setter) {
    CheckBox checkBox = new CheckBox(label);
    checkBox.setSelected(initialValue);
    checkBox.setOnAction(event -> {
      boolean oldValue = Boolean.TRUE.equals(getter.get());
      boolean newValue = checkBox.isSelected();
      if (oldValue == newValue) return;
      execute("Toggle " + label, () -> setter.accept(newValue), () -> setter.accept(oldValue));
      setFeedback("Updated " + label.toLowerCase(Locale.ROOT) + " = " + newValue);
    });
    return checkBox;
  }

  /** Puts a control in a row with its name. The search uses the row's accessible text. */
  private HBox propertyRow(String labelText, javafx.scene.Node control) {
    Label label = new Label(labelText);
    label.setMinWidth(PROPERTY_LABEL_WIDTH);
    label.setPrefWidth(PROPERTY_LABEL_WIDTH);
    label.setLabelFor(control);
    HBox row = new HBox(8, label, control);
    row.setAccessibleText(labelText);
    row.setAlignment(Pos.CENTER_LEFT);
    if (control instanceof Region region) {
      region.setMinWidth(0);
      region.setMaxWidth(Double.MAX_VALUE);
      HBox.setHgrow(region, Priority.ALWAYS);
    }
    return row;
  }

  /** Adds a heading. */
  private void addSection(String title) {
    Label heading = new Label(title);
    heading.getStyleClass().add("sidebar-tool-section-title");
    if (!content.getChildren().isEmpty()) VBox.setMargin(heading, new Insets(8, 0, 0, 0));
    content.getChildren().add(heading);
  }

  /** Applies a change through the undo stack, or directly if there is none. */
  private void execute(String description, Runnable apply, Runnable undo) {
    if (commands != null) commands.pushAndExecute(new FunctionalCommand(description, apply, undo));
    else apply.run();
  }

  /** Shows a message in the panel and the status bar. */
  private void setFeedback(String message) {
    String safe = message == null ? "" : message;
    feedbackLabel.setText(safe);
    setStatus.accept(safe);
  }

  /** Returns the finite number in a text, or nothing if there is none. */
  static OptionalDouble parseFiniteDouble(String value) {
    if (value == null || value.isBlank()) return OptionalDouble.empty();
    try {
      double parsed = Double.parseDouble(value.trim());
      return Double.isFinite(parsed) ? OptionalDouble.of(parsed) : OptionalDouble.empty();
    } catch (NumberFormatException ex) {
      return OptionalDouble.empty();
    }
  }

  private static String formatNumber(double value) {
    return Double.toString(value);
  }

  /** Returns whether the values are exactly those of the color. */
  private static boolean sameColor(double r, double g, double b, double a, Color color) {
    return color != null
        && Double.compare(r, color.getRed()) == 0
        && Double.compare(g, color.getGreen()) == 0
        && Double.compare(b, color.getBlue()) == 0
        && Double.compare(a, color.getOpacity()) == 0;
  }

  /** Returns the name of an entity's class without {@code 2D} and with spaces between words. */
  private static String friendlyTypeName(Entity2D entity) {
    String simple = entity.getClass().getSimpleName();
    if (simple.endsWith("2D")) simple = simple.substring(0, simple.length() - 2);
    return simple.replaceAll("([a-z])([A-Z])", "$1 $2");
  }

  private static String nullToEmpty(String value) {
    return value == null ? "" : value;
  }
}
