package com.jvn.editor.ui;

import com.jvn.artwork.CommandIcon;

import javafx.scene.Node;
import javafx.scene.control.Menu;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;

/** Icons for the menus in the editor's menu bar. */
public enum EditorMenuIcon {
  APPLICATION, FILE, EDIT, VIEW, NAVIGATE, PROJECT, TEXT, VNS, ASSETS, DIAGNOSTICS,
  RUN, BUILD, TOOLS, VERSION_CONTROL, WINDOW, DEVELOPER, HELP;

  private static final int SIZE = 20;

  /** Creates a menu with this icon. */
  public Menu menu(String title) {
    return new Menu(title, graphic());
  }

  /** Creates the icon. Each call gives a new one, because a JavaFX element can only be in one place. */
  public Node graphic() {
    Node icon = switch (this) {
      case APPLICATION -> editorMark();
      case FILE -> ShellFileArtwork.document(SIZE, null);
      case EDIT -> CommandArtwork.of(CommandIcon.Kind.EDIT, SIZE);
      case VIEW -> SidebarToolArtwork.show("#449bbb");
      case NAVIGATE -> SidebarToolArtwork.locate("#69acd8");
      case PROJECT -> SidebarPanelArtwork.of(AeroIcon.Kind.PROJECT, SIZE);
      case TEXT -> SidebarToolArtwork.type();
      case VNS -> SidebarToolArtwork.speech("#a88ad2");
      case ASSETS -> SidebarPanelArtwork.of(AeroIcon.Kind.ASSETS, SIZE);
      case DIAGNOSTICS -> SidebarPanelArtwork.of(AeroIcon.Kind.DIAGNOSTICS, SIZE);
      case RUN -> CommandArtwork.of(CommandIcon.Kind.PLAY, SIZE);
      case BUILD -> CommandArtwork.of(CommandIcon.Kind.BUILD, SIZE);
      case TOOLS -> CommandArtwork.of(CommandIcon.Kind.OPTIONS, SIZE);
      case VERSION_CONTROL -> SidebarPanelArtwork.of(AeroIcon.Kind.VERSION_CONTROL, SIZE);
      case WINDOW -> SidebarToolArtwork.dock("#539dcc");
      case DEVELOPER -> CommandArtwork.of(CommandIcon.Kind.DEVELOPER, SIZE);
      case HELP -> CommandArtwork.of(CommandIcon.Kind.HELP, SIZE);
    };
    icon.getStyleClass().add("editor-menu-icon");
    icon.setMouseTransparent(true);
    return icon;
  }

  /** Creates the editor's own icon from its picture. */
  private static ImageView editorMark() {
    var url = EditorMenuIcon.class.getResource("/com/jvn/editor/images/jvn_editor_icon.png");
    var view = new ImageView(new Image(url.toExternalForm(), SIZE * 3, SIZE * 3, true, true));
    view.setFitWidth(SIZE);
    view.setFitHeight(SIZE);
    view.setPreserveRatio(true);
    return view;
  }
}
