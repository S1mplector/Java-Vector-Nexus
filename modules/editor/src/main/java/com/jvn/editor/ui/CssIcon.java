package com.jvn.editor.ui;

import javafx.scene.CacheHint;
import javafx.geometry.Pos;
import javafx.geometry.Insets;
import javafx.scene.control.Label;
import javafx.scene.effect.DropShadow;
import javafx.scene.effect.InnerShadow;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;

/**
 * Compact watercolor icons. Color arguments on named factories remain for source compatibility.
 * Custom SVG paths supplied by callers still use the original CSS renderer.
 */
public final class CssIcon {
  private CssIcon() {}

  private static Region painted(String key, double size) {
    StackPane icon = prepare(new StackPane(WatercolorIcon.view(key, size)));
    icon.getStyleClass().add("jvn-compact-aero-icon");
    icon.setMinSize(size, size);
    icon.setPrefSize(size, size);
    icon.setMaxSize(size, size);
    return icon;
  }

  public static Region sparkles(String color) { return painted("sparkles", 14); }
  public static Region theater(String color) { return painted("theater", 14); }
  public static Region robot(String color) { return painted("robot", 14); }
  public static Region lightbulb(String color) { return painted("lightbulb", 14); }
  public static Region plus(String color)     { return painted("plus", 14); }
  public static Region plusBold(String color) { return painted("plus-bold", 14); }
  public static Region minus(String color)    { return painted("minus", 14); }
  public static Region arrowUp(String color)  { return painted("arrow-up", 12); }
  public static Region arrowDown(String color){ return painted("arrow-down", 12); }
  public static Region arrowLeft(String color){ return painted("arrow-left", 12); }
  public static Region arrowRight(String color){ return painted("arrow-right", 12); }
  public static Region sort(String color)     { return painted("sort", 14); }
  public static Region folder(String color)   { return folder(color, 14); }
  public static Region folder(String color, double size) { return painted("folder", size); }
  public static Region clearX(String color)   { return painted("clear-x", 13); }
  public static Region undo(String color)     { return painted("undo", 14); }
  public static Region redo(String color)     { return painted("redo", 14); }
  /** Returns the usual icon for reading contents again. It always has the same colors; the given one is ignored. */
  public static Region refresh(String color)  { return RefreshIcon.compact(); }
  public static Region speech(String color)   { return painted("speech", 14); }
  public static Region list(String color)     { return painted("list", 14); }
  public static Region search(String color)   { return painted("search", 14); }
  public static Region grid(String color)     { return painted("grid", 14); }
  public static Region palette(String color)  { return painted("palette", 14); }
  /** Returns the warning triangle of {@link AlertIcon}. */
  public static Region warning(String color)  {
    return AlertIcon.of(color, 16);
  }
  public static Region download(String color)  { return painted("download", 14); }
  public static Region save(String color)      { return painted("save", 14); }
  public static Region expand(String color)    { return painted("expand", 14); }
  public static Region check(String color)     { return painted("check", 14); }
  public static Region error(String color)     { return painted("error", 14); }
  public static Region info(String color)      { return painted("info", 14); }
  public static Region help(String color)      { return painted("help", 14); }
  public static Region questionMark(String color) { return painted("question-mark", 14); }
  public static Region link(String color)      { return painted("link", 14); }
  public static Region home(String color)      { return painted("home", 14); }
  public static Region copy(String color)      { return painted("copy", 14); }
  public static Region play(String color)      { return painted("play", 14); }
  public static Region stop(String color)      { return painted("stop", 12); }
  public static Region wrench(String color)    { return painted("wrench", 14); }
  public static Region runtimePlay()           { return painted("play", 17); }
  public static Region runtimeStop()           { return painted("stop", 15); }
  public static Region runtimeClear()          { return painted("clear-x", 16); }
  public static Region runtimeCopy()           { return painted("copy", 16); }
  public static Region popOut(String color)    { return painted("pop-out", 14); }
  public static Region dock(String color)      { return painted("dock", 14); }
  public static Region rectSelect(String color) { return painted("rect-select", 14); }
  public static Region polygon(String color)    { return painted("polygon", 14); }
  public static Region freehand(String color)   { return painted("freehand", 14); }
  public static Region visibility(String color) { return painted("visibility", 14); }
  public static Region visibilityOff(String color) { return painted("visibility-off", 14); }
  public static Region memory(String color) { return painted("memory", 14); }
  public static Region person(String color) { return painted("person", 14); }
  public static Region landscape(String color) { return painted("landscape", 14); }
  public static Region document(String color) { return painted("document", 14); }
  public static Region edit(String color) { return painted("edit", 14); }
  public static Region delete(String color) { return painted("delete", 14); }
  public static Region timeline(String color) { return painted("timeline", 14); }
  public static Region timelineZoomIn(String color) { return painted("timeline-zoom-in", 17); }
  public static Region timelineZoomOut(String color) { return painted("timeline-zoom-out", 17); }
  public static Region timelineFit(String color) { return painted("timeline-fit", 17); }
  /** Returns a curve with its keyframes. */
  public static Region timelineGraph(String color) {
    Region graph = painted("timeline-graph", 17);
    graph.getStyleClass().add("jvn-timeline-graph-icon");
    return graph;
  }
  public static Region rocket(String color) { return painted("rocket", 14); }
  public static Region branchPlus(String color) { return painted("branch-plus", 15); }
  public static Region movie(String color) { return painted("movie", 14); }
  public static Region label(String color) { return painted("label", 14); }
  public static Region auto(String color) { return painted("auto", 14); }
  public static Region settings(String color) { return painted("settings", 14); }
  /** Convenience: icon at default muted color. */
    public static Region sparkles() { return sparkles("#b0b8c8"); }
  public static Region theater() { return theater("#b0b8c8"); }
  public static Region robot() { return robot("#b0b8c8"); }
  public static Region lightbulb() { return lightbulb("#b0b8c8"); }
  public static Region plus()     { return plus("#b0b8c8"); }
  public static Region plusBold() { return plusBold("#b0b8c8"); }
  public static Region minus()    { return minus("#b0b8c8"); }
  public static Region arrowUp()  { return arrowUp("#b0b8c8"); }
  public static Region arrowDown(){ return arrowDown("#b0b8c8"); }
  public static Region arrowLeft(){ return arrowLeft("#b0b8c8"); }
  public static Region arrowRight(){ return arrowRight("#b0b8c8"); }
  public static Region sort()     { return sort("#b0b8c8"); }
  public static Region folder()   { return folder("#b0b8c8"); }
  public static Region clearX()   { return clearX("#b0b8c8"); }
  public static Region undo()     { return undo("#b0b8c8"); }
  public static Region redo()     { return redo("#b0b8c8"); }
  public static Region refresh()  { return refresh("#b0b8c8"); }
  public static Region speech()   { return speech("#b0b8c8"); }
  public static Region list()     { return list("#b0b8c8"); }
  public static Region search()   { return search("#b0b8c8"); }
  public static Region grid()     { return grid("#b0b8c8"); }
  public static Region palette()  { return palette("#b0b8c8"); }
  public static Region warning()  { return warning("#b0b8c8"); }
  public static Region download() { return download("#b0b8c8"); }
  public static Region save()     { return save("#b0b8c8"); }
  public static Region expand()   { return expand("#b0b8c8"); }
  public static Region check()    { return check("#b0b8c8"); }
  public static Region error()    { return error("#b0b8c8"); }
  public static Region link()     { return link("#b0b8c8"); }
  public static Region home()     { return home("#b0b8c8"); }
  public static Region copy()     { return copy("#b0b8c8"); }
  public static Region play()     { return play("#b0b8c8"); }
  public static Region stop()     { return stop("#b0b8c8"); }
  public static Region popOut()   { return popOut("#b0b8c8"); }
  public static Region dock()     { return dock("#b0b8c8"); }
  public static Region rectSelect(){ return rectSelect("#b0b8c8"); }
  public static Region polygon()  { return polygon("#b0b8c8"); }
  public static Region freehand() { return freehand("#b0b8c8"); }
  public static Region visibility() { return visibility("#b0b8c8"); }
  public static Region visibilityOff() { return visibilityOff("#b0b8c8"); }
  public static Region memory() { return memory("#b0b8c8"); }
  public static Region person() { return person("#b0b8c8"); }
  public static Region landscape() { return landscape("#b0b8c8"); }
  public static Region document() { return document("#b0b8c8"); }
  public static Region edit() { return edit("#b0b8c8"); }
  public static Region delete() { return delete("#b0b8c8"); }
  public static Region timeline() { return timeline("#b0b8c8"); }
  public static Region timelineZoomIn() { return timelineZoomIn("#70c7ef"); }
  public static Region timelineZoomOut() { return timelineZoomOut("#70c7ef"); }
  public static Region timelineFit() { return timelineFit("#90b9d8"); }
  public static Region timelineGraph() { return timelineGraph("#9ca9e8"); }
  public static Region rocket() { return rocket("#b0b8c8"); }
  public static Region branchPlus() { return branchPlus("#b0b8c8"); }
  public static Region movie() { return movie("#b0b8c8"); }
  public static Region label() { return label("#b0b8c8"); }
  public static Region auto() { return auto("#b0b8c8"); }
  public static Region settings() { return settings("#b0b8c8"); }

  /**
   * Creates a heading with an icon before its text.
   *
   * @param icon the icon
   * @param text the text
   * @param style CSS for the text
   */
  public static HBox iconLabel(Region icon, String text, String style) {
    Label label = new Label(text);
    label.setStyle(style);
    HBox box = new HBox(6, icon, label);
    box.setAlignment(Pos.CENTER_LEFT);
    return box;
  }

  // ── Core builder ──

  /**
   * Sets what all icons have in common: they are drawn once and kept as an image, fit exactly on the pixels and
   * don't react to the mouse.
   *
   * @param region the icon, which is changed
   * @return the same icon
   */
  public static <T extends Region> T prepare(T region) {
    if (!region.getStyleClass().contains("jvn-fx-icon")) {
      region.getStyleClass().add("jvn-fx-icon");
    }
    region.setScaleShape(true);
    region.setCenterShape(true);
    region.setCacheShape(true);
    region.setCache(true);
    region.setCacheHint(CacheHint.SPEED);
    region.setSnapToPixel(true);
    region.setPickOnBounds(false);
    region.setMouseTransparent(true);
    return region;
  }

  /**
   * Creates an icon from any path.
   *
   * @param svgPath the path in the form of SVG, without single quotes
   * @param color web color for the supplied path
   * @param size width and height in pixels
   */
  public static Region icon(String svgPath, String color, double size) {
    String enamel = color;
    Region glyph = new Region();
    glyph.getStyleClass().add("jvn-fx-icon-shape");
    glyph.setScaleShape(true);
    glyph.setCenterShape(true);
    glyph.setCacheShape(true);
    glyph.setMinSize(size, size);
    glyph.setMaxSize(size, size);
    glyph.setPrefSize(size, size);
    glyph.setStyle(
        "-fx-shape: '" + svgPath + "';"
        + " -fx-background-color: linear-gradient(to bottom,"
        + " derive(" + enamel + ", 78%) 0%,"
        + " derive(" + enamel + ", 42%) 18%,"
        + " derive(" + enamel + ", 8%) 43%,"
        + " " + enamel + " 58%,"
        + " derive(" + enamel + ", -28%) 82%,"
        + " derive(" + enamel + ", -46%) 100%);"
        + " -fx-min-width: " + size + ";"
        + " -fx-min-height: " + size + ";"
        + " -fx-max-width: " + size + ";"
        + " -fx-max-height: " + size + ";"
    );
    InnerShadow bevel = new InnerShadow(
        Math.max(0.8, size * 0.065), 0, -Math.max(0.4, size * 0.03),
        Color.rgb(255, 255, 255, 0.62));
    DropShadow depth = new DropShadow(
        Math.max(1.2, size * 0.10), 0, Math.max(0.6, size * 0.055),
        Color.rgb(0, 0, 0, 0.78));
    depth.setInput(bevel);
    glyph.setEffect(depth);

    Circle glint = new Circle(Math.max(0.65, size * 0.052), Color.rgb(255, 255, 255, 0.88));
    glint.setMouseTransparent(true);
    glint.setEffect(new DropShadow(Math.max(0.6, size * 0.045), Color.rgb(255, 255, 255, 0.48)));
    StackPane icon = prepare(new StackPane(glyph, glint));
    icon.getStyleClass().add("jvn-compact-aero-icon");
    icon.setMinSize(size, size);
    icon.setMaxSize(size, size);
    icon.setPrefSize(size, size);
    StackPane.setAlignment(glint, Pos.TOP_LEFT);
    StackPane.setMargin(glint, new Insets(size * 0.17, 0, 0, size * 0.18));
    return icon;
  }

  public static Region skipPrevious() { return skipPrevious("#b0b8c8"); }
  public static Region skipPrevious(String color) { return painted("skip-previous", 14); }

  public static Region pause() { return pause("#b0b8c8"); }
  public static Region pause(String color) { return painted("pause", 14); }

  public static Region loop() { return loop("#b0b8c8"); }
  public static Region loop(String color) { return painted("loop", 14); }

  public static Region verticalAlignBottom() { return verticalAlignBottom("#b0b8c8"); }
  public static Region verticalAlignBottom(String color) { return painted("vertical-align-bottom", 14); }

  public static Region verticalAlignTop() { return verticalAlignTop("#b0b8c8"); }
  public static Region verticalAlignTop(String color) { return painted("vertical-align-top", 14); }

  public static Region contentPaste() { return contentPaste("#b0b8c8"); }
  public static Region contentPaste(String color) { return painted("content-paste", 14); }

  public static Region controlPointDuplicate() { return controlPointDuplicate("#b0b8c8"); }
  public static Region controlPointDuplicate(String color) { return painted("control-point-duplicate", 14); }

  public static Region libraryAdd() { return libraryAdd("#b0b8c8"); }
  public static Region libraryAdd(String color) { return painted("library-add", 14); }

  public static Region input() { return input("#b0b8c8"); }
  public static Region input(String color) { return painted("input", 14); }

  public static Region emojiPeople() { return emojiPeople("#b0b8c8"); }
  public static Region emojiPeople(String color) { return painted("emoji-people", 14); }

  public static Region zoomOutMap() { return zoomOutMap("#b0b8c8"); }
  public static Region zoomOutMap(String color) { return painted("zoom-out-map", 14); }

  public static Region myLocation() { return myLocation("#b0b8c8"); }
  public static Region myLocation(String color) { return painted("my-location", 14); }

  public static Region fastRewind() { return fastRewind("#b0b8c8"); }
  public static Region fastRewind(String color) { return painted("fast-rewind", 14); }

  public static Region fastForward() { return fastForward("#b0b8c8"); }
  public static Region fastForward(String color) { return painted("fast-forward", 14); }

  public static Region wrapText() { return wrapText("#b0b8c8"); }
  public static Region wrapText(String color) { return painted("wrap-text", 14); }

  public static Region formatAlignJustify() { return formatAlignJustify("#b0b8c8"); }
  public static Region formatAlignJustify(String color) { return painted("format-align-justify", 14); }

  public static Region swapHoriz() { return swapHoriz("#b0b8c8"); }
  public static Region swapHoriz(String color) { return painted("swap-horiz", 14); }

  public static Region openInFull() { return openInFull("#b0b8c8"); }
  public static Region openInFull(String color) { return painted("open-in-full", 14); }

  public static Region closeFullscreen() { return closeFullscreen("#b0b8c8"); }
  public static Region closeFullscreen(String color) { return painted("close-fullscreen", 14); }

  public static Region folderZip() { return folderZip("#b0b8c8"); }
  public static Region folderZip(String color) { return painted("folder-zip", 14); }

  public static Region grid4x4() { return grid4x4("#b0b8c8"); }
  public static Region grid4x4(String color) { return painted("grid-4x4", 14); }

  public static Region fiberSmartRecord() { return fiberSmartRecord("#b0b8c8"); }
  public static Region fiberSmartRecord(String color) { return painted("fiber-smart-record", 14); }

  public static Region borderAll() { return borderAll("#b0b8c8"); }
  public static Region borderAll(String color) { return painted("border-all", 14); }

  public static Region joinInner() { return joinInner("#b0b8c8"); }
  public static Region joinInner(String color) { return painted("join-inner", 14); }

  public static Region threeSixty() { return threeSixty("#b0b8c8"); }
  public static Region threeSixty(String color) { return painted("three-sixty", 14); }

  public static Region explore() { return explore("#b0b8c8"); }
  public static Region explore(String color) { return painted("explore", 14); }

  public static Region nearMe() { return nearMe("#b0b8c8"); }
  public static Region nearMe(String color) { return painted("near-me", 14); }

}
