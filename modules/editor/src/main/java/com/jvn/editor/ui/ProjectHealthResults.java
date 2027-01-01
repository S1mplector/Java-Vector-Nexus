package com.jvn.editor.ui;

import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

import com.jvn.core.project.ProjectDependencyValidator.Finding;
import com.jvn.core.project.ProjectDependencyValidator.Severity;

import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.FlowPane;

/** Keeps the number of JavaFX rows and file lookups bounded even for a large asset library. */
final class ProjectHealthResults extends FlowPane {
  private static final int PAGE_SIZE = 20;
  private final TextField search = new TextField();
  private final ComboBox<String> severity = new ComboBox<>();
  private final Label range = new Label();
  private final Button previous = pageButton("Previous");
  private final Button next = pageButton("Next");
  private final List<Finding> all;
  private final Consumer<List<Finding>> showPage;
  private List<Finding> matches;
  private int start;

  ProjectHealthResults(List<Finding> all, Consumer<List<Finding>> showPage) {
    super(8, 8);
    this.all = all;
    this.showPage = showPage;
    setAlignment(Pos.CENTER_LEFT);
    search.setPromptText("Filter by file, label or message");
    search.setAccessibleText("Filter project findings");
    search.setPrefColumnCount(20);
    search.getStyleClass().add("layout-launcher-field");
    severity.getStyleClass().add("layout-launcher-field");
    severity.setAccessibleText("Filter by severity");
    severity.getItems().add("All levels");
    for (Severity level : Severity.values()) severity.getItems().add(level.name());
    severity.getSelectionModel().selectFirst();
    range.getStyleClass().add("build-publisher-copy");
    getChildren().addAll(search, severity, previous, range, next);
    previous.setOnAction(event -> page(start - PAGE_SIZE));
    next.setOnAction(event -> page(start + PAGE_SIZE));
    severity.setOnAction(event -> filter());
    search.textProperty().addListener((obs, before, after) -> filter());
    filter();
  }

  private static Button pageButton(String title) {
    var button = new Button(title);
    button.getStyleClass().addAll("build-publisher-button", "build-publisher-button-secondary",
        "build-publisher-mini-button");
    return button;
  }

  private void filter() {
    String query = search.getText().strip().toLowerCase(Locale.ROOT);
    String level = severity.getValue();
    boolean any = severity.getSelectionModel().getSelectedIndex() <= 0;
    matches = all.stream()
        .filter(f -> any || f.severity().name().equals(level))
        .filter(f -> query.isEmpty() || contains(f.location(), query) || contains(f.category(), query)
            || contains(f.message(), query) || contains(f.target(), query))
        .toList();
    page(0);
  }

  private static boolean contains(String text, String query) {
    return text != null && text.toLowerCase(Locale.ROOT).contains(query);
  }

  private void page(int offset) {
    start = offset;
    int end = Math.min(start + PAGE_SIZE, matches.size());
    previous.setDisable(start == 0);
    next.setDisable(end >= matches.size());
    range.setText(matches.isEmpty() ? "No matches" : (start + 1) + "–" + end + " of " + matches.size());
    showPage.accept(matches.subList(start, end));
  }
}
