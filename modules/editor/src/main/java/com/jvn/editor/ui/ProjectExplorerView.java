package com.jvn.editor.ui;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.input.KeyCode;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;

/** The Project panel: a tree of the project's files with a filter. */
public class ProjectExplorerView extends VBox {
  private final Label header = new Label("Project");
  private final TextField filter = new TextField();
  private final javafx.scene.layout.StackPane treeContainer = new javafx.scene.layout.StackPane();
  private final VBox emptyStateBox = new VBox(8);
  private final TreeView<File> tree = new TreeView<>();
  private File rootDir;
  private TreeItem<File> fullTree;
  private final Label matches = new Label();
  private Consumer<File> onOpenFile;
  private Consumer<File> onOpenTutorial;
  private Consumer<File> onRunProject;
  private Consumer<File> onBuildProject;

  public ProjectExplorerView() {
    setSpacing(0);
    getStyleClass().addAll("project-explorer-root", "sidebar-tool-root");
    header.getStyleClass().addAll("project-explorer-header", "sidebar-tool-title");
    SidebarToolLayout.filter(this, filter, "Filter files");
    filter.getStyleClass().add("project-explorer-filter");
    filter.setTooltip(new Tooltip("Filter by project path. Enter opens the first matching file."));
    filter.textProperty().addListener((o, ov, nv) -> applyFilter());
    filter.setOnAction(e -> {
      if (filter.getText().isBlank()) return;
      for (int i = 1; i < tree.getExpandedItemCount(); i++) {
        TreeItem<File> item = tree.getTreeItem(i);
        if (item != null && item.getValue().isFile()) {
          tree.getSelectionModel().select(item);
          openFile(item.getValue());
          return;
        }
      }
    });
    matches.getStyleClass().add("sidebar-tool-summary");
    matches.visibleProperty().bind(matches.textProperty().isNotEmpty());
    matches.managedProperty().bind(matches.visibleProperty());

    tree.setShowRoot(true);
    tree.getStyleClass().add("project-explorer-tree");
    tree.setTooltip(new Tooltip("Project file tree. Double-click a file to open it."));
    
    Label emptyTitle = new Label("No project selected");
    emptyTitle.getStyleClass().add("sidebar-empty-title");
    Label emptyMessage = new Label("Open a project folder or create a new one to see files here.");
    emptyMessage.setWrapText(true);
    emptyMessage.getStyleClass().add("project-empty-copy");
    emptyStateBox.getChildren().addAll(emptyTitle, emptyMessage);
    emptyStateBox.setAlignment(Pos.CENTER);
    emptyStateBox.setPadding(new Insets(16));
    emptyStateBox.getStyleClass().add("project-empty-state");
    
    treeContainer.getChildren().add(emptyStateBox);
    VBox.setVgrow(treeContainer, Priority.ALWAYS);

    ContextMenu ctx = new ContextMenu();
    MenuItem miOpen = new MenuItem("Open");
    MenuItem miReveal = new MenuItem("Reveal in JVN Path Explorer");
    MenuItem miNewJes = new MenuItem("New JES Script...");
    MenuItem miNewVns = new MenuItem("New VNS Script...");
    MenuItem miNewJava = new MenuItem("New Java Class...");
    MenuItem miNewFolder = new MenuItem("New Folder...");
    MenuItem miRename = new MenuItem("Rename...");
    MenuItem miDelete = new MenuItem("Delete");
    ctx.getItems().addAll(miOpen, new SeparatorMenuItem(), miNewJes, miNewVns, miNewJava, miNewFolder, new SeparatorMenuItem(), miRename, miDelete, new SeparatorMenuItem(), miReveal);
    tree.setContextMenu(ctx);

    tree.setCellFactory(tv -> new TreeCell<>() {
      private final Label nameLabel = new Label();
      private final Region rootIcon = ProjectFileIcons.iconFor(ProjectFileIcons.Kind.ROOT);
      private final Region spacer = new Region();
      private final Button buildButton =
          new Button("Build", projectActionGraphic(AeroIcon.buildProject(22)));
      private final Button runButton =
          new Button("Run", projectActionGraphic(AeroIcon.runProject(22)));
      private final HBox rootRow = new HBox(6, rootIcon, nameLabel, spacer, buildButton, runButton);
      {
        rootRow.setAlignment(Pos.CENTER_LEFT);
        rootRow.getStyleClass().add("project-explorer-root-row");
        nameLabel.getStyleClass().add("project-explorer-root-name");
        nameLabel.setMinWidth(0);
        rootRow.widthProperty().addListener((o, old, width) -> {
          var mode = width.doubleValue() < 260 ? ContentDisplay.GRAPHIC_ONLY : ContentDisplay.LEFT;
          buildButton.setContentDisplay(mode);
          runButton.setContentDisplay(mode);
        });
        HBox.setHgrow(spacer, Priority.ALWAYS);
        rootRow.prefWidthProperty().bind(widthProperty().subtract(24));
        buildButton.getStyleClass().add("project-run-button");
        buildButton.setContentDisplay(ContentDisplay.LEFT);
        buildButton.setGraphicTextGap(6);
        buildButton.setFocusTraversable(true);
        buildButton.setAccessibleText("Build Project");
        buildButton.setTooltip(new Tooltip("Open Build & Publish for this project"));
        buildButton.setOnAction(e -> {
          File current = getItem();
          if (current == null) return;
          File project = rootDir != null ? rootDir : current;
          if (onBuildProject != null) onBuildProject.accept(project);
          e.consume();
        });
        runButton.getStyleClass().add("project-run-button");
        runButton.setContentDisplay(ContentDisplay.LEFT);
        runButton.setGraphicTextGap(6);
        runButton.setFocusTraversable(true);
        runButton.setAccessibleText("Run Project");
        runButton.setTooltip(new Tooltip("Run this project in JVN Runtime"));
        runButton.setOnAction(e -> {
          File current = getItem();
          if (current == null) return;
          File project = rootDir != null ? rootDir : current;
          if (onRunProject != null) onRunProject.accept(project);
          e.consume();
        });
      }

      @Override protected void updateItem(File item, boolean empty) {
        super.updateItem(item, empty);
        if (empty || item == null) {
          setText(null);
          setGraphic(null);
          return;
        }

        String display = item.getName().isEmpty() ? item.getAbsolutePath() : item.getName();
        TreeItem<File> ti = getTreeItem();
        boolean isRootNode = ti != null && ti.getParent() == null && sameFile(item, rootDir);
        if (isRootNode) {
          setText(null);
          nameLabel.setText(display);
          nameLabel.setTooltip(new Tooltip(item.getAbsolutePath()));
          setGraphic(rootRow);
        } else {
          Label fileLabel = new Label(display);
          fileLabel.getStyleClass().add(item.isDirectory()
              ? "new-project-wizard-tree-dir-label"
              : "new-project-wizard-tree-file-label");
          HBox row = new HBox(6, ProjectFileIcons.iconFor(ProjectFileIcons.kindFor(item, rootDir)), fileLabel);
          row.setAlignment(Pos.CENTER_LEFT);
          setText(null);
          setGraphic(row);
        }
      }
    });

    tree.setOnMouseClicked(e -> {
      if (e.getButton() == MouseButton.PRIMARY && e.getClickCount() == 2) {
        TreeItem<File> it = tree.getSelectionModel().getSelectedItem();
        if (it != null && it.getValue() != null && it.getValue().isFile()) openFile(it.getValue());
      }
    });
    tree.setOnKeyPressed(event -> {
      TreeItem<File> item = tree.getSelectionModel().getSelectedItem();
      if (event.getCode() == KeyCode.ENTER && item != null && item.getValue() != null) {
        if (item.getValue().isFile()) openFile(item.getValue());
        else item.setExpanded(!item.isExpanded());
        event.consume();
      } else if (event.getCode() == KeyCode.F5) {
        refresh();
        event.consume();
      }
    });

    miOpen.setOnAction(e -> {
      File f = getSelectedFile();
      if (f != null && f.isFile()) openFile(f);
    });
    miReveal.setOnAction(e -> revealSelected());
    miNewJes.setOnAction(e -> createJesInSelected());
    miNewVns.setOnAction(e -> createVnsInSelected());
    miNewJava.setOnAction(e -> createJavaInProject());
    miNewFolder.setOnAction(e -> createFolderInSelected());
    miRename.setOnAction(e -> renameSelected());
    miDelete.setOnAction(e -> deleteSelected());

    Button help = SidebarToolHelp.button(this, "Project", """
        Browse and manage files in the current project.

        ## Shortcuts
        - **Double-click** or press `Enter` to open a file. On a folder, `Enter` expands or collapses it.
        - `F5` rescans the tree. `Esc` clears the filter.

        ## Project actions
        Right-click a file or folder to create scripts or folders, rename or delete items, or reveal
        them in JVN Path Explorer. Use **Run** and **Build** on the project root.

        *Hidden directories that start with a dot are omitted.*""");
    Button refreshButton = SidebarToolLayout.refreshButton("Refresh project files", this::refresh);
    refreshButton.getStyleClass().add("project-explorer-refresh-button");
    refreshButton.setTooltip(EditorTooltip.rich("**Rescan project files** · `F5`"));
    HBox headerRow = SidebarToolLayout.heading(header, help);
    VBox toolbar = SidebarToolLayout.header(headerRow, new SidebarToolLayout.FilterRow(filter, refreshButton), matches);
    VBox.setMargin(treeContainer, new Insets(0, 10, 10, 10));
    Button tutorial = TutorialProject.button(dir -> {
      if (onOpenTutorial != null) onOpenTutorial.accept(dir);
      else setRootDirectory(dir);
    });
    VBox.setMargin(tutorial, new Insets(0, 10, 8, 10));
    getChildren().addAll(toolbar, tutorial, treeContainer);
  }

  private static Region projectActionGraphic(AeroIcon icon) {
    javafx.scene.layout.StackPane holder = new javafx.scene.layout.StackPane(icon);
    holder.setMinSize(22, 22);
    holder.setPrefSize(22, 22);
    holder.setMaxSize(22, 22);
    holder.setMouseTransparent(true);
    return holder;
  }

  public void setRootDirectory(File dir) {
    if (!Objects.equals(rootDir, dir)) {
      fullTree = null;
      filter.clear();
    }
    this.rootDir = dir;
    refresh();
  }

  public void setOnOpenFile(Consumer<File> c) { this.onOpenFile = c; }
  public void setOnOpenTutorial(Consumer<File> c) { this.onOpenTutorial = c; }
  public void setOnRunProject(Consumer<File> c) { this.onRunProject = c; }
  public void setOnBuildProject(Consumer<File> c) { this.onBuildProject = c; }

  public File getSelectedFile() {
    TreeItem<File> it = tree.getSelectionModel().getSelectedItem();
    return it == null ? null : it.getValue();
  }

  public void refresh() {
    if (rootDir == null) { 
      tree.setRoot(null);
      matches.setText("");
      if (!treeContainer.getChildren().contains(emptyStateBox)) {
          treeContainer.getChildren().setAll(emptyStateBox);
      }
      return; 
    } else {
      if (!treeContainer.getChildren().contains(tree)) {
          treeContainer.getChildren().setAll(tree);
      }
    }
    File selection = getSelectedFile();
    var expanded = new java.util.HashSet<File>();
    collectExpanded(fullTree, expanded);
    fullTree = scan(rootDir, expanded);
    applyFilter();
    if (selection != null && selection.toPath().startsWith(rootDir.toPath())) selectPath(selection);
  }

  private void collectExpanded(TreeItem<File> item, java.util.Set<File> expanded) {
    if (item == null || item.getValue() == null) return;
    if (item.isExpanded()) expanded.add(item.getValue());
    for (var child : item.getChildren()) collectExpanded(child, expanded);
  }

  private TreeItem<File> scan(File file, java.util.Set<File> expanded) {
    if ((!file.equals(rootDir) && Files.isSymbolicLink(file.toPath())) || !file.isDirectory()) {
      return new TreeItem<>(file);
    }
    return new DirectoryItem(file, expanded);
  }

  /** Opening a project lists only visible folders. Searching also visits unopened branches. */
  private final class DirectoryItem extends TreeItem<File> {
    private java.util.Set<File> expandedPaths;

    DirectoryItem(File directory, java.util.Set<File> expanded) {
      super(directory);
      expandedPaths = expanded;
      // Keep the disclosure arrow until the directory has been checked.
      getChildren().add(new TreeItem<>());
      expandedProperty().addListener((obs, old, open) -> {
        if (open) loadChildren();
      });
      setExpanded(directory.equals(rootDir) || expanded.contains(directory));
    }

    void loadChildren() {
      if (expandedPaths == null) return;
      var expanded = expandedPaths;
      expandedPaths = null;
      var children = new ArrayList<TreeItem<File>>();
      File[] files = getValue().listFiles();
      if (files != null) {
        java.util.Arrays.sort(files, (a, b) -> a.getName().compareToIgnoreCase(b.getName()));
        for (File file : files) {
          if (!file.getName().startsWith(".")) children.add(scan(file, expanded));
        }
      }
      getChildren().setAll(children);
    }
  }

  private void applyFilter() {
    String query = filter.getText().strip().toLowerCase(Locale.ROOT);
    if (fullTree == null || query.isEmpty()) {
      tree.setRoot(fullTree);
      matches.setText("");
      return;
    }
    tree.setRoot(filtered(fullTree, query));
    int count = Math.max(0, tree.getExpandedItemCount() - 1);
    matches.setText(count == 0 ? "No matches · Esc clears the filter" : count + " visible items");
  }

  private TreeItem<File> filtered(TreeItem<File> source, String query) {
    if (source instanceof DirectoryItem directory) directory.loadChildren();
    File file = source.getValue();
    var copy = new TreeItem<>(file);
    for (var child : source.getChildren()) {
      var match = filtered(child, query);
      if (match != null) copy.getChildren().add(match);
    }
    String relative = rootDir.toPath().relativize(file.toPath()).toString().replace('\\', '/');
    if (source != fullTree && copy.isLeaf() && !relative.toLowerCase(Locale.ROOT).contains(query)) return null;
    copy.setExpanded(true);
    return copy;
  }

  private void openFile(File f) {
    if (onOpenFile != null) { onOpenFile.accept(f); return; }
    EditorPathExplorer.show(getScene() == null ? null : getScene().getWindow(), f);
  }

  private boolean sameFile(File a, File b) {
    if (a == null || b == null) return false;
    return a.getAbsoluteFile().equals(b.getAbsoluteFile());
  }

  private void revealSelected() {
    File f = getSelectedFile(); if (f == null) return;
    EditorPathExplorer.show(getScene() == null ? null : getScene().getWindow(), f);
  }

  private File currentTargetDirectory() {
    File sel = getSelectedFile();
    if (sel == null) return rootDir;
    return sel.isDirectory() ? sel : sel.getParentFile();
  }

  private void fileProblem(String message) {
    EditorDialogs.error(getScene() == null ? null : getScene().getWindow(), "Project files", message);
  }

  private boolean validName(String name) {
    if (!name.equals(".") && !name.equals("..") && !name.contains("/") && !name.contains("\\")) return true;
    fileProblem("Enter a name without directory separators.");
    return false;
  }

  private void createJesInSelected() {
    File dir = currentTargetDirectory(); if (dir == null) return;
    Optional<String> res = EditorDialogs.promptText(
        getScene() != null ? getScene().getWindow() : null,
        "New JES Script",
        "Create a new JES script",
        "File name (without extension)",
        "scene",
        "scene",
        "Create");
    if (res.isEmpty()) return;
    String base = res.get().trim(); if (base.isEmpty() || !validName(base)) return;
    File f = new File(dir, base.endsWith(".jes") ? base : base + ".jes");
    try (var fw = Files.newBufferedWriter(f.toPath(), java.nio.file.StandardOpenOption.CREATE_NEW)) {
      String sceneName = base.replaceAll("\\.jes$", "");
      fw.write("scene \"" + sceneName + "\" {\n}\n");
    } catch (java.io.IOException ex) {
      fileProblem("Could not create " + f.getName() + ". " + ex.getMessage());
      return;
    }
    refresh();
    selectPath(f);
  }

  private void createVnsInSelected() {
    File dir = currentTargetDirectory(); if (dir == null) return;
    Optional<String> res = EditorDialogs.promptText(
        getScene() != null ? getScene().getWindow() : null,
        "New VNS Script",
        "Create a new VNS script",
        "File name (without extension)",
        "story",
        "story",
        "Create");
    if (res.isEmpty()) return;
    String base = res.get().trim(); if (base.isEmpty() || !validName(base)) return;
    File f = new File(dir, base.endsWith(".vns") ? base : base + ".vns");
    try (var fw = Files.newBufferedWriter(f.toPath(), java.nio.file.StandardOpenOption.CREATE_NEW)) {
      String scen = base.replaceAll("\\.vns$", "");
      fw.write("# New VN Script\n" +
               "@scenario " + scen + "\n\n" +
               "@character narrator \"Narrator\"\n\n" +
               "Narrator: Hello!\n\n" +
               "[end]\n");
    } catch (java.io.IOException ex) {
      fileProblem("Could not create " + f.getName() + ". " + ex.getMessage());
      return;
    }
    refresh();
    selectPath(f);
  }

  private void createFolderInSelected() {
    File dir = currentTargetDirectory(); if (dir == null) return;
    Optional<String> res = EditorDialogs.promptText(
        getScene() != null ? getScene().getWindow() : null,
        "New Folder",
        "Create a new folder",
        "Folder name",
        "new-folder",
        "new-folder",
        "Create");
    if (res.isEmpty()) return;
    String name = res.get().trim(); if (name.isEmpty()) return;
    File f = new File(dir, name);
    if (!validName(name)) return;
    try {
      Files.createDirectory(f.toPath());
    } catch (java.io.IOException ex) {
      fileProblem("Could not create folder. " + ex.getMessage());
      return;
    }
    refresh();
    selectPath(f);
  }

  private void renameSelected() {
    File f = getSelectedFile(); if (f == null || Objects.equals(f, rootDir)) return;
    Optional<String> res = EditorDialogs.promptText(
        getScene() != null ? getScene().getWindow() : null,
        "Rename",
        "Rename " + f.getName(),
        "New name",
        f.getName(),
        f.getName(),
        "Rename");
    if (res.isEmpty()) return;
    String nn = res.get().trim(); if (nn.isEmpty()) return;
    File nf = new File(f.getParentFile(), nn);
    if (f.equals(nf) || !validName(nn)) return;
    try {
      Files.move(f.toPath(), nf.toPath());
      refresh();
      selectPath(nf);
    } catch (java.io.IOException ex) {
      fileProblem("Could not rename " + f.getName() + ". " + ex.getMessage());
    }
  }

  private void deleteSelected() {
    File f = getSelectedFile(); if (f == null || Objects.equals(f, rootDir)) return;
    if (!EditorDialogs.confirm(
        getScene() != null ? getScene().getWindow() : null,
        "Confirm Delete",
        "Delete '" + f.getName() + "'?",
        "Delete",
        true)) {
      return;
    }
    try {
      deleteRecursive(f.toPath());
    } catch (java.io.IOException ex) {
      fileProblem("Could not finish deleting " + f.getName() + ". " + ex.getMessage());
    }
    refresh();
  }

  static void deleteRecursive(Path path) throws java.io.IOException {
    if (Files.isDirectory(path, java.nio.file.LinkOption.NOFOLLOW_LINKS)) {
      try (var entries = Files.newDirectoryStream(path)) {
        for (Path child : entries) deleteRecursive(child);
      }
    }
    Files.deleteIfExists(path);
  }

  private void createJavaInProject() {
    File srcRoot = detectJavaSrcRoot(rootDir);
    if (srcRoot == null) srcRoot = currentTargetDirectory();
    Optional<String> pkgRes = EditorDialogs.promptText(
        getScene() != null ? getScene().getWindow() : null,
        "New Java Class",
        "Create a new Java class",
        "Package",
        "com.jvn.game",
        "com.jvn.game",
        "Next");
    if (pkgRes.isEmpty()) return;
    String pkg = pkgRes.get().trim();
    Optional<String> clsRes = EditorDialogs.promptText(
        getScene() != null ? getScene().getWindow() : null,
        "New Java Class",
        "Create a new Java class",
        "Class name",
        "MyClass",
        "MyClass",
        "Create");
    if (clsRes.isEmpty()) return;
    String cls = clsRes.get().trim();
    if (!javax.lang.model.SourceVersion.isIdentifier(cls) || javax.lang.model.SourceVersion.isKeyword(cls)
        || (!pkg.isEmpty() && !javax.lang.model.SourceVersion.isName(pkg))) {
      fileProblem("Enter a valid Java package and class name.");
      return;
    }
    File destDir = pkg.isEmpty() ? srcRoot : new File(srcRoot, pkg.replace('.', File.separatorChar));
    destDir.mkdirs();
    File f = new File(destDir, cls + ".java");
    try (var fw = Files.newBufferedWriter(f.toPath(), java.nio.file.StandardOpenOption.CREATE_NEW)) {
      if (!pkg.isEmpty()) fw.write("package " + pkg + ";\n\n");
      fw.write("public class " + cls + " {\n}\n");
    } catch (java.io.IOException ex) {
      fileProblem("Could not create " + f.getName() + ". " + ex.getMessage());
      return;
    }
    refresh();
    selectPath(f);
  }

  private File detectJavaSrcRoot(File base) {
    if (base == null || Files.isSymbolicLink(base.toPath())) return null;
    File m = new File(base, "src/main/java");
    if (m.exists() && m.isDirectory()) return m;
    File[] subs = base.listFiles();
    if (subs != null) for (File s : subs) {
      File d = detectJavaSrcRoot(s);
      if (d != null) return d;
    }
    return null;
  }

  private void selectPath(File f) {
    if (f == null) return;
    List<File> chain = new ArrayList<>();
    File cur = f;
    while (cur != null) { chain.add(0, cur); if (Objects.equals(cur, rootDir)) break; cur = cur.getParentFile(); }
    TreeItem<File> node = tree.getRoot();
    for (int i = 1; i < chain.size() && node != null; i++) {
      File want = chain.get(i);
      node.setExpanded(true);
      TreeItem<File> next = null;
      for (TreeItem<File> c : node.getChildren()) if (c.getValue().equals(want)) { next = c; break; }
      node = next;
    }
    if (node != null) tree.getSelectionModel().select(node);
  }
}
