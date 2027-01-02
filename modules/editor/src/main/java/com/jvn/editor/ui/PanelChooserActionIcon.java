package com.jvn.editor.ui;

import javafx.scene.CacheHint;
import javafx.scene.control.ButtonBase;
import javafx.scene.effect.DropShadow;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;

/**
 * Icons for the two buttons that open a panel. Such an icon grows and glows while the mouse is over the button
 * in which it is placed.
 */
public final class PanelChooserActionIcon extends Pane {
  /** Whether the button opens the panel in the present place or in its own window. */
  public enum Kind {
    ADD_HERE,
    POP_OUT
  }

  private static final double SIZE = 20.0;
  private final Kind kind;
  private final Color glow;

  private PanelChooserActionIcon(Kind requestedKind) {
    kind = requestedKind == null ? Kind.ADD_HERE : requestedKind;
    setMinSize(SIZE, SIZE);
    setPrefSize(SIZE, SIZE);
    setMaxSize(SIZE, SIZE);
    setMouseTransparent(true);
    setCache(true);
    setCacheHint(CacheHint.SPEED);
    getStyleClass().addAll("jvn-fx-icon", "panel-chooser-action-icon");
    glow = kind == Kind.ADD_HERE ? Color.web("#69dc55") : Color.web("#62c7f2");

    getChildren().setAll(WatercolorIcon.view(this.kind.name().toLowerCase(java.util.Locale.ROOT).replace('_', '-'), SIZE));
    parentProperty().addListener((obs, oldParent, newParent) -> {
      if (newParent instanceof ButtonBase button) installButtonTreatment(button);
    });
  }

  /** Creates an icon. {@code null} gives {@link Kind#ADD_HERE}. */
  public static PanelChooserActionIcon of(Kind kind) {
    return new PanelChooserActionIcon(kind);
  }

  public Kind kind() {
    return kind;
  }

  private void installButtonTreatment(ButtonBase button) {
    if (!button.getStyleClass().contains("aero-icon-button")) {
      button.getStyleClass().add("aero-icon-button");
    }
    button.hoverProperty().addListener((obs, wasHovered, hovered) -> updateGlow(button));
    button.pressedProperty().addListener((obs, wasPressed, pressed) -> updateGlow(button));
    updateGlow(button);
  }

  private void updateGlow(ButtonBase button) {
    if (button.isPressed()) {
      setScaleX(0.94);
      setScaleY(0.94);
      setEffect(new DropShadow(3.2, glow.deriveColor(0, 0.86, 0.82, 0.78)));
    } else if (button.isHover()) {
      setScaleX(1.06);
      setScaleY(1.06);
      setEffect(new DropShadow(7.0, glow));
    } else {
      setScaleX(1.0);
      setScaleY(1.0);
      setEffect(null);
    }
  }
}
