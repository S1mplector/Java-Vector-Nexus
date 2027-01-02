package com.jvn.editor.ui;

import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.StackPane;

/** Shared painted wordmark. The original class name remains part of the editor API. */
public final class MetallicJvnLogo extends StackPane {
  private static final Image LOGO = new Image(
      MetallicJvnLogo.class.getResource("/com/jvn/artwork/jvn_logo.png").toExternalForm());

  public MetallicJvnLogo(double width, double height) {
    double safeWidth = Math.max(22.0, width);
    double safeHeight = Math.max(14.0, height);
    var view = new ImageView(LOGO);
    view.setFitWidth(safeWidth);
    view.setFitHeight(safeHeight);
    view.setPreserveRatio(true);
    view.setSmooth(true);
    view.setAccessibleText("JVN");
    getChildren().add(view);
    setMinSize(safeWidth, safeHeight);
    setPrefSize(safeWidth, safeHeight);
    setMaxSize(safeWidth, safeHeight);
    setStyle("-fx-background-color: transparent;");
  }
}
