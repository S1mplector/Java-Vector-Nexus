package com.jvn.editor.ui.actioneditor;

import static com.jvn.editor.ui.actioneditor.TimelineRows.HEADER_HEIGHT;
import static com.jvn.editor.ui.actioneditor.TimelineRows.ROW_HEIGHT;
import static com.jvn.editor.ui.actioneditor.TimelineScale.LABEL_WIDTH;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.stream.Collectors;

import com.jvn.core.animation.Easing;
import com.jvn.core.animation.EasingSpec;
import com.jvn.editor.ui.CssIcon;

import javafx.animation.AnimationTimer;
import javafx.geometry.Insets;
import javafx.geometry.Rectangle2D;
import javafx.geometry.Pos;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuItem;
import javafx.scene.control.MenuButton;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToolBar;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.Slider;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.input.ContextMenuEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.ScrollEvent;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Window;
import javafx.util.Pair;

/**
 * Puppeteer's timeline: shows the tracks of entities, groups and the camera with their keyframes, the cues and
 * the playhead.
 */
public class TimelinePanel extends VBox {
    static final double ORBIT_RISK_ICON_SIZE = 12;
    private static final double CONSTRAINT_ICON_SLOT_WIDTH = 20;
    static final String RUNTIME_CAMERA_TARGET = "__camera__";

    private final AnimationProject project;
    private final PuppeteerCommand.Stack commandStack;
    private final Canvas canvas;
    private final ScrollPane scrollPane;
    private final Pane canvasContainer;

    // Zoom controls
    private final ToolBar zoomHeader;
    private final MenuButton addProperty = new MenuButton("Property", CssIcon.plus());
    private final ToggleButton showAll = new ToggleButton("Show all");
    private final MenuButton easing = new MenuButton("Easing");
    private final MenuButton motion = new MenuButton("Motion");
    private final MotionMenu motionItems = new MotionMenu(this,
        KeyframeTimingMenu.dialog(() -> getScene() == null ? null : getScene().getWindow()));
    private PreviewFrameGrid frameGrid = PreviewFrameGrid.DEFAULT;
    private final MenuButton timing = new MenuButton("Timing");
    private final KeyframeTimingMenu timingItems = new KeyframeTimingMenu(this,
        KeyframeTimingMenu.dialog(() -> getScene() == null ? null : getScene().getWindow()));
    private final Button loopSelection = new Button("Loop selection");
    private final ToggleButton ripple = new ToggleButton("Ripple");
    private final Slider zoomSlider;
    private final Button btnZoomOut;
    private final Button btnZoomIn;
    private final Button btnZoomFit;
    private final Label lblZoomLevel;

    private final TimelineScale scale = new TimelineScale();
    private final TimelineRows rows;
    private boolean snapEnabled = true;
    private double snapStepMs = 50;

    private String selectedEntity;
    private boolean selectedGroup = false;
    private PropertyType selectedProperty;
    private Keyframe selectedKeyframe;
    private EditorEventCue selectedExpressionCue;
    private final KeyframeSelectionModel selectionModel = new KeyframeSelectionModel();

    private Consumer<Keyframe> onKeyframeSelected;
    private Consumer<EditorEventCue> onEventCueSelected;
    private BiConsumer<String, Double> onExpressionKeyframeRequested;
    private Consumer<Double> onPlayheadChanged;
    private BiConsumer<String, Boolean> onTargetSelectionChanged;
    private Runnable onEdited;

    private boolean draggingPlayhead = false;
    private boolean draggingKeyframe = false;
    private boolean draggingExpressionCue = false;
    private double expressionDragStartTimeMs;
    private double expressionDragScrollOffsetMs;
    private boolean marqueeSelecting = false;
    private double dragAnchorX;
    private double marqueeStartX;
    private double marqueeStartY;
    private double marqueeEndX;
    private double marqueeEndY;
    private TimelineHover hover = TimelineHover.NONE;
    private KeyframeEdits dragEdit;
    /** One of several selected keyframes that was pressed and not dragged yet, or null. */
    private KeyframeHit clickedSelection;
    private double dragScrollMs;
    private List<ClipboardEntry> copiedKeyframes = List.of();

    // Graph editor mode
    private boolean graphMode = false;
    private final GraphEditorPanel graphEditorPanel;
    private final Button btnGraphToggle;

    // Context menu / interaction state
    private ContextMenu activeContextMenu;
    private static EasingSpec easingClipboard;
    private static Easing.Interpolation interpolationClipboard;
    private EasingCurveDialog easingCurveDialog;

    // Middle-mouse panning
    private boolean middlePanning = false;
    private double middlePanStartX;
    private double middlePanStartY;
    private double middlePanStartScrollX;
    private double middlePanStartScrollY;

    // Auto-scroll during keyframe drag
    private AnimationTimer dragAutoScrollTimer;
    private double lastDragMouseX;
    private static final double AUTO_SCROLL_EDGE_PX = 40.0;
    /** How far the mouse can move during a click before it counts as a drag. */
    private static final double CLICK_TOLERANCE_PX = 3.0;
    private static final double AUTO_SCROLL_MAX_SPEED_PX = 18.0;

    public record ClipboardEntry(String sourceName,
                                  boolean group,
                                  PropertyType property,
                                  Keyframe keyframe,
                                  double offsetMs) {}
    private record PasteTarget(EntityTrack track, String selectionName, boolean group) {}
    private record KeyframeHit(TimelineRow row, Keyframe keyframe) {}
    private record EventCueHit(EditorEventCue cue) {}
    private record ExpressionCueHit(TimelineRow row, EditorEventCue cue) {}

    public TimelinePanel(AnimationProject project) {
        this(project, null);
    }

    public TimelinePanel(AnimationProject project, PuppeteerCommand.Stack commandStack) {
        this.project = project;
        this.rows = new TimelineRows(project);
        this.commandStack = commandStack;

        // Initialize zoom controls
        btnZoomOut = new Button("", CssIcon.timelineZoomOut());
        btnZoomOut.setPrefWidth(34);
        btnZoomOut.setTooltip(new Tooltip("Zoom out timeline"));
        btnZoomOut.setStyle(timelineToolButtonStyle(false));
        btnZoomOut.setOnAction(e -> zoomStep(0.8));

        btnZoomIn = new Button("", CssIcon.timelineZoomIn());
        btnZoomIn.setPrefWidth(34);
        btnZoomIn.setTooltip(new Tooltip("Zoom in timeline"));
        btnZoomIn.setStyle(timelineToolButtonStyle(false));
        btnZoomIn.setOnAction(e -> zoomStep(1.2));

        btnZoomFit = new Button("", CssIcon.timelineFit());
        btnZoomFit.setPrefWidth(38);
        btnZoomFit.setTooltip(new Tooltip("Fit the full timeline in view"));
        btnZoomFit.setStyle(timelineToolButtonStyle(false));
        btnZoomFit.setOnAction(e -> zoomToFit());

        lblZoomLevel = new Label(scale.label());
        lblZoomLevel.setStyle("-fx-text-fill: #a6a6a6; -fx-font-size: 11px; -fx-min-width: 60;");

        zoomSlider = new Slider(TimelineScale.MIN_PIXELS_PER_MS, TimelineScale.MAX_PIXELS_PER_MS, scale.pixelsPerMs());
        zoomSlider.setPrefWidth(150);
        zoomSlider.setStyle("-fx-control-inner-background: #2a2a2a;");
        zoomSlider.valueProperty().addListener((obs, oldVal, newVal) -> {
            scale.setPixelsPerMs(newVal.doubleValue());
            clampScrollOffsets();
            render();
            lblZoomLevel.setText(scale.label());
        });

        btnGraphToggle = new Button("", CssIcon.timelineGraph());
        btnGraphToggle.setPrefWidth(38);
        btnGraphToggle.setTooltip(new Tooltip("Toggle graph view"));
        btnGraphToggle.setStyle(timelineToolButtonStyle(false));
        btnGraphToggle.setOnAction(e -> toggleGraphMode());

        addProperty.setId("puppeteer-add-property");
        addProperty.setTooltip(new Tooltip("Reveal a property for this target. Press K to key it."));
        addProperty.setOnShowing(e -> {
            addProperty.getItems().clear();
            for (PropertyType property : editablePropertiesForSelection()) {
                if (property.isCameraProperty() != isRuntimeCameraSelected()) continue;
                var item = new MenuItem(property.getDisplayName());
                item.setOnAction(event -> {
                    setSelectedProperty(property);
                    notifyKeyframeSelectionChanged();
                    revealSelectedLane();
                });
                addProperty.getItems().add(item);
            }
        });
        showAll.setId("puppeteer-show-all");
        showAll.setTooltip(new Tooltip("Show every supported property of the selected target"));
        showAll.setOnAction(e -> { refresh(); revealSelectedLane(); });
        easing.setId("puppeteer-easing");
        easing.getItems().addAll(easingChoices());
        var curve = new MenuItem("Edit curve…");
        curve.setOnAction(e -> openEasingCurveEditor());
        easing.getItems().addAll(new SeparatorMenuItem(), curve);
        motion.setId("puppeteer-motion");
        motion.setTooltip(new Tooltip("Key a pose or breakdown on the active target, or extend the selected motion"));
        motion.setOnShowing(e -> motion.getItems().setAll(motionItems.items()));
        motion.getItems().setAll(motionItems.items());
        timing.setId("puppeteer-timing");
        timing.setTooltip(new Tooltip("Move, space, reverse or stagger the selected keys"));
        timing.setOnShowing(e -> timing.getItems().setAll(timingItems.items()));
        // A menu button without entries never opens and could not fill itself.
        timing.getItems().setAll(timingItems.items());
        loopSelection.setId("puppeteer-loop-selection");
        loopSelection.setTooltip(new Tooltip("Loop between selected keys or from the previous key to this one"));
        loopSelection.setOnAction(e -> toggleSelectionLoop());
        ripple.setId("puppeteer-ripple");
        ripple.setTooltip(new Tooltip("Move later keys along with a drag or nudge"));
        ripple.setOnAction(e -> setRippleRetimeEnabled(ripple.isSelected()));
        for (var control : List.of(addProperty, showAll, easing, timing, motion, loopSelection, ripple)) {
            control.getStyleClass().add("puppeteer-command");
        }
        zoomSlider.setPrefWidth(90);
        zoomHeader = new ToolBar(addProperty, showAll, easing, timing, motion, loopSelection, ripple,
            btnZoomOut, zoomSlider, btnZoomIn, btnZoomFit, lblZoomLevel, btnGraphToggle);
        zoomHeader.setPadding(new Insets(6, 8, 6, 8));
        zoomHeader.setStyle("-fx-background-color: #1a1a1a; -fx-border-color: #333; -fx-border-width: 0 0 1 0;");

        canvas = new Canvas(800, 400);
        canvasContainer = new Pane(canvas);
        scrollPane = new ScrollPane(canvasContainer);
        scrollPane.setFitToWidth(true);
        scrollPane.setFitToHeight(true);
        scrollPane.setPannable(false);
        scrollPane.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scrollPane.setVbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scrollPane.setStyle("-fx-background: #121212; -fx-background-color: #121212;");

        graphEditorPanel = new GraphEditorPanel(project, commandStack, selectionModel);
        graphEditorPanel.setSnap(this::snapTime);
        graphEditorPanel.setOnEdited(() -> {
            notifyKeyframeSelectionChanged();
            notifyEdited();
        });
        graphEditorPanel.setOnKeyframeSelected(kf -> {
            selectedKeyframe = kf;
            selectedProperty = graphEditorPanel.activeProperty();
            notifyKeyframeSelectionChanged();
            render();
        });
        graphEditorPanel.setOnPlayheadChanged(t -> { if (onPlayheadChanged != null) onPlayheadChanged.accept(t); });
        graphEditorPanel.setOnOpenEasingEditor(this::openEasingCurveEditor);
        graphEditorPanel.setVisible(false);
        graphEditorPanel.setManaged(false);

        getChildren().addAll(zoomHeader, scrollPane, graphEditorPanel);
        VBox.setVgrow(scrollPane, Priority.ALWAYS);
        VBox.setVgrow(graphEditorPanel, Priority.ALWAYS);
        setStyle("-fx-background-color: #121212;");

        canvas.setOnMousePressed(this::handleMousePressed);
        canvas.setOnMouseDragged(this::handleMouseDragged);
        canvas.setOnMouseReleased(this::handleMouseReleased);
        canvas.setOnMouseClicked(this::handleMouseClicked);
        canvas.setOnMouseMoved(this::handleMouseMoved);
        canvas.setOnMouseExited(this::handleMouseExited);
        canvas.setOnContextMenuRequested(this::handleContextMenuRequested);
        scrollPane.addEventFilter(ScrollEvent.SCROLL, this::handleScroll);

        widthProperty().addListener((obs, oldVal, newVal) -> {
            updateCanvasViewportSize();
            render();
        });

        heightProperty().addListener((obs, oldVal, newVal) -> {
            updateCanvasViewportSize();
            render();
        });

        updateCanvasViewportSize();
        render();
    }

    public void setOnKeyframeSelected(Consumer<Keyframe> callback) { this.onKeyframeSelected = callback; }
    public void setOnEventCueSelected(Consumer<EditorEventCue> callback) { this.onEventCueSelected = callback; }
    public void setOnExpressionKeyframeRequested(BiConsumer<String, Double> callback) {
        this.onExpressionKeyframeRequested = callback;
    }
    public void setOnPlayheadChanged(Consumer<Double> callback) { this.onPlayheadChanged = callback; }
    public void setOnTargetSelectionChanged(BiConsumer<String, Boolean> callback) { this.onTargetSelectionChanged = callback; }
    public void setOnEdited(Runnable callback) { this.onEdited = callback; }

    public void setSelectedEntity(String name) {
        setSelectedTarget(name, false);
    }

    public void setSelectedGroup(String name) {
        setSelectedTarget(name, true);
    }

    public void setSelectedTarget(String name, boolean group) {
        boolean changed = !Objects.equals(this.selectedEntity, name) || this.selectedGroup != group;
        this.selectedEntity = name;
        this.selectedGroup = group;
        if (changed) {
            clearKeyframeSelection();
            selectedExpressionCue = null;
        }
        if (this.selectedEntity != null && this.selectedProperty == null) {
            this.selectedProperty = PropertyType.X;
        }
        if (this.selectedProperty != null && !isPropertySupportedForSelection(this.selectedProperty)) {
            this.selectedProperty = defaultPropertyForSelection();
        }
        if (changed) {
            notifyTargetSelectionChanged();
        }
        render();
    }

    public String getSelectedEntity() { return selectedEntity; }
    public boolean isSelectedGroup() { return selectedGroup; }
    public boolean isRuntimeCameraSelected() { return !selectedGroup && isRuntimeCameraTarget(selectedEntity); }
    public PropertyType getSelectedProperty() { return selectedProperty; }
    public void setSelectedProperty(PropertyType property) {
        if (property != null && !isPropertySupportedForSelection(property)) {
            property = defaultPropertyForSelection();
        }
        boolean changed = this.selectedProperty != property;
        this.selectedProperty = property;
        if (changed) {
            clearKeyframeSelection();
        }
        render();
    }

    public boolean isSnapEnabled() { return snapEnabled; }
    public void setSnapEnabled(boolean enabled) { this.snapEnabled = enabled; render(); }
    public double getSnapStepMs() { return snapStepMs; }
    public void setSnapStepMs(double stepMs) {
        if (Double.isFinite(stepMs)) this.snapStepMs = Math.max(1.0, stepMs);
        render();
    }

    public void setPlayhead(double timeMs) {
        project.setPlayheadMs(timeMs);
        render();
    }

    public void refresh() {
        if (selectedExpressionCue != null && !project.getEditorEventCues().contains(selectedExpressionCue)) {
            selectedExpressionCue = null;
            draggingExpressionCue = false;
        }
        updateCanvasViewportSize();
        clampScrollOffsets();
        render();
    }

    private java.util.function.ToDoubleBiFunction<EntityTrack, PropertyType> baseline =
        (track, property) -> projectBaseline(track, property);

    private double projectBaseline(EntityTrack track, PropertyType property) {
        Double initial = project.getInitialSnapshotValue(track.getEntityName(), property);
        return initial == null ? property.getDefaultValue() : initial;
    }

    void setBaseline(java.util.function.ToDoubleBiFunction<EntityTrack, PropertyType> baseline) {
        this.baseline = baseline;
    }

    private double sample(EntityTrack track, PropertyType property, double time) {
        return PuppeteerEntityValues.valueAtTimeOrFallback(track, property, time, baseline.applyAsDouble(track, property));
    }

    private java.util.function.BooleanSupplier beforeKey = () -> false;
    void setBeforeKey(java.util.function.BooleanSupplier guard) { beforeKey = guard; }

    void setFrameGrid(PreviewFrameGrid grid) { frameGrid = grid; }

    boolean selectionLocked() {
        for (var ref : selectionModel.getSelected()) {
            if (MotionTools.locked(project, resolveTrackForRef(ref))) return true;
        }
        return !selectionModel.hasSelection() && selectedKeyframe != null && MotionTools.locked(project, selectedTrack(false));
    }

    boolean hasPoseSpace(boolean breakdown) {
        var track = selectedTrack(false);
        if (MotionTools.locked(project, track)) return false;
        double time = project.getPlayheadMs();
        for (var property : track.getAnimatedProperties()) {
            if (!isPropertySupportedForSelection(property) || track.findKeyframeAt(property, time) != null) continue;
            if (!breakdown || MotionTools.breakdown(new MotionTools.Lane(track, property), time, 0.5) != null) return true;
        }
        return false;
    }

    boolean keyAnimatedPose() { return insertPose(null); }

    boolean insertBreakdown(double weight) { return insertPose(weight); }

    private boolean insertPose(Double weight) {
        var track = selectedTrack(false);
        if (MotionTools.locked(project, track) || beforeKey.getAsBoolean()) return false;
        double time = project.getPlayheadMs();
        var additions = new ArrayList<MotionTools.Addition>();
        for (var property : track.getAnimatedProperties()) {
            if (!isPropertySupportedForSelection(property) || track.findKeyframeAt(property, time) != null) continue;
            var lane = new MotionTools.Lane(track, property);
            var key = weight == null ? new Keyframe(time, sample(track, property, time))
                : MotionTools.breakdown(lane, time, weight);
            if (key != null) additions.add(new MotionTools.Addition(lane, key));
        }
        return insertMotion(additions, weight == null ? "Key animated pose" : "Insert breakdown");
    }

    /** Returns a reason when the selection cannot be extended. */
    String appendMotion(int copies, boolean mirror) {
        if (selectionLocked()) return "Unlock the selected tracks first.";
        if (beforeKey.getAsBoolean()) return null;
        double gap = activeSnapMs() > 0 ? activeSnapMs() : frameGrid.intervalMs();
        var plan = MotionTools.append(selectionModel.getSelectedOrdered(), this::resolveTrackForRef, copies, gap, mirror);
        if (plan.error() != null) return plan.error();
        insertMotion(plan.additions(), mirror ? "Ping-pong motion" : "Repeat motion");
        return null;
    }

    int previewFps() { return frameGrid.fps(); }

    String bakeHolds(int frames) {
        if (selectionLocked()) return "Unlock the selected tracks first.";
        if (beforeKey.getAsBoolean()) return null;
        var plan = MotionTools.holds(selectionModel.getSelectedOrdered(), this::resolveTrackForRef,
            frameGrid.intervalMs() * frames);
        if (plan.error() != null) return plan.error();
        var edit = watchSelection(false);
        for (var change : plan.additions()) {
            var lane = change.lane();
            var key = change.key();
            if (lane.track().findKeyframeAt(lane.property(), key.getTimeMs()) == null) {
                lane.track().addKeyframe(lane.property(), key);
                selectionModel.select(KeyframeSelectionModel.ref(lane.track().getEntityName(), lane.property(), key));
            }
            key.setInterpolation(Easing.Interpolation.HOLD);
        }
        finishEdit(edit, "Bake holds");
        return null;
    }

    private boolean insertMotion(List<MotionTools.Addition> additions, String label) {
        if (additions.isEmpty()) return false;
        var edit = new KeyframeEdits(project, this);
        var inserted = new LinkedHashSet<KeyframeSelectionModel.KeyframeRef>();
        var active = selectedTrack(false);
        MotionTools.Lane primary = null;
        double end = 0;
        for (var addition : additions) {
            var lane = addition.lane();
            edit.watch(lane.track(), lane.property());
            var key = lane.track().upsertKeyframe(lane.property(), addition.key());
            inserted.add(KeyframeSelectionModel.ref(lane.track().getEntityName(), lane.property(), key));
            end = Math.max(end, key.getTimeMs());
            if (primary == null || (lane.track() == active && (primary.track() != active || lane.property() == selectedProperty))) {
                primary = lane;
                selectedKeyframe = key;
            }
        }
        clampOrExpandTimeline(end);
        selectedProperty = primary.property();
        selectedExpressionCue = null;
        if (primary.track() != active) {
            selectedEntity = primary.track().getEntityName();
            selectedGroup = project.getGroup(selectedEntity) != null;
            notifyTargetSelectionChanged();
        }
        selectionModel.replaceSelection(inserted);
        return finishEdit(edit, label);
    }

    public void addKeyframeAtPlayhead() {
        addKeyframeAtTime(project.getPlayheadMs());
    }

    public void addKeyframeAtTime(double time) {
        if (beforeKey.getAsBoolean()) return;
        if (selectedEntity == null) return;
        if (selectedProperty == null) selectedProperty = defaultPropertyForSelection();
        if (selectedProperty == null) return;
        if (!isPropertySupportedForSelection(selectedProperty)) return;
        EntityTrack track = selectedTrack(true);
        if (MotionTools.locked(project, track)) return;

        var edit = new KeyframeEdits(project, this);
        time = clampOrExpandTimeline(snapTime(Math.max(0, time)));
        double value = sample(track, selectedProperty, time);
        edit.watch(track, selectedProperty);
        Keyframe kf = track.upsertKeyframe(selectedProperty, new Keyframe(time, value));
        selectionModel.clearSelection();
        if (kf != null) selectionModel.select(KeyframeSelectionModel.ref(selectedEntity, selectedProperty, kf));
        selectedKeyframe = kf;
        if (!finishEdit(edit, "Add keyframe")) {
            notifyKeyframeSelectionChanged();
            render();
        }
    }

    /**
     * Multi-entity batch keyframing: add a keyframe at the given time for every entity track
     * in the project on the currently selected property.
     */
    public void addKeyframeForAllEntities(double time, PropertyType property) {
        if (beforeKey.getAsBoolean()) return;
        if (property == null) return;
        time = clampOrExpandTimeline(snapTime(Math.max(0, time)));
        List<PuppeteerCommand> cmds = new ArrayList<>();
        Iterable<EntityTrack> targets = property.isCameraProperty()
            ? List.of(rows.runtimeCameraTrack(true)) : project.getTracks();
        for (EntityTrack track : targets) {
            if (MotionTools.locked(project, track) || track.findKeyframeAt(property, time) != null
                || (!property.isCameraProperty() && isRuntimeCameraTarget(track.getEntityName()))) continue;
            double value = sample(track, property, time);
            cmds.add(PuppeteerCommand.upsertKeyframe(track, property, time, value));
        }
        if (cmds.isEmpty()) return;
        if (commandStack != null) {
            commandStack.execute(PuppeteerCommand.composite("Add keyframe for all entities", cmds));
        } else {
            for (PuppeteerCommand cmd : cmds) cmd.execute();
        }
        notifyEdited();
        render();
    }

    public void deleteSelectedKeyframe() {
        if (selectionLocked()) return;
        if (selectedExpressionCue != null) {
            EditorEventCue cue = selectedExpressionCue;
            if (commandStack != null) {
                commandStack.execute(new PuppeteerCommand(
                    "Delete expression keyframe",
                    () -> project.removeEditorEventCue(cue),
                    () -> project.addEditorEventCue(cue)));
            } else {
                project.removeEditorEventCue(cue);
            }
            selectedExpressionCue = null;
            draggingExpressionCue = false;
            notifyEdited();
            render();
            return;
        }
        List<PuppeteerCommand> cmds = new ArrayList<>();
        if (selectionModel.hasSelection()) {
            for (KeyframeSelectionModel.KeyframeRef ref : new ArrayList<>(selectionModel.getSelected())) {
                EntityTrack track = resolveTrackForRef(ref);
                if (track == null || ref.property() == null || ref.keyframe() == null) continue;
                cmds.add(PuppeteerCommand.removeKeyframe(track, ref.property(), ref.keyframe()));
            }
        } else if (selectedKeyframe != null && selectedProperty != null) {
            if (selectedEntity == null) return;
            EntityTrack track = selectedTrack(false);
            if (track == null) return;
            cmds.add(PuppeteerCommand.removeKeyframe(track, selectedProperty, selectedKeyframe));
        } else {
            return;
        }
        if (commandStack != null && !cmds.isEmpty()) {
            commandStack.execute(PuppeteerCommand.composite("Delete keyframes", cmds));
        } else {
            for (PuppeteerCommand cmd : cmds) cmd.execute();
        }
        clearKeyframeSelection();
        notifyEdited();
        render();
    }

    public Set<Keyframe> getSelectedKeyframes() {
        return selectionModel.getSelected().stream()
            .map(KeyframeSelectionModel.KeyframeRef::keyframe)
            .filter(Objects::nonNull)
            .collect(Collectors.toCollection(LinkedHashSet::new));
    }
    public KeyframeSelectionModel getSelectionModel() { return selectionModel; }
    public int getSelectionCount() { return selectionModel.getSelectionCount(); }
    public int getCopiedKeyframeCount() { return copiedKeyframes.size(); }

    KeyframeEdits watchSelection(boolean includeRipple) {
        var edit = new KeyframeEdits(project, this);
        for (var ref : selectionModel.getSelected()) edit.watch(resolveTrackForRef(ref), ref.property());
        if (selectedKeyframe != null) edit.watch(selectedTrack(false), selectedProperty);
        if (includeRipple && isRippleRetimeEnabled()) {
            for (var track : project.getTracks()) {
                for (var property : track.getAnimatedProperties()) edit.watch(track, property);
            }
            for (var group : project.getGroups()) {
                var track = group.getGroupTrack();
                for (var property : track.getAnimatedProperties()) edit.watch(track, property);
            }
        }
        return edit;
    }

    Runnable captureSelection() {
        var refs = List.copyOf(selectionModel.getSelected());
        var primary = selectedKeyframe;
        var property = selectedProperty;
        String name = selectedEntity;
        boolean group = selectedGroup;
        double time = project.getPlayheadMs();
        return () -> {
            setSelectedTarget(name, group);
            selectedProperty = property;
            selectedKeyframe = primary;
            selectionModel.replaceSelection(refs);
            project.setPlayheadMs(time);
        };
    }

    void refreshSelection() {
        var valid = selectionModel.getSelectedOrdered().stream().filter(ref -> {
            var track = resolveTrackForRef(ref);
            return track != null && track.getKeyframes(ref.property()).contains(ref.keyframe());
        }).toList();
        selectionModel.replaceSelection(new LinkedHashSet<>(valid));
        if (valid.stream().noneMatch(ref -> ref.keyframe() == selectedKeyframe)) {
            selectedKeyframe = valid.isEmpty() ? null : valid.get(valid.size() - 1).keyframe();
        }
        notifyKeyframeSelectionChanged();
    }

    private boolean finishEdit(KeyframeEdits edit, String name) {
        PuppeteerCommand change = edit.finish(name);
        if (change == null) return false;
        if (commandStack != null) commandStack.pushExecuted(change);
        notifyKeyframeSelectionChanged();
        notifyEdited();
        render();
        return true;
    }

    public void nudgeSelectedKeyframes(double deltaMs) {
        if (selectionLocked()) return;
        if (!selectionModel.hasSelection() && selectedKeyframe != null) {
            selectionModel.select(KeyframeSelectionModel.ref(currentStorageSelectionName(), selectedProperty, selectedKeyframe));
        }
        if (!selectionModel.hasSelection() || !Double.isFinite(deltaMs)) return;
        var before = watchSelection(true);
        retimeSelection().moveBy(deltaMs, snapEnabled && Math.abs(deltaMs) > 1 ? snapStepMs : 0, isRippleRetimeEnabled());
        finishEdit(before, "Nudge keyframes");
    }

    /** Returns the operations that change the times of the selected keyframes, or of the one being edited. */
    KeyframeRetiming retimeSelection() {
        if (!selectionModel.hasSelection() && selectedKeyframe != null) {
            return new KeyframeRetiming(project, List.of(KeyframeSelectionModel.ref(
                currentStorageSelectionName(), selectedProperty, selectedKeyframe)));
        }
        return new KeyframeRetiming(project, selectionModel.getSelected());
    }

    /** Makes a change to the times of the selection as one step in the history. Returns whether anything changed. */
    private boolean retime(String name, java.util.function.Predicate<KeyframeRetiming> change) {
        if (selectionLocked()) return false;
        var before = watchSelection(false);
        return change.test(retimeSelection()) && finishEdit(before, name);
    }

    private double activeSnapMs() {
        return snapEnabled ? snapStepMs : 0.0;
    }

    /** Spaces the selected poses evenly. Returns whether anything changed; this needs at least three poses. */
    public boolean distributeSelectedKeyframes() {
        return retime("Distribute keyframes", keys -> keys.distribute(activeSnapMs()));
    }

    /** Plays the selected movement backwards, including its easings. Returns whether anything changed. */
    public boolean reverseSelectedKeyframes() {
        return retime("Reverse keyframes", KeyframeRetiming::reverse);
    }

    /** Changes the distances between the selected keyframes, 2 for twice as long. Returns whether anything changed. */
    public boolean stretchSelectedKeyframes(double factor) {
        return retime("Stretch keyframes", keys -> keys.stretch(factor, activeSnapMs()));
    }

    /** Stretches the selected keyframes to an exact length in milliseconds. Returns whether anything changed. */
    public boolean setSelectionLength(double lengthMs) {
        return retime("Set length of keyframes", keys -> keys.setLength(lengthMs));
    }

    /**
     * Lets the selected targets start one after another, see {@link KeyframeRetiming#stagger}. Returns whether anything
     * changed.
     *
     * @param delayMs time between two starts in milliseconds; negative to begin with the last target
     */
    public boolean staggerSelection(double delayMs) {
        return retime("Stagger keyframes", keys -> keys.stagger(delayMs));
    }

    /** Moves the selected keyframes so that the first one is at the playhead. Returns whether anything changed. */
    public boolean moveSelectionToPlayhead() {
        return moveSelectionToTime(project.getPlayheadMs());
    }

    /** Moves the selected keyframes together so that the first one is at a time, rounded to the grid if that is on. */
    boolean moveSelectionToTime(double timeMs) {
        return retime("Move keyframes to time", keys -> keys.moveTo(Math.max(0, snapTime(timeMs))));
    }

    public boolean isRippleRetimeEnabled() {
        return selectionModel.isRippleRetimeEnabled();
    }

    public void setRippleRetimeEnabled(boolean enabled) {
        selectionModel.setRippleRetimeEnabled(enabled);
        ripple.setSelected(enabled);
    }

    public boolean copySelectedKeyframes() {
        List<ClipboardEntry> entries = collectClipboardEntries();
        if (entries.isEmpty()) return false;
        double anchor = Double.POSITIVE_INFINITY;
        for (ClipboardEntry entry : entries) {
            anchor = Math.min(anchor, entry.keyframe().getTimeMs());
        }
        if (!Double.isFinite(anchor)) return false;

        List<ClipboardEntry> snapshot = new ArrayList<>();
        for (ClipboardEntry entry : entries) {
            snapshot.add(new ClipboardEntry(
                entry.sourceName(),
                entry.group(),
                entry.property(),
                entry.keyframe().copy(),
                entry.keyframe().getTimeMs() - anchor));
        }
        snapshot.sort(Comparator.comparingDouble((ClipboardEntry e) -> e.offsetMs())
            .thenComparing((ClipboardEntry e) -> e.sourceName(), Comparator.nullsLast(String::compareTo))
            .thenComparingInt(e -> e.property().ordinal()));
        copiedKeyframes = List.copyOf(snapshot);
        return !copiedKeyframes.isEmpty();
    }

    public List<ClipboardEntry> getCopiedKeyframes() {
        return List.copyOf(copiedKeyframes);
    }

    public void setCopiedKeyframes(List<ClipboardEntry> entries) {
        if (entries == null) {
            copiedKeyframes = List.of();
        } else {
            copiedKeyframes = List.copyOf(entries);
        }
    }

    public boolean pasteCopiedKeyframesAtPlayhead() {
        if (copiedKeyframes.isEmpty()) return false;
        EntityTrack selectedTargetTrack = selectedTrack(true);
        boolean retargetSingleSource = selectedTargetTrack != null && clipboardHasSingleSourceTarget();

        for (var entry : copiedKeyframes) {
            var target = resolvePasteTarget(entry, selectedTargetTrack, retargetSingleSource);
            if (target != null && MotionTools.locked(project, target.track())) return false;
        }
        double playhead = clampToTimeline(snapTime(project.getPlayheadMs()));
        Keyframe previousPrimary = selectedKeyframe;
        PropertyType previousProperty = selectedProperty;

        Set<KeyframeSelectionModel.KeyframeRef> previousRefs = new LinkedHashSet<>(selectionModel.getSelected());
        var edit = new KeyframeEdits(project, this);
        selectionModel.clearSelection();
        selectedKeyframe = null;

        PropertyType firstProperty = null;
        int pasted = 0;
        for (ClipboardEntry entry : copiedKeyframes) {
            PropertyType property = entry.property();
            PasteTarget target = resolvePasteTarget(entry, selectedTargetTrack, retargetSingleSource);
            if (target == null || !isPropertySupportedForTarget(property, target.selectionName(), target.group())) continue;
            edit.watch(target.track(), property);
            Keyframe copy = entry.keyframe().copy();
            // Snap the block once. Rounding every key can merge closely spaced poses.
            copy.setTimeMs(clampOrExpandTimeline(playhead + entry.offsetMs()));
            Keyframe inserted = target.track().upsertKeyframe(property, copy);
            if (inserted == null) continue;
            if (firstProperty == null) firstProperty = property;
            selectionModel.select(KeyframeSelectionModel.ref(target.track().getEntityName(), property, inserted));
            selectedKeyframe = inserted;
            selectedEntity = target.selectionName();
            selectedGroup = target.group();
            pasted++;
        }
        if (pasted == 0) {
            selectionModel.replaceSelection(previousRefs);
            selectedKeyframe = previousPrimary;
            selectedProperty = previousProperty;
            if (onKeyframeSelected != null) onKeyframeSelected.accept(selectedKeyframe);
            render();
            return false;
        }

        if (firstProperty != null) selectedProperty = firstProperty;
        return finishEdit(edit, "Paste keyframes");
    }

    public boolean duplicateSelectedKeyframes(double deltaMs) {
        if (selectionLocked() || Math.abs(deltaMs) < 1e-9) return false;
        List<ClipboardEntry> entries = collectClipboardEntries();
        if (entries.isEmpty()) return false;

        double first = entries.stream().mapToDouble(entry -> entry.keyframe().getTimeMs()).min().orElseThrow();
        double shift = Math.max(0.0, snapTime(first + deltaMs)) - first;
        if (Math.abs(shift) < 1e-9) return false;
        // An inserted key can overwrite a later source key. Snapshot the whole block first.
        entries = entries.stream().map(entry -> new ClipboardEntry(
            entry.sourceName(), entry.group(), entry.property(), entry.keyframe().copy(), 0.0)).toList();
        var edit = new KeyframeEdits(project, this);
        selectionModel.clearSelection();
        selectedKeyframe = null;

        PropertyType firstProperty = null;
        int duplicated = 0;
        for (ClipboardEntry entry : entries) {
            PropertyType property = entry.property();
            PasteTarget target = resolvePasteTarget(entry, null, false);
            if (target == null || !isPropertySupportedForTarget(property, target.selectionName(), target.group())) continue;
            edit.watch(target.track(), property);
            Keyframe copy = entry.keyframe();
            copy.setTimeMs(clampOrExpandTimeline(copy.getTimeMs() + shift));
            Keyframe inserted = target.track().upsertKeyframe(property, copy);
            if (inserted == null) continue;
            if (firstProperty == null) firstProperty = property;
            selectionModel.select(KeyframeSelectionModel.ref(target.track().getEntityName(), property, inserted));
            selectedKeyframe = inserted;
            selectedEntity = target.selectionName();
            selectedGroup = target.group();
            duplicated++;
        }
        if (duplicated == 0) {
            clearKeyframeSelection();
            render();
            return false;
        }

        if (firstProperty != null) selectedProperty = firstProperty;
        return finishEdit(edit, "Duplicate keyframes");
    }

    private void toggleGraphMode() {
        graphMode = !graphMode;
        scrollPane.setVisible(!graphMode);
        scrollPane.setManaged(!graphMode);
        graphEditorPanel.setVisible(graphMode);
        graphEditorPanel.setManaged(graphMode);
        btnGraphToggle.setGraphic(CssIcon.timelineGraph(graphMode ? "#79c8ff" : "#9ca9e8"));
        btnGraphToggle.setStyle(timelineToolButtonStyle(graphMode));
        render();
    }

    private static String timelineToolButtonStyle(boolean active) {
        String background = active ? "#20364b" : "#25282c";
        String border = active ? "#5085ad" : "#454a50";
        return "-fx-background-color: " + background + ";"
            + " -fx-background-radius: 5;"
            + " -fx-border-color: " + border + ";"
            + " -fx-border-radius: 5;"
            + " -fx-border-width: 1;"
            + " -fx-padding: 5 8 5 8;"
            + " -fx-focus-color: transparent;"
            + " -fx-faint-focus-color: transparent;";
    }

    private List<MenuItem> easingChoices() {
        return List.of(
            easingMenuItem("Linear", Easing.Type.LINEAR),
            easingMenuItem("Ease In (Quad)", Easing.Type.EASE_IN_QUAD),
            easingMenuItem("Ease Out (Quad)", Easing.Type.EASE_OUT_QUAD),
            easingMenuItem("Ease In-Out (Quad)", Easing.Type.EASE_IN_OUT_QUAD),
            new SeparatorMenuItem(),
            easingMenuItem("Ease In (Cubic)", Easing.Type.EASE_IN_CUBIC),
            easingMenuItem("Ease Out (Cubic)", Easing.Type.EASE_OUT_CUBIC),
            easingMenuItem("Ease In-Out (Cubic)", Easing.Type.EASE_IN_OUT_CUBIC)
        );
    }

    private double[] selectionSpan() {
        var keys = selectionModel.getSelectedOrdered();
        if (keys.isEmpty()) return null;
        var first = keys.get(0);
        double start = first.keyframe().getTimeMs();
        double end = keys.get(keys.size() - 1).keyframe().getTimeMs();
        if (end <= start) {
            var track = resolveTrackForRef(first);
            if (track == null) return null;
            for (var key : track.getKeyframes(first.property())) {
                if (key.getTimeMs() >= end) break;
                start = key.getTimeMs();
            }
        }
        return end > start ? new double[]{start, end} : null;
    }

    private void toggleSelectionLoop() {
        double[] span = selectionSpan();
        double start = project.getLoopStartMs(), end = project.getLoopEndMs();
        boolean looping = project.isLooping();
        boolean clear = project.hasLoopRegion() && looping;
        if (!clear && span == null) return;
        var edit = new PuppeteerCommand(clear ? "Clear loop" : "Loop selection", () -> {
            if (clear) project.clearLoopRegion();
            else project.setLoopRegion(span[0], span[1]);
            project.setLooping(!clear);
        }, () -> {
            if (end > start) project.setLoopRegion(start, end);
            else project.clearLoopRegion();
            project.setLooping(looping);
        });
        if (commandStack == null) edit.execute();
        else commandStack.execute(edit);
        notifyEdited();
        render();
    }

    private void render() {
        addProperty.setDisable(selectedEntity == null);
        boolean readOnly = !selectionModel.hasSelection() || selectionLocked();
        easing.setDisable(readOnly);
        timing.setDisable(readOnly);
        boolean looping = project.hasLoopRegion() && project.isLooping();
        loopSelection.setText(looping ? "Clear loop" : "Loop selection");
        loopSelection.setDisable(!looping && selectionSpan() == null);
        if (graphMode) {
            graphEditorPanel.sync(scale.scrollX(), scale.pixelsPerMs(),
                selectedEntity, selectedGroup, selectedProperty, selectedKeyframe);
            return;
        }
        new TimelinePainter(canvas.getGraphicsContext2D(), new TimelinePainter.Frame(
            project, scale, visibleRows(), selection(), selectionModel, selectedKeyframe, selectedExpressionCue, hover,
            marqueeSelecting ? marquee() : null, canvas.getWidth(), canvas.getHeight())).paint();
    }

    /** Returns the selected target and property, and whether all of its properties are shown. */
    private TimelineRows.Selection selection() {
        return new TimelineRows.Selection(selectedEntity, selectedGroup, selectedProperty, showAll.isSelected());
    }

    private List<TimelineRow> visibleRows() {
        return rows.build(selection(), scale.scrollY());
    }

    /** Returns the rectangle between the two corners of the selection that is being dragged. */
    private Rectangle2D marquee() {
        return new Rectangle2D(Math.min(marqueeStartX, marqueeEndX), Math.min(marqueeStartY, marqueeEndY),
            Math.abs(marqueeEndX - marqueeStartX), Math.abs(marqueeEndY - marqueeStartY));
    }

    /** Left-of-icon x-offset for the orbit-pivot-risk badge, kept clear of the constraint icon slot. */
    static double orbitRiskIndicatorX(double width) {
        return width - ORBIT_RISK_ICON_SIZE - 8 - CONSTRAINT_ICON_SLOT_WIDTH;
    }

    private void updateHoverFromMouse(MouseEvent e) {
        double x = e.getX();
        double y = e.getY();
        if (x < LABEL_WIDTH || y < HEADER_HEIGHT || x > canvas.getWidth() || y > canvas.getHeight()) {
            hover = TimelineHover.NONE;
            render();
            return;
        }
        double time = clampToTimeline(scale.timeAt(x));
        ExpressionCueHit expressionHit = findExpressionCueAt(x, y);
        KeyframeHit hit = expressionHit == null ? findKeyframeAt(x, y) : null;
        if (expressionHit != null) {
            hover = TimelineHover.overExpression(x, y, time, expressionHit.row(), expressionHit.cue());
        } else if (hit != null) {
            hover = TimelineHover.overKeyframe(x, y, time, hit.row(), hit.keyframe());
        } else {
            hover = TimelineHover.overRow(x, y, time, findRowAt(y));
        }
        if (expressionHit != null) {
            canvas.setCursor(javafx.scene.Cursor.H_RESIZE);
        } else if (!middlePanning && !draggingExpressionCue) {
            canvas.setCursor(javafx.scene.Cursor.DEFAULT);
        }
        render();
    }

    private void handleMouseMoved(MouseEvent e) {
        updateHoverFromMouse(e);
    }

    private void handleMouseExited(MouseEvent e) {
        hover = TimelineHover.NONE;
        if (!middlePanning && !draggingExpressionCue) {
            canvas.setCursor(javafx.scene.Cursor.DEFAULT);
        }
        render();
    }

    private void handleMousePressed(MouseEvent e) {
        double x = e.getX();
        double y = e.getY();

        dismissContextMenu();
        clickedSelection = null;

        if (e.getButton() == MouseButton.MIDDLE) {
            middlePanning = true;
            middlePanStartX = x;
            middlePanStartY = y;
            middlePanStartScrollX = scale.scrollX();
            middlePanStartScrollY = scale.scrollY();
            canvas.setCursor(javafx.scene.Cursor.MOVE);
            e.consume();
            return;
        }

        if (e.getButton() != MouseButton.PRIMARY) {
            return;
        }

        if (y < HEADER_HEIGHT + 5) {
            draggingPlayhead = true;
            updatePlayheadFromX(x);
            return;
        }

        String orbitRiskEntity = findOrbitRiskIconAt(x, y);
        if (orbitRiskEntity != null) {
            showOrbitRiskExplanation(orbitRiskEntity);
            e.consume();
            return;
        }

        ExpressionCueHit expressionHit = findExpressionCueAt(x, y);
        if (expressionHit != null) {
            selectExpressionRow(expressionHit.row());
            selectedExpressionCue = expressionHit.cue();
            draggingExpressionCue = true;
            expressionDragStartTimeMs = selectedExpressionCue.getTimeMs();
            expressionDragScrollOffsetMs = 0.0;
            dragAnchorX = x;
            lastDragMouseX = x;
            canvas.setCursor(javafx.scene.Cursor.H_RESIZE);
            render();
            return;
        }

        KeyframeHit hit = findKeyframeAt(x, y);
        if (hit != null) {
            selectedExpressionCue = null;
            selectedEntity = hit.row().selectionName();
            selectedGroup = hit.row().group();
            selectedProperty = hit.row().property();

            KeyframeSelectionModel.KeyframeRef ref =
                KeyframeSelectionModel.ref(hit.row().storageName(), hit.row().property(), hit.keyframe());
            if (e.isShiftDown()) {
                selectionModel.toggleSelect(ref);
                selectedKeyframe = selectionModel.getSelectedOrdered().stream()
                    .reduce((first, second) -> second)
                    .map(KeyframeSelectionModel.KeyframeRef::keyframe)
                    .orElse(null);
            } else if (selectionModel.getSelectionCount() > 1 && selectionModel.isSelected(ref)) {
                // Keep the whole selection for a drag. A plain click reduces it to this key on release.
                selectedKeyframe = hit.keyframe();
                clickedSelection = hit;
            } else {
                selectPrimaryKeyframe(hit.row(), hit.keyframe());
            }
            draggingKeyframe = selectedKeyframe != null && !selectionLocked();
            dragAnchorX = x;
            dragEdit = draggingKeyframe ? watchSelection(true) : null;
            dragScrollMs = 0;
            notifyTargetSelectionChanged();
            notifyKeyframeSelectionChanged();
            render();
            return;
        }

        selectedExpressionCue = null;
        clearKeyframeSelection();
        TimelineRow pressedRow = findRowAt(y);
        if (pressedRow != null && pressedRow.expression()) {
            selectExpressionRow(pressedRow);
            marqueeSelecting = false;
            render();
            return;
        }
        selectTrackAt(y);

        marqueeSelecting = y >= HEADER_HEIGHT;
        marqueeStartX = x;
        marqueeStartY = y;
        marqueeEndX = x;
        marqueeEndY = y;
        render();
    }

    private void handleMouseDragged(MouseEvent e) {
        if (middlePanning) {
            double dx = e.getX() - middlePanStartX;
            double dy = e.getY() - middlePanStartY;
            scale.setScrollX(middlePanStartScrollX - dx);
            scale.setScrollY(middlePanStartScrollY - dy);
            clampScrollOffsets();
            render();
            return;
        }
        if (draggingPlayhead) {
            updatePlayheadFromX(e.getX());
        } else if (draggingExpressionCue && selectedExpressionCue != null) {
            double dt = (e.getX() - dragAnchorX) / scale.pixelsPerMs();
            double next = clampOrExpandTimeline(snapTime(
                expressionDragStartTimeMs + expressionDragScrollOffsetMs + dt));
            selectedExpressionCue.setTimeMs(next);
            lastDragMouseX = e.getX();
            ensureDragAutoScrollRunning();
            render();
        } else if (draggingKeyframe && selectedKeyframe != null) {
            double dt = (e.getX() - dragAnchorX) / scale.pixelsPerMs();
            if (Math.abs(e.getX() - dragAnchorX) > CLICK_TOLERANCE_PX) clickedSelection = null;
            dragKeys(dt + dragScrollMs);
            lastDragMouseX = e.getX();
            ensureDragAutoScrollRunning();
            render();
        } else if (marqueeSelecting) {
            marqueeEndX = e.getX();
            marqueeEndY = e.getY();
            applyMarqueeSelection(e.isShiftDown());
            render();
        }
    }

    private void handleMouseReleased(MouseEvent e) {
        e.consume();
        if (middlePanning) {
            middlePanning = false;
            canvas.setCursor(javafx.scene.Cursor.DEFAULT);
            return;
        }
        stopDragAutoScroll();
        if (draggingExpressionCue && selectedExpressionCue != null) {
            EditorEventCue movedCue = selectedExpressionCue;
            double oldTime = expressionDragStartTimeMs;
            double newTime = movedCue.getTimeMs();
            project.sortEditorEventCues();
            if (Math.abs(oldTime - newTime) > 0.001) {
                if (commandStack != null) {
                    commandStack.pushExecuted(new PuppeteerCommand(
                        "Move expression keyframe",
                        () -> {
                            movedCue.setTimeMs(newTime);
                            project.sortEditorEventCues();
                        },
                        () -> {
                            movedCue.setTimeMs(oldTime);
                            project.sortEditorEventCues();
                        }));
                }
                notifyEdited();
            }
        }
        if (draggingKeyframe && dragEdit != null) finishEdit(dragEdit, "Drag keyframes");
        if (clickedSelection != null) {
            selectPrimaryKeyframe(clickedSelection.row(), clickedSelection.keyframe());
            clickedSelection = null;
            notifyKeyframeSelectionChanged();
        }
        if (marqueeSelecting) {
            applyMarqueeSelection(e.isShiftDown());
            marqueeSelecting = false;
            notifyKeyframeSelectionChanged();
        }
        draggingPlayhead = false;
        draggingKeyframe = false;
        draggingExpressionCue = false;
        expressionDragScrollOffsetMs = 0.0;
        canvas.setCursor(javafx.scene.Cursor.DEFAULT);
        dragEdit = null;
        marqueeSelecting = false;
        render();
    }

    private void handleMouseClicked(MouseEvent e) {
        if (e.getButton() == MouseButton.PRIMARY && e.getClickCount() == 2) {
            double x = e.getX();
            double y = e.getY();
            ExpressionCueHit expressionHit = findExpressionCueAt(x, y);
            if (expressionHit != null && onEventCueSelected != null) {
                selectExpressionRow(expressionHit.row());
                onEventCueSelected.accept(expressionHit.cue());
                e.consume();
                return;
            }
            EventCueHit eventCueHit = findEventCueAt(x, y);
            if (eventCueHit != null && onEventCueSelected != null) {
                onEventCueSelected.accept(eventCueHit.cue());
                e.consume();
                return;
            }
            if (y > HEADER_HEIGHT) {
                TimelineRow row = findRowAt(y);
                if (row != null && row.expression()) {
                    double time = clampToTimeline(snapTime(scale.timeAt(x)));
                    selectExpressionRow(row);
                    requestExpressionKeyframe(row.selectionName(), time);
                    e.consume();
                    return;
                }
                KeyframeHit hit = findKeyframeAt(x, y);
                if (hit != null) {
                    selectedEntity = hit.row().selectionName();
                    selectedGroup = hit.row().group();
                    selectedProperty = hit.row().property();
                    selectPrimaryKeyframe(hit.row(), hit.keyframe());
                    notifyTargetSelectionChanged();
                    notifyKeyframeSelectionChanged();
                    render();
                    openEasingCurveEditor();
                } else {
                    selectTrackAt(y);
                    double time = Math.max(0, scale.timeAt(x));
                    addKeyframeAtTime(time);
                }
            }
        }
    }

    private ExpressionCueHit findExpressionCueAt(double x, double y) {
        TimelineRow row = findRowAt(y);
        if (row == null || !row.expression()) return null;
        double cy = row.y() + row.height() / 2.0;
        List<EditorEventCue> cues = rows.expressionCues(row.selectionName());
        for (int i = cues.size() - 1; i >= 0; i--) {
            EditorEventCue cue = cues.get(i);
            double cueX = scale.xOf(cue.getTimeMs());
            if (Math.abs(x - cueX) <= 10.0 && Math.abs(y - cy) <= 10.0) {
                return new ExpressionCueHit(row, cue);
            }
        }
        return null;
    }

    private void selectExpressionRow(TimelineRow row) {
        if (row == null) return;
        selectedEntity = row.selectionName();
        selectedGroup = false;
        clearKeyframeSelection();
        notifyTargetSelectionChanged();
    }

    private void duplicateSelectedExpressionCue() {
        if (selectedExpressionCue == null) return;
        EditorEventCue duplicate = selectedExpressionCue.copy();
        duplicate.setTimeMs(clampOrExpandTimeline(snapTime(
            selectedExpressionCue.getTimeMs() + snapStepMs)));
        if (commandStack != null) {
            commandStack.execute(new PuppeteerCommand(
                "Duplicate expression keyframe",
                () -> project.addEditorEventCue(duplicate),
                () -> project.removeEditorEventCue(duplicate)));
        } else {
            project.addEditorEventCue(duplicate);
        }
        selectedExpressionCue = duplicate;
        notifyEdited();
        render();
    }

    private void requestExpressionKeyframe(String entityName, double timeMs) {
        double time = clampToTimeline(Math.max(0.0, timeMs));
        project.setPlayheadMs(time);
        if (onPlayheadChanged != null) onPlayheadChanged.accept(time);
        if (onExpressionKeyframeRequested != null) {
            onExpressionKeyframeRequested.accept(entityName, time);
        }
        render();
    }

    private EventCueHit findEventCueAt(double x, double y) {
        List<EditorEventCue> cues = project.getEditorEventCues();
        if (cues.isEmpty()) return null;
        double cueY = canvas.getHeight() - 42;
        if (Math.abs(y - cueY) > 14.0) return null;
        for (int i = cues.size() - 1; i >= 0; i--) {
            EditorEventCue cue = cues.get(i);
            if (cue == null || cue.getType() == null || cue.getType().isBlank()) continue;
            double cueX = scale.xOf(cue.getTimeMs());
            double labelWidth = TimelinePainter.eventCueLabelWidth(cue.getTimelineLabel());
            if (x >= cueX - 7 && x <= cueX + 9 + labelWidth) {
                return new EventCueHit(cue);
            }
        }
        return null;
    }

    private void handleScroll(ScrollEvent e) {
        if (e.isControlDown()) {
            scale.zoomAround(e.getDeltaY() > 0 ? 1.2 : 0.8, e.getX());
            showZoom();
        } else {
            scale.setScrollX(scale.scrollX() - e.getDeltaX());
            double maxScrollY = Math.max(0, rows.contentHeight(selection()) - canvas.getHeight());
            scale.setScrollY(Math.min(maxScrollY, scale.scrollY() - e.getDeltaY()));
            render();
        }
        e.consume();
    }

    public double getPixelsPerMs() { return scale.pixelsPerMs(); }
    public void setPixelsPerMs(double ppm) {
        scale.setPixelsPerMs(ppm);
        clampScrollOffsets();
        render();
    }

    private void updateCanvasViewportSize() {
        double viewportWidth = Math.max(1.0, getWidth());
        double viewportHeight = Math.max(1.0, getHeight());
        canvas.setWidth(viewportWidth);
        canvas.setHeight(viewportHeight);
        canvasContainer.setPrefSize(viewportWidth, viewportHeight);
        canvasContainer.setMinSize(viewportWidth, viewportHeight);
        canvasContainer.setMaxSize(viewportWidth, viewportHeight);
        clampScrollOffsets();
    }

    private void clampScrollOffsets() {
        scale.limitScroll(project.getTotalDurationMs(), rows.contentHeight(selection()), canvas.getWidth(), canvas.getHeight());
    }

    /** Zoom to fit the entire timeline duration in the visible area. */
    public void zoomToFit() {
        showTimes(0, Math.max(100, project.getTotalDurationMs()), 0);
    }

    /**
     * Zooms and scrolls to a part of the timeline.
     *
     * @param margin space before the start in pixels
     */
    private void showTimes(double startMs, double lengthMs, double margin) {
        scale.setPixelsPerMs(Math.max(100, canvas.getWidth() - LABEL_WIDTH - 20) / lengthMs);
        scale.setScrollX(startMs * scale.pixelsPerMs() - margin);
        zoomSlider.setValue(scale.pixelsPerMs());
        lblZoomLevel.setText(scale.label());
        render();
    }

    private void zoomStep(double factor) {
        scale.setPixelsPerMs(scale.pixelsPerMs() * factor);
        showZoom();
    }

    /** Updates the slider and the label after the zoom was changed without them, and draws the timeline. */
    private void showZoom() {
        zoomSlider.setValue(scale.pixelsPerMs());
        clampScrollOffsets();
        lblZoomLevel.setText(scale.label());
        render();
    }

    public boolean zoomToSelection() {
        List<Double> times = navigationTimes();
        if (times.isEmpty()) {
            zoomToFit();
            return false;
        }
        double[] window = computeFocusWindow(times.get(0), times.get(times.size() - 1), project.getTotalDurationMs());
        showTimes(window[0], Math.max(100.0, window[1] - window[0]), 12.0);
        return true;
    }

    public boolean jumpPlayheadToPreviousKeyframe() {
        return jumpPlayheadToAdjacentKeyframe(false);
    }

    public boolean jumpPlayheadToNextKeyframe() {
        return jumpPlayheadToAdjacentKeyframe(true);
    }

    private void updatePlayheadFromX(double x) {
        double time = clampToTimeline(snapTime(scale.timeAt(x)));
        project.setPlayheadMs(time);
        if (onPlayheadChanged != null) onPlayheadChanged.accept(time);
        render();
    }

    private KeyframeHit findKeyframeAt(double mx, double my) {
        for (TimelineRow row : visibleRows()) {
            if (row.property() == null) continue;
            if (row.track() == null) continue;
            if (my < row.y() || my > row.y() + row.height()) continue;
            double cy = row.y() + row.height() / 2;
            for (Keyframe keyframe : row.track().getKeyframes(row.property())) {
                double kx = scale.xOf(keyframe.getTimeMs());
                double dist = Math.sqrt(Math.pow(mx - kx, 2) + Math.pow(my - cy, 2));
                if (dist < 10) {
                    return new KeyframeHit(row, keyframe);
                }
            }
        }
        return null;
    }

    /** Returns the entity name if (x,y) lands on an orbit-pivot-risk badge, else null. */
    private String findOrbitRiskIconAt(double mx, double my) {
        if (project == null) return null;
        double iconX = orbitRiskIndicatorX(getWidth());
        for (TimelineRow row : visibleRows()) {
            if (row.group() || row.runtimeCamera() || row.property() != null || row.expression()) continue;
            if (!project.isOrbitPivotAtRisk(row.selectionName())) continue;
            double iconY = row.y() + (ROW_HEIGHT - ORBIT_RISK_ICON_SIZE) / 2;
            if (mx >= iconX - 2 && mx <= iconX + ORBIT_RISK_ICON_SIZE + 2
                && my >= iconY - 2 && my <= iconY + ORBIT_RISK_ICON_SIZE + 2) {
                return row.selectionName();
            }
        }
        return null;
    }

    private void showOrbitRiskExplanation(String entityName) {
        String body = describeOrbitPivotRisk(project, entityName);
        Window owner = getScene() != null ? getScene().getWindow() : null;
        javafx.stage.Stage stage = new javafx.stage.Stage();
        stage.initModality(javafx.stage.Modality.NONE);
        stage.initOwner(owner);
        stage.setTitle("Orbit Pivot Risk: " + entityName);

        javafx.scene.control.TextArea area = new javafx.scene.control.TextArea(body);
        area.setEditable(false);
        area.setWrapText(true);
        area.setStyle("-fx-control-inner-background: #1e1e1e; -fx-text-fill: #e0e0e0;"
            + "-fx-font-size: 12px; -fx-background-color: #1e1e1e;");

        Button close = new Button("Got it");
        close.setDefaultButton(true);
        close.setOnAction(ev -> stage.close());

        VBox root = new VBox(10, area, close);
        root.setPadding(new Insets(14));
        root.setAlignment(Pos.BOTTOM_RIGHT);
        VBox.setVgrow(area, Priority.ALWAYS);

        javafx.scene.Scene scene = new javafx.scene.Scene(root, 480, 320);
        if (getScene() != null) scene.getStylesheets().addAll(getScene().getStylesheets());
        stage.setScene(scene);
        stage.show();
    }

    static String describeOrbitPivotRisk(AnimationProject project, String entityName) {
        if (project == null || entityName == null) return "";
        String sourceEntity = project.getOrbitAnchorSourcesView().get(entityName);
        StringBuilder sb = new StringBuilder();
        sb.append("\"").append(entityName).append("\" has rotation keyframes, but Puppeteer cannot resolve ")
            .append("a valid orbit pivot for it right now.\n\n");

        if (!project.hasOrbitAnchor(entityName) && (sourceEntity == null || sourceEntity.isBlank())) {
            sb.append("No orbit anchor is set on this entity.\n\n")
              .append("What will export: rotation will fall back to a plain positional (X/Y) move — ")
              .append("the entity will appear to travel rather than spin in place.\n\n")
              .append("What will be lost: the pivot-centered rotation you see while an anchor is active.\n\n")
              .append("Fix: place an anchor on the sprite in the Anchors panel and click \"Set Pivot\".");
        } else if (sourceEntity != null && !sourceEntity.isBlank()) {
            sb.append("This entity's pivot is sourced from \"").append(sourceEntity).append("\", ")
              .append("but that entity has no resolvable anchor or scene snapshot.\n\n")
              .append("What will export: rotation will fall back to a plain positional (X/Y) move.\n\n")
              .append("What will be lost: the pivot following \"").append(sourceEntity).append("\".\n\n")
              .append("Fix: give \"").append(sourceEntity).append("\" its own orbit anchor, or set a direct ")
              .append("anchor on \"").append(entityName).append("\" instead.");
        } else {
            sb.append("An orbit anchor is set, but this entity has no valid scene snapshot to pivot around ")
              .append("(it may not currently be visible/selected in the scene).\n\n")
              .append("What will export: rotation will fall back to a plain positional (X/Y) move.\n\n")
              .append("What will be lost: the pivot-centered rotation around the anchor.\n\n")
              .append("Fix: reselect the entity in the scene so Puppeteer captures its snapshot, then re-place the anchor.");
        }
        return sb.toString();
    }

    private TimelineRow findRowAt(double my) {
        for (TimelineRow row : visibleRows()) {
            if (my >= row.y() && my < row.y() + row.height()) {
                return row;
            }
        }
        return null;
    }

    private void selectTrackAt(double my) {
        for (TimelineRow row : visibleRows()) {
            if (my < row.y() || my >= row.y() + row.height()) continue;
            selectedEntity = row.selectionName();
            selectedGroup = row.group();
            selectedProperty = resolveSelectionProperty(row);
            notifyTargetSelectionChanged();
            render();
            return;
        }
    }

    private void dragKeys(double delta) {
        if (dragEdit == null) return;
        dragEdit.restore();
        retimeSelection().moveBy(delta, activeSnapMs(), isRippleRetimeEnabled());
    }

    private Map<PropertyType, List<Keyframe>> selectedKeyframesByProperty(EntityTrack track) {
        Map<PropertyType, List<Keyframe>> byProperty = new HashMap<>();
        if (track == null) return byProperty;

        if (selectionModel.hasSelection()) {
            for (PropertyType property : editablePropertiesForSelection()) {
                List<Keyframe> matches = new ArrayList<>();
                for (Keyframe keyframe : track.getKeyframes(property)) {
                    if (isSelected(track.getEntityName(), property, keyframe)) matches.add(keyframe);
                }
                if (!matches.isEmpty()) {
                    matches.sort(Comparator.comparingDouble(Keyframe::getTimeMs));
                    byProperty.put(property, matches);
                }
            }
            return byProperty;
        }

        if (selectedKeyframe == null || selectedProperty == null) return byProperty;
        if (!isPropertySupportedForSelection(selectedProperty)) return byProperty;
        List<Keyframe> list = track.getKeyframes(selectedProperty);
        if (list.contains(selectedKeyframe)) {
            byProperty.put(selectedProperty, List.of(selectedKeyframe));
        }
        return byProperty;
    }

    private List<ClipboardEntry> collectClipboardEntries() {
        List<ClipboardEntry> entries = new ArrayList<>();
        if (selectionModel.hasSelection()) {
            for (KeyframeSelectionModel.KeyframeRef ref : selectionModel.getSelectedOrdered()) {
                if (ref == null || ref.keyframe() == null || ref.property() == null) continue;
                String sourceName = ref.entityName();
                if (sourceName == null || sourceName.isBlank()) continue;
                entries.add(new ClipboardEntry(
                    sourceName,
                    isClipboardGroupSource(sourceName),
                    ref.property(),
                    ref.keyframe(),
                    0.0));
            }
            return entries;
        }

        EntityTrack track = selectedTrack(false);
        if (track == null) return entries;
        String sourceName = currentStorageSelectionName();
        if (sourceName == null || sourceName.isBlank()) sourceName = track.getEntityName();
        boolean sourceGroup = selectedGroup;
        Map<PropertyType, List<Keyframe>> selection = selectedKeyframesByProperty(track);
        for (Map.Entry<PropertyType, List<Keyframe>> entry : selection.entrySet()) {
            PropertyType property = entry.getKey();
            for (Keyframe keyframe : entry.getValue()) {
                entries.add(new ClipboardEntry(sourceName, sourceGroup, property, keyframe, 0.0));
            }
        }
        entries.sort(Comparator.comparingDouble((ClipboardEntry e) -> e.keyframe().getTimeMs())
            .thenComparing((ClipboardEntry e) -> e.sourceName(), Comparator.nullsLast(String::compareTo))
            .thenComparingInt(e -> e.property().ordinal()));
        return entries;
    }

    private boolean clipboardHasSingleSourceTarget() {
        String sourceName = null;
        Boolean sourceGroup = null;
        for (ClipboardEntry entry : copiedKeyframes) {
            if (entry == null) continue;
            if (sourceName == null) {
                sourceName = entry.sourceName();
                sourceGroup = entry.group();
                continue;
            }
            if (!Objects.equals(sourceName, entry.sourceName()) || !Objects.equals(sourceGroup, entry.group())) {
                return false;
            }
        }
        return sourceName != null;
    }

    private PasteTarget resolvePasteTarget(
        ClipboardEntry entry,
        EntityTrack selectedTargetTrack,
        boolean retargetSingleSource
    ) {
        if (entry == null) return null;
        if (retargetSingleSource && selectedTargetTrack != null) {
            return new PasteTarget(selectedTargetTrack, selectedEntity, selectedGroup);
        }
        String sourceName = entry.sourceName();
        if (sourceName == null || sourceName.isBlank()) return null;
        if (entry.group()) {
            EntityGroup group = project.getGroup(sourceName);
            return group != null ? new PasteTarget(group.getGroupTrack(), sourceName, true) : null;
        }
        if (isRuntimeCameraTarget(sourceName)) {
            EntityTrack track = rows.runtimeCameraTrack(true);
            return track != null ? new PasteTarget(track, RUNTIME_CAMERA_TARGET, false) : null;
        }
        EntityTrack track = project.getTrack(sourceName);
        return track != null ? new PasteTarget(track, sourceName, false) : null;
    }

    private boolean isPropertySupportedForTarget(PropertyType property, String targetName, boolean group) {
        if (property == null) return false;
        if (isRuntimeCameraTarget(targetName)) return property.isCameraProperty();
        return !group || isGroupProperty(property);
    }

    private boolean isClipboardGroupSource(String sourceName) {
        if (sourceName == null || sourceName.isBlank()) return false;
        if (project.getGroup(sourceName) == null) return false;
        if (project.getTrack(sourceName) == null) return true;
        return selectedGroup && Objects.equals(selectedEntity, sourceName);
    }

    public void clearKeyframeSelection() {
        selectionModel.clearSelection();
        selectedKeyframe = null;
        dragEdit = null;
        if (onKeyframeSelected != null) onKeyframeSelected.accept(null);
    }

    private void revealSelectedLane() {
        for (TimelineRow row : visibleRows()) {
            if (!Objects.equals(row.selectionName(), selectedEntity) || row.property() != selectedProperty) continue;
            if (row.y() < HEADER_HEIGHT) scale.setScrollY(scale.scrollY() + row.y() - HEADER_HEIGHT);
            else scale.setScrollY(scale.scrollY() + Math.max(0, row.y() + row.height() - canvas.getHeight()));
            refresh();
            break;
        }
    }

    private void selectPrimaryKeyframe(TimelineRow row, Keyframe keyframe) {
        selectionModel.clearSelection();
        KeyframeSelectionModel.KeyframeRef primary =
            KeyframeSelectionModel.ref(row.storageName(), row.property(), keyframe);
        selectionModel.select(primary);
        PropertyType paired = pairedProperty(row.property());
        if (paired != null) {
            Keyframe linked = row.track() != null ? row.track().findKeyframeAt(paired, keyframe.getTimeMs()) : null;
            if (linked != null) {
                selectionModel.select(KeyframeSelectionModel.ref(row.storageName(), paired, linked));
            }
        }
        selectedKeyframe = keyframe;
    }

    private void applyMarqueeSelection(boolean additive) {
        double x1 = Math.min(marqueeStartX, marqueeEndX);
        double x2 = Math.max(marqueeStartX, marqueeEndX);
        double y1 = Math.min(marqueeStartY, marqueeEndY);
        double y2 = Math.max(marqueeStartY, marqueeEndY);
        if (x2 - x1 < 2 || y2 - y1 < 2) return;

        List<KeyframeSelectionModel.KeyframeRef> hits = new ArrayList<>();
        for (TimelineRow row : visibleRows()) {
            if (row.property() == null) continue;
            if (row.track() == null) continue;
            // Marquee includes any track row whose band overlaps the marquee Y-range,
            // not just rows whose center is fully inside.
            if (row.y() + row.height() < y1 || row.y() > y2) continue;
            for (Keyframe keyframe : row.track().getKeyframes(row.property())) {
                double kx = scale.xOf(keyframe.getTimeMs());
                if (kx >= x1 && kx <= x2) {
                    hits.add(KeyframeSelectionModel.ref(row.storageName(), row.property(), keyframe));
                }
            }
        }
        if (!additive) selectionModel.clearSelection();
        for (KeyframeSelectionModel.KeyframeRef hit : hits) {
            selectionModel.select(hit);
        }
        selectedKeyframe = selectionModel.getSelectedOrdered().stream()
            .reduce((first, second) -> second)
            .map(KeyframeSelectionModel.KeyframeRef::keyframe)
            .orElse(null);
    }

    private void notifyKeyframeSelectionChanged() {
        if (onKeyframeSelected != null) onKeyframeSelected.accept(selectedKeyframe);
    }

    private boolean isSelected(String entityName, PropertyType property, Keyframe keyframe) {
        return selectionModel.isSelected(KeyframeSelectionModel.ref(entityName, property, keyframe));
    }

    private EntityTrack selectedTrack(boolean createForEntity) {
        if (selectedEntity == null || selectedEntity.isBlank()) return null;
        if (isRuntimeCameraTarget(selectedEntity)) {
            return rows.runtimeCameraTrack(createForEntity);
        }
        if (selectedGroup) {
            EntityGroup group = project.getGroup(selectedEntity);
            return group != null ? group.getGroupTrack() : null;
        }
        return createForEntity ? project.getOrCreateTrack(selectedEntity) : project.getTrack(selectedEntity);
    }

    private EntityTrack resolveTrackForRef(KeyframeSelectionModel.KeyframeRef ref) {
        if (ref == null || ref.entityName() == null || ref.entityName().isBlank()) return null;
        if (isRuntimeCameraTarget(ref.entityName())) {
            return rows.runtimeCameraTrack(false);
        }
        // Check if it's a group
        EntityGroup group = project.getGroup(ref.entityName());
        if (group != null) return group.getGroupTrack();
        // Otherwise treat as entity
        return project.getTrack(ref.entityName());
    }

    private EntityTrack selectedGroupTrack() {
        if (!selectedGroup || selectedEntity == null || selectedEntity.isBlank()) return null;
        EntityGroup group = project.getGroup(selectedEntity);
        return group != null ? group.getGroupTrack() : null;
    }

    private static boolean isGroupProperty(PropertyType property) {
        return AnimationProject.isGroupProperty(property);
    }

    private static PropertyType pairedProperty(PropertyType property) {
        if (property == PropertyType.X) return PropertyType.Y;
        if (property == PropertyType.Y) return PropertyType.X;
        if (property == PropertyType.CAMERA_X) return PropertyType.CAMERA_Y;
        if (property == PropertyType.CAMERA_Y) return PropertyType.CAMERA_X;
        if (property == PropertyType.SCALE_X) return PropertyType.SCALE_Y;
        if (property == PropertyType.SCALE_Y) return PropertyType.SCALE_X;
        return null;
    }

    private PropertyType resolveSelectionProperty(TimelineRow row) {
        if (row == null) return defaultPropertyForSelection();
        if (row.property() != null) return row.property();
        if (row.runtimeCamera()) {
            return selectedProperty != null && selectedProperty.isCameraProperty()
                ? selectedProperty
                : PropertyType.CAMERA_X;
        }
        if (row.group()) {
            return selectedProperty != null && isGroupProperty(selectedProperty)
                ? selectedProperty
                : PropertyType.X;
        }
        if (selectedProperty != null) {
            if (selectedProperty.isEntityProperty()) {
                return selectedProperty;
            }
            EntityTrack track = row.track();
            if (track != null && track.hasKeyframes(selectedProperty)) {
                return selectedProperty;
            }
        }
        return PropertyType.X;
    }

    private PropertyType defaultPropertyForSelection() {
        if (isRuntimeCameraSelected()) return PropertyType.CAMERA_X;
        return PropertyType.X;
    }

    private boolean isPropertySupportedForSelection(PropertyType property) {
        if (property == null) return true;
        if (isRuntimeCameraSelected()) return property.isCameraProperty();
        return !selectedGroup || isGroupProperty(property);
    }

    private PropertyType[] editablePropertiesForSelection() {
        if (isRuntimeCameraSelected()) return TimelineRows.editableProperties(true, false);
        if (!selectedGroup) return PropertyType.values();
        return TimelineRows.editableProperties(false, true);
    }

    private String currentStorageSelectionName() {
        EntityTrack track = selectedTrack(false);
        if (track != null && track.getEntityName() != null && !track.getEntityName().isBlank()) {
            return track.getEntityName();
        }
        return selectedEntity;
    }

    static boolean isRuntimeCameraTarget(String name) {
        return RUNTIME_CAMERA_TARGET.equals(name);
    }

    private double snapTime(double timeMs) {
        if (!snapEnabled || snapStepMs <= 0) return timeMs;
        return Math.round(timeMs / snapStepMs) * snapStepMs;
    }

    private double clampToTimeline(double timeMs) {
        return Math.max(0.0, Math.min(project.getTotalDurationMs(), timeMs));
    }

    private double clampOrExpandTimeline(double timeMs) {
        timeMs = Math.max(0.0, timeMs);
        if (timeMs > project.getTotalDurationMs()) {
            double padded = Math.ceil(timeMs / 500.0) * 500.0;
            project.setTotalDurationMs(Math.max(padded, timeMs + 500));
        }
        return timeMs;
    }

    private boolean jumpPlayheadToAdjacentKeyframe(boolean forward) {
        List<Double> times = navigationTimes();
        if (times.isEmpty()) return false;
        double playhead = project.getPlayheadMs();
        double epsilon = 0.001;
        Double target = null;
        if (forward) {
            for (double time : times) {
                if (time > playhead + epsilon) {
                    target = time;
                    break;
                }
            }
        } else {
            for (int i = times.size() - 1; i >= 0; i--) {
                double time = times.get(i);
                if (time < playhead - epsilon) {
                    target = time;
                    break;
                }
            }
        }
        if (target == null) return false;
        navigateTo(target);
        return true;
    }

    void navigateTo(double target) {
        project.setPlayheadMs(target);
        double time = project.getPlayheadMs();
        ensureTimeVisible(time);
        if (onPlayheadChanged != null) onPlayheadChanged.accept(time);
        render();
    }

    private List<Double> navigationTimes() {
        List<Double> times = new ArrayList<>();
        if (selectionModel.hasSelection()) {
            for (KeyframeSelectionModel.KeyframeRef ref : selectionModel.getSelectedOrdered()) {
                if (ref != null && ref.keyframe() != null) {
                    times.add(ref.keyframe().getTimeMs());
                }
            }
            return normalizeNavigationTimes(times);
        }

        EntityTrack track = selectedTrack(false);
        if (track != null) {
            if (selectedProperty != null && isPropertySupportedForSelection(selectedProperty)) {
                for (Keyframe keyframe : track.getKeyframes(selectedProperty)) {
                    times.add(keyframe.getTimeMs());
                }
            }
            if (times.isEmpty()) {
                for (PropertyType property : editablePropertiesForSelection()) {
                    if (!isPropertySupportedForSelection(property)) continue;
                    for (Keyframe keyframe : track.getKeyframes(property)) {
                        times.add(keyframe.getTimeMs());
                    }
                }
            }
            if (!times.isEmpty()) {
                return normalizeNavigationTimes(times);
            }
        }

        for (EntityTrack projectTrack : project.getTracks()) {
            for (PropertyType property : PropertyType.values()) {
                for (Keyframe keyframe : projectTrack.getKeyframes(property)) {
                    times.add(keyframe.getTimeMs());
                }
            }
        }
        return normalizeNavigationTimes(times);
    }

    private void ensureTimeVisible(double timeMs) {
        double visibleWidth = Math.max(80.0, canvas.getWidth() - LABEL_WIDTH - 20.0);
        double visibleSpanMs = Math.max(40.0, visibleWidth / scale.pixelsPerMs());
        double leftTime = scale.scrollX() / scale.pixelsPerMs();
        double rightTime = leftTime + visibleSpanMs;
        double paddingMs = Math.max(40.0, visibleSpanMs * 0.12);
        if (timeMs < leftTime + paddingMs) {
            scale.setScrollX((timeMs - paddingMs) * scale.pixelsPerMs());
        } else if (timeMs > rightTime - paddingMs) {
            scale.setScrollX((timeMs - visibleSpanMs + paddingMs) * scale.pixelsPerMs());
        }
    }

    static List<Double> normalizeNavigationTimes(List<Double> rawTimes) {
        if (rawTimes == null || rawTimes.isEmpty()) return List.of();
        List<Double> normalized = new ArrayList<>();
        for (Double value : rawTimes) {
            if (value == null || !Double.isFinite(value)) continue;
            normalized.add(value);
        }
        if (normalized.isEmpty()) return List.of();
        Collections.sort(normalized);
        List<Double> unique = new ArrayList<>();
        for (double value : normalized) {
            if (unique.isEmpty() || Math.abs(unique.get(unique.size() - 1) - value) > 0.001) {
                unique.add(value);
            }
        }
        return List.copyOf(unique);
    }

    static double[] computeFocusWindow(double minTimeMs, double maxTimeMs, double durationMs) {
        double min = Math.min(minTimeMs, maxTimeMs);
        double max = Math.max(minTimeMs, maxTimeMs);
        double duration = Math.max(100.0, durationMs);
        if (!Double.isFinite(min) || !Double.isFinite(max)) {
            return new double[]{0.0, duration};
        }
        double span = Math.max(0.0, max - min);
        double padding = Math.max(80.0, span * 0.18);
        double start = Math.max(0.0, min - padding);
        double end = Math.min(duration, max + padding);
        if (end - start < 100.0) {
            double center = (min + max) * 0.5;
            start = Math.max(0.0, center - 50.0);
            end = Math.min(duration, start + 100.0);
            start = Math.max(0.0, end - 100.0);
        }
        return new double[]{start, end};
    }

    private void notifyEdited() {
        if (onEdited != null) onEdited.run();
    }

    private void notifyTargetSelectionChanged() {
        if (onTargetSelectionChanged != null) {
            onTargetSelectionChanged.accept(selectedEntity, selectedGroup);
        }
    }

    // ---------------------------------------------------------------------
    // Auto-scroll while dragging keyframes near the canvas horizontal edges
    // ---------------------------------------------------------------------

    private void ensureDragAutoScrollRunning() {
        if (dragAutoScrollTimer != null) return;
        dragAutoScrollTimer = new AnimationTimer() {
            @Override public void handle(long now) {
                if (!draggingKeyframe && !draggingExpressionCue) {
                    stopDragAutoScroll();
                    return;
                }
                double width = canvas.getWidth();
                double leftEdge = LABEL_WIDTH + AUTO_SCROLL_EDGE_PX;
                double rightEdge = width - AUTO_SCROLL_EDGE_PX;
                double speed = 0.0;
                if (lastDragMouseX < leftEdge) {
                    double t = Math.max(0.0, Math.min(1.0, (leftEdge - lastDragMouseX) / AUTO_SCROLL_EDGE_PX));
                    speed = -AUTO_SCROLL_MAX_SPEED_PX * t;
                } else if (lastDragMouseX > rightEdge) {
                    double t = Math.max(0.0, Math.min(1.0, (lastDragMouseX - rightEdge) / AUTO_SCROLL_EDGE_PX));
                    speed = AUTO_SCROLL_MAX_SPEED_PX * t;
                }
                if (Math.abs(speed) < 0.5) return;
                double prevScroll = scale.scrollX();
                scale.setScrollX(scale.scrollX() + speed);
                clampScrollOffsets();
                double effectiveDelta = scale.scrollX() - prevScroll;
                if (Math.abs(effectiveDelta) < 0.001) return;
                // Apply equivalent time delta to dragged keyframes so they keep up with view
                double timeDelta = effectiveDelta / scale.pixelsPerMs();
                if (draggingExpressionCue && selectedExpressionCue != null) {
                    expressionDragScrollOffsetMs += timeDelta;
                    double pointerDelta = (lastDragMouseX - dragAnchorX) / scale.pixelsPerMs();
                    double next = clampOrExpandTimeline(snapTime(
                        expressionDragStartTimeMs + expressionDragScrollOffsetMs + pointerDelta));
                    selectedExpressionCue.setTimeMs(next);
                } else if (dragEdit != null) {
                    dragScrollMs += timeDelta;
                    dragKeys((lastDragMouseX - dragAnchorX) / scale.pixelsPerMs() + dragScrollMs);
                }
                render();
            }
        };
        dragAutoScrollTimer.start();
    }

    private void stopDragAutoScroll() {
        if (dragAutoScrollTimer != null) {
            dragAutoScrollTimer.stop();
            dragAutoScrollTimer = null;
        }
    }

    // ---------------------------------------------------------------------
    // Right-click context menu
    // ---------------------------------------------------------------------

    private void dismissContextMenu() {
        if (activeContextMenu != null && activeContextMenu.isShowing()) {
            activeContextMenu.hide();
        }
        activeContextMenu = null;
    }

    private void handleContextMenuRequested(ContextMenuEvent e) {
        double x = e.getX();
        double y = e.getY();
        dismissContextMenu();

        ContextMenu menu;
        ExpressionCueHit expressionHit = findExpressionCueAt(x, y);
        KeyframeHit hit = findKeyframeAt(x, y);
        if (expressionHit != null) {
            selectExpressionRow(expressionHit.row());
            selectedExpressionCue = expressionHit.cue();
            render();
            menu = buildExpressionRowContextMenu(expressionHit.row(), x, expressionHit.cue());
        } else if (hit != null) {
            ensureKeyframeIsSelected(hit);
            menu = buildKeyframeContextMenu(hit);
        } else {
            TimelineRow row = findRowAt(y);
            if (row != null && row.expression()) {
                selectExpressionRow(row);
                render();
                menu = buildExpressionRowContextMenu(row, x, null);
            } else if (row != null && row.property() != null) {
                selectedEntity = row.selectionName();
                selectedGroup = row.group();
                selectedProperty = row.property();
                notifyTargetSelectionChanged();
                render();
                menu = buildRowContextMenu(row, x);
            } else {
                menu = buildEmptyContextMenu(x);
            }
        }

        if (menu == null) return;
        activeContextMenu = menu;
        menu.show(canvas, e.getScreenX(), e.getScreenY());
        e.consume();
    }

    private void ensureKeyframeIsSelected(KeyframeHit hit) {
        KeyframeSelectionModel.KeyframeRef ref =
            KeyframeSelectionModel.ref(hit.row().storageName(), hit.row().property(), hit.keyframe());
        if (!selectionModel.isSelected(ref)) {
            selectionModel.clearSelection();
            selectionModel.select(ref);
        }
        selectedEntity = hit.row().selectionName();
        selectedGroup = hit.row().group();
        selectedProperty = hit.row().property();
        selectedKeyframe = hit.keyframe();
        notifyTargetSelectionChanged();
        notifyKeyframeSelectionChanged();
        render();
    }

    private ContextMenu buildKeyframeContextMenu(KeyframeHit hit) {
        ContextMenu menu = new ContextMenu();
        int count = Math.max(1, selectionModel.getSelectionCount());
        Keyframe primary = hit.keyframe();
        PropertyType property = hit.row().property();

        MenuItem miHeader = new MenuItem(count > 1
            ? count + " keyframes selected"
            : property.getDisplayName() + " @ " + TimelineHover.formatTime(primary.getTimeMs()));
        miHeader.setDisable(true);
        menu.getItems().add(miHeader);
        menu.getItems().add(new SeparatorMenuItem());

        MenuItem miEditCurve = new MenuItem("Edit Easing Curve...");
        miEditCurve.setOnAction(ev -> openEasingCurveEditor());
        menu.getItems().add(miEditCurve);
        menu.getItems().add(new SeparatorMenuItem());

        MenuItem miCopy = new MenuItem("Copy");
        miCopy.setOnAction(ev -> { copySelectedKeyframes(); });
        MenuItem miCut = new MenuItem("Cut");
        miCut.setOnAction(ev -> { copySelectedKeyframes(); deleteSelectedKeyframe(); });
        MenuItem miDuplicate = new MenuItem("Duplicate (+snap step)");
        miDuplicate.setOnAction(ev -> { duplicateSelectedKeyframes(snapStepMs); notifyEdited(); });
        MenuItem miCopyEasing = new MenuItem("Copy Easing");
        miCopyEasing.setOnAction(ev -> {
            easingClipboard = primary.getEasingSpec();
            interpolationClipboard = primary.getInterpolation();
        });
        MenuItem miPasteEasing = new MenuItem("Paste Easing");
        miPasteEasing.setDisable(easingClipboard == null);
        miPasteEasing.setOnAction(ev -> {
            applyEasingToSelectionOrPrimary(easingClipboard, interpolationClipboard);
        });
        MenuItem miDelete = new MenuItem("Delete");
        miDelete.setOnAction(ev -> deleteSelectedKeyframe());

        menu.getItems().addAll(miCopy, miCut, miDuplicate,
            new SeparatorMenuItem(),
            miCopyEasing, miPasteEasing,
            new SeparatorMenuItem());

        Menu easingPresets = new Menu("Set Easing");
        easingPresets.getItems().addAll(easingChoices());
        Menu interpMenu = new Menu("Interpolation");
        for (Easing.Interpolation interp : Easing.Interpolation.values()) {
            MenuItem mi = new MenuItem(interp.name());
            mi.setOnAction(ev -> applyInterpolationToSelectionOrPrimary(interp));
            interpMenu.getItems().add(mi);
        }
        menu.getItems().addAll(easingPresets, interpMenu, new SeparatorMenuItem());

        Menu timingMenu = new Menu("Timing");
        timingMenu.getItems().addAll(timingItems.items());
        MenuItem miPlayheadToHere = new MenuItem("Playhead to This Keyframe");
        miPlayheadToHere.setOnAction(ev -> {
            project.setPlayheadMs(primary.getTimeMs());
            if (onPlayheadChanged != null) onPlayheadChanged.accept(primary.getTimeMs());
            render();
        });
        MenuItem miSelectColumn = new MenuItem("Select Column at Time");
        miSelectColumn.setOnAction(ev -> selectKeyframesAtTime(primary.getTimeMs(), 0.5));
        MenuItem miSelectTrack = new MenuItem("Select All on Track");
        miSelectTrack.setOnAction(ev -> selectAllKeyframesOnTrack(hit.row()));
        Menu motionMenu = new Menu("Motion");
        motionMenu.getItems().setAll(motionItems.items());
        if (selectionLocked()) {
            for (var item : List.of(miCut, miEditCurve, miDuplicate, miPasteEasing, miDelete, easingPresets, interpMenu, timingMenu)) {
                item.setDisable(true);
            }
        }
        menu.getItems().addAll(timingMenu, motionMenu, miPlayheadToHere, miSelectColumn, miSelectTrack,
            new SeparatorMenuItem(), miDelete);
        return menu;
    }

    private ContextMenu buildExpressionRowContextMenu(TimelineRow row, double mouseX, EditorEventCue cue) {
        ContextMenu menu = new ContextMenu();
        double rowTime = clampToTimeline(snapTime(scale.timeAt(mouseX)));
        MenuItem header = new MenuItem(row.selectionName() + "  /  Expression");
        header.setDisable(true);
        menu.getItems().addAll(header, new SeparatorMenuItem());

        if (cue != null) {
            MenuItem edit = new MenuItem("Edit Expression Keyframe...");
            edit.setOnAction(ev -> {
                if (onEventCueSelected != null) onEventCueSelected.accept(cue);
            });
            MenuItem playhead = new MenuItem("Playhead to This Keyframe");
            playhead.setOnAction(ev -> {
                project.setPlayheadMs(cue.getTimeMs());
                if (onPlayheadChanged != null) onPlayheadChanged.accept(cue.getTimeMs());
                render();
            });
            MenuItem duplicate = new MenuItem("Duplicate (+snap step)");
            duplicate.setOnAction(ev -> {
                selectedExpressionCue = cue;
                duplicateSelectedExpressionCue();
            });
            MenuItem delete = new MenuItem("Delete Expression Keyframe");
            delete.setOnAction(ev -> {
                selectedExpressionCue = cue;
                deleteSelectedKeyframe();
            });
            menu.getItems().addAll(edit, playhead, duplicate, delete, new SeparatorMenuItem());
        }

        MenuItem addHere = new MenuItem(String.format(
            Locale.ROOT, "Add Expression Here (%s)", TimelineHover.formatTime(rowTime)));
        addHere.setOnAction(ev -> requestExpressionKeyframe(row.selectionName(), rowTime));
        MenuItem addPlayhead = new MenuItem("Add Expression at Playhead");
        addPlayhead.setOnAction(ev -> requestExpressionKeyframe(
            row.selectionName(), project.getPlayheadMs()));
        menu.getItems().addAll(addHere, addPlayhead);
        return menu;
    }

    private MenuItem easingMenuItem(String label, Easing.Type type) {
        MenuItem mi = new MenuItem(label);
        mi.setOnAction(ev -> applyEasingToSelectionOrPrimary(EasingSpec.of(type), null));
        return mi;
    }

    private ContextMenu buildRowContextMenu(TimelineRow row, double mouseX) {
        ContextMenu menu = new ContextMenu();
        double rowTime = clampToTimeline(scale.timeAt(mouseX));
        MenuItem header = new MenuItem(row.displayLabel() + (row.property() != null ? "  /  " + row.property().getDisplayName() : ""));
        header.setDisable(true);
        menu.getItems().add(header);
        menu.getItems().add(new SeparatorMenuItem());

        MenuItem miAddHere = new MenuItem(String.format(Locale.ROOT, "Add Keyframe Here (%s)", TimelineHover.formatTime(rowTime)));
        miAddHere.setOnAction(ev -> addKeyframeAtTime(rowTime));
        MenuItem miAddPlayhead = new MenuItem("Add Keyframe at Playhead");
        miAddPlayhead.setOnAction(ev -> addKeyframeAtPlayhead());
        MenuItem miPaste = new MenuItem("Paste at Playhead");
        miPaste.setDisable(copiedKeyframes.isEmpty());
        miPaste.setOnAction(ev -> pasteCopiedKeyframesAtPlayhead());
        MenuItem miSelectAll = new MenuItem("Select All on Track");
        miSelectAll.setOnAction(ev -> selectAllKeyframesOnTrack(row));
        MenuItem miClearTrack = new MenuItem("Clear All on Track");
        miClearTrack.setOnAction(ev -> clearAllKeyframesOnTrack(row));
        menu.getItems().addAll(miAddHere, miAddPlayhead, miPaste, new SeparatorMenuItem(), miSelectAll, miClearTrack);
        return menu;
    }

    private ContextMenu buildEmptyContextMenu(double mouseX) {
        ContextMenu menu = new ContextMenu();
        MenuItem miPaste = new MenuItem("Paste at Playhead");
        miPaste.setDisable(copiedKeyframes.isEmpty());
        miPaste.setOnAction(ev -> pasteCopiedKeyframesAtPlayhead());
        MenuItem miAddDialogueCue = new MenuItem("Add Dialogue Cue at Playhead...");
        miAddDialogueCue.setOnAction(ev -> promptAddDialogueCueAtPlayhead());
        MenuItem miZoomFit = new MenuItem("Zoom to Fit");
        miZoomFit.setOnAction(ev -> zoomToFit());
        MenuItem miZoomSel = new MenuItem("Zoom to Selection");
        miZoomSel.setOnAction(ev -> zoomToSelection());
        menu.getItems().addAll(miPaste, miAddDialogueCue, new SeparatorMenuItem(), miZoomFit, miZoomSel);
        return menu;
    }

    private void promptAddDialogueCueAtPlayhead() {
        Dialog<Pair<String, String>> dialog = new Dialog<>();
        dialog.setTitle("Add Dialogue Cue");
        dialog.setHeaderText("Add dialogue cue at " + TimelineHover.formatTime(project.getPlayheadMs()));
        Window owner = canvas.getScene() != null ? canvas.getScene().getWindow() : null;
        if (owner != null) dialog.initOwner(owner);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        TextField speakerField = new TextField();
        speakerField.setPromptText("Speaker");
        TextField textField = new TextField();
        textField.setPromptText("Text preview (optional)");

        GridPane grid = new GridPane();
        grid.setHgap(8);
        grid.setVgap(8);
        grid.addRow(0, new Label("Speaker:"), speakerField);
        grid.addRow(1, new Label("Text:"), textField);
        dialog.getDialogPane().setContent(grid);

        dialog.setResultConverter(button -> button == ButtonType.OK
            ? new Pair<>(speakerField.getText(), textField.getText())
            : null);

        dialog.showAndWait().ifPresent(result -> addDialogueCueAtPlayhead(result.getKey(), result.getValue()));
    }

    private void addDialogueCueAtPlayhead(String speaker, String text) {
        double timeMs = project.getPlayheadMs();
        String speakerTrimmed = speaker != null ? speaker.trim() : "";
        String textTrimmed = text != null ? text.trim() : "";
        Map<String, String> payload = new LinkedHashMap<>();
        payload.put("speaker", speakerTrimmed);
        payload.put("text", textTrimmed);
        EditorEventCue cue = new EditorEventCue(timeMs, "dialogue_marker", payload);
        if (commandStack != null) {
            commandStack.execute(new PuppeteerCommand("Add dialogue cue",
                () -> project.addEditorEventCue(cue),
                () -> project.removeEditorEventCue(cue)
            ));
        } else {
            project.addEditorEventCue(cue);
        }
        notifyEdited();
        render();
    }

    // ---------------------------------------------------------------------
    // Public/internal helpers used by context menu and external shortcuts
    // ---------------------------------------------------------------------

    public void openEasingCurveEditor() {
        if (selectionLocked()) return;
        Keyframe primary = selectedKeyframe != null ? selectedKeyframe
            : selectionModel.getSelectedOrdered().stream()
                .map(KeyframeSelectionModel.KeyframeRef::keyframe)
                .filter(Objects::nonNull)
                .findFirst().orElse(null);
        if (primary == null) return;
        String title = (selectedEntity != null ? selectedEntity : "?")
            + " / " + (selectedProperty != null ? selectedProperty.getDisplayName() : "?")
            + "  " + TimelineHover.formatTime(primary.getTimeMs());
        if (easingCurveDialog != null && easingCurveDialog.isShowing()) {
            easingCurveDialog.close();
        }
        Window owner = canvas.getScene() != null ? canvas.getScene().getWindow() : null;
        easingCurveDialog = new EasingCurveDialog(owner, primary.getEasingSpec(),
            primary.getInterpolation(), title,
            (spec, interp) -> applyEasingToSelectionOrPrimary(spec, interp));
        easingCurveDialog.show();
    }

    public void applyEasingToSelectionOrPrimary(EasingSpec spec, Easing.Interpolation interpolation) {
        if (selectionLocked()) return;
        if (spec == null && interpolation == null) return;
        List<Keyframe> targets = collectSelectionTargets();
        if (targets.isEmpty()) return;
        // Recording whole lanes also marks them as changed, which refreshes the motion paths in the preview.
        var edit = watchSelection(false);
        for (Keyframe keyframe : targets) {
            if (spec != null) keyframe.setEasingSpec(spec);
            if (interpolation != null) keyframe.setInterpolation(interpolation);
        }
        finishEdit(edit, "Apply easing");
    }

    public void applyInterpolationToSelectionOrPrimary(Easing.Interpolation interpolation) {
        applyEasingToSelectionOrPrimary(null, interpolation);
    }

    private List<Keyframe> collectSelectionTargets() {
        List<Keyframe> targets = new ArrayList<>();
        if (selectionModel.hasSelection()) {
            for (KeyframeSelectionModel.KeyframeRef ref : selectionModel.getSelectedOrdered()) {
                if (ref != null && ref.keyframe() != null) targets.add(ref.keyframe());
            }
        } else if (selectedKeyframe != null) {
            targets.add(selectedKeyframe);
        }
        return targets;
    }

    public void selectKeyframesAtTime(double timeMs, double toleranceMs) {
        selectionModel.clearSelection();
        for (TimelineRow row : visibleRows()) {
            if (row.property() == null || row.track() == null) continue;
            for (Keyframe kf : row.track().getKeyframes(row.property())) {
                if (Math.abs(kf.getTimeMs() - timeMs) <= toleranceMs) {
                    selectionModel.select(KeyframeSelectionModel.ref(row.storageName(), row.property(), kf));
                }
            }
        }
        selectedKeyframe = selectionModel.getSelectedOrdered().stream()
            .reduce((a, b) -> b)
            .map(KeyframeSelectionModel.KeyframeRef::keyframe)
            .orElse(null);
        notifyKeyframeSelectionChanged();
        render();
    }

    void selectAllKeyframesOnTrack(TimelineRow row) {
        if (row == null || row.track() == null || row.property() == null) return;
        selectionModel.clearSelection();
        String storage = row.storageName();
        for (Keyframe kf : row.track().getKeyframes(row.property())) {
            selectionModel.select(KeyframeSelectionModel.ref(storage, row.property(), kf));
        }
        selectedKeyframe = selectionModel.getSelectedOrdered().stream()
            .reduce((a, b) -> b)
            .map(KeyframeSelectionModel.KeyframeRef::keyframe)
            .orElse(null);
        notifyKeyframeSelectionChanged();
        render();
    }

    void clearAllKeyframesOnTrack(TimelineRow row) {
        if (row == null || row.track() == null || row.property() == null) return;
        List<Keyframe> kfs = new ArrayList<>(row.track().getKeyframes(row.property()));
        if (kfs.isEmpty()) return;
        List<PuppeteerCommand> cmds = new ArrayList<>();
        for (Keyframe kf : kfs) {
            cmds.add(PuppeteerCommand.removeKeyframe(row.track(), row.property(), kf));
        }
        if (commandStack != null) {
            commandStack.execute(PuppeteerCommand.composite("Clear track keyframes", cmds));
        } else {
            for (PuppeteerCommand cmd : cmds) cmd.execute();
        }
        clearKeyframeSelection();
        notifyEdited();
        render();
    }
}
