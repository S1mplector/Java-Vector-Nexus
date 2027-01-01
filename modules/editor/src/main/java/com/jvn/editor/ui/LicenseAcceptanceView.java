package com.jvn.editor.ui;

import com.jvn.licensing.AcceptanceStore;
import com.jvn.licensing.AgreementPage;
import com.jvn.licensing.LicenseTerms;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.*;

/**
 * Shows the license and terms of use, and lets the user save, export or skip a signed receipt. Editor and
 * launcher share it. Nothing depends on whether the user accepts.
 */
public final class LicenseAcceptanceView {
  private LicenseAcceptanceView() {}

  /**
   * Opens the window. A problem with the documents or the stored receipts is shown in a dialog.
   *
   * @param owner window to which it belongs, or {@code null}
   * @param appVersion version of the program, which is saved in the receipt
   */
  public static void show(Window owner, String appVersion) {
    try {
      LicenseTerms terms = LicenseTerms.bundled();
      AcceptanceStore store = AcceptanceStore.local();
      create(owner, appVersion, store, terms).show();
    } catch (Exception e) { error(owner, e); }
  }

  static Stage create(Window owner, String appVersion, AcceptanceStore store, LicenseTerms terms) {
      var page = new AgreementPage(store, terms, appVersion, "editor-checkbox-v1");
      Stage stage = new Stage();
      if (owner != null) stage.initOwner(owner);
      if (owner instanceof Stage parent) stage.getIcons().setAll(parent.getIcons());
      stage.initModality(Modality.WINDOW_MODAL);
      stage.setTitle(AgreementPage.TITLE);
      Label status = new Label();
      Runnable refresh = () -> status.setText(page.status().detail());
      refresh.run();
      Label heading = new Label("Review the JVN License and Terms of Use");
      heading.setGraphic(AeroIcon.of(AeroIcon.Kind.DOCUMENTATION, 34));
      heading.setGraphicTextGap(12);
      heading.getStyleClass().add("legal-heading");
      Label optional = new Label(AgreementPage.NOTICE);
      optional.setWrapText(true);
      optional.getStyleClass().add("legal-muted");
      status.getStyleClass().add("legal-status");
      TabPane documents = new TabPane();
      documents.getTabs().addAll(tab("License " + terms.licenseVersion(), terms.license()),
          tab("Terms " + terms.termsVersion(), terms.terms()),
          tab("Receipt details", page.details()));
      TextField name = new TextField();
      name.setId("acceptanceName"); name.setPromptText("Required only for a receipt");
      TextField organization = new TextField(); organization.setPromptText("Organization (optional)");
      GridPane fields = new GridPane(); fields.setHgap(12); fields.setVgap(8);
      fields.addRow(0, new Label("Your name"), name);
      fields.addRow(1, new Label("Organization"), organization);
      GridPane.setHgrow(name, Priority.ALWAYS); GridPane.setHgrow(organization, Priority.ALWAYS);
      Label statement = new Label(LicenseTerms.CONSENT); statement.setWrapText(true);
      CheckBox consent = new CheckBox(AgreementPage.AGREEMENT);
      consent.setId("acceptanceConsent");
      Button accept = new Button(AgreementPage.SAVE);
      accept.setId("acceptanceSave");
      accept.setGraphic(AeroIcon.of(AeroIcon.Kind.MANIFEST, 22));
      accept.getStyleClass().add("legal-primary");
      accept.disableProperty().bind(javafx.beans.binding.Bindings.createBooleanBinding(
          () -> !AgreementPage.canSave(name.getText(), consent.isSelected()),
          name.textProperty(), consent.selectedProperty()));
      Button export = new Button("Export receipt…");
      export.setGraphic(AeroIcon.of(AeroIcon.Kind.REVEAL, 22));
      export.setDisable(page.status().receipt() == null);
      accept.setOnAction(event -> {
        try {
          page.save(name.getText(), organization.getText(), consent.isSelected());
          consent.setSelected(false); refresh.run(); export.setDisable(false);
          EditorDialogs.info(stage, "Acceptance saved", "Your receipt was saved locally. You can export a copy.");
        } catch (Exception e) { error(stage, e); }
      });
      export.setOnAction(event -> {
        var current = page.status();
        if (current.receipt() == null) { refresh.run(); export.setDisable(true); return; }
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Export receipt — includes your supplied name");
        chooser.setInitialFileName("jvn-acceptance-receipt.zip");
        var destination = chooser.showSaveDialog(stage);
        if (destination == null) return;
        try {
          AcceptanceStore.exportReceipt(current.receipt(), destination.toPath());
          EditorDialogs.info(stage, "Receipt exported", "Keep your exported receipt secure.");
        } catch (Exception e) { error(stage, e); }
      });
      Button save = new Button("Save documents…");
      save.setGraphic(AeroIcon.of(AeroIcon.Kind.DOCUMENTATION, 22));
      save.setOnAction(event -> {
        DirectoryChooser chooser = new DirectoryChooser(); chooser.setTitle("Save a copy of the terms");
        var destination = chooser.showDialog(stage);
        if (destination == null) return;
        try {
          var folder = page.saveDocuments(destination.toPath());
          EditorDialogs.info(stage, "Documents saved", folder.toString());
        } catch (Exception e) { error(stage, e); }
      });
      Button close = new Button("Close"); close.setCancelButton(true);
      close.setGraphic(AeroIcon.of(AeroIcon.Kind.ARROW_BACK, 20));
      close.setOnAction(event -> stage.close());
      FlowPane buttons = new FlowPane(8, 8, save, export, close, accept);
      VBox body = new VBox(12, heading, status, optional, documents, fields, statement, consent, buttons);
      body.getStyleClass().add("legal-page");
      body.setPadding(new Insets(20)); VBox.setVgrow(documents, Priority.ALWAYS);
      stage.setScene(new Scene(body, 960, 780));
      EditorTheme.apply(stage);
      var css = LicenseAcceptanceView.class.getResource("/com/jvn/editor/legal.css");
      if (css != null) stage.getScene().getStylesheets().add(css.toExternalForm());
      stage.setMinWidth(720); stage.setMinHeight(640);
      return stage;
  }

  /** Creates a tab with a text that can't be edited. */
  private static Tab tab(String title, String content) {
    TextArea text = new TextArea(content); text.setEditable(false); text.setWrapText(true);
    text.positionCaret(0);
    Tab tab = new Tab(title, text);
    tab.setGraphic(AeroIcon.of(title.startsWith("Receipt") ? AeroIcon.Kind.MANIFEST : AeroIcon.Kind.DOCUMENTATION, 18));
    tab.setClosable(false); return tab;
  }
  /** Tells the user that something has failed. */
  private static void error(Window owner, Exception e) {
    EditorDialogs.info(owner, "License operation failed", "Could not complete the license operation. " + e.getMessage());
  }
}
