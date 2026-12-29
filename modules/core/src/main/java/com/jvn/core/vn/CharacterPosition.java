package com.jvn.core.vn;

/**
 * Place on the screen where a character stands.
 *
 * <p>There are five predefined positions, from {@link #FAR_LEFT} to {@link #FAR_RIGHT}. Projects declare their
 * own with the {@code @position} directive ({@link #named(String, double, double)}), and scripts can give
 * coordinates directly ({@link #at(double, double)}). Coordinates are fractions of the screen, so a position
 * works at every resolution.
 *
 * <p>Two positions are equal if their names are equal; the coordinates don't count. The story state uses
 * positions as map keys, so one position holds one character. To show several characters or display slots at
 * the same place, {@link #slotted} makes positions that are drawn like another one but have a name of their
 * own.
 *
 * <p>Instances don't change.
 */
public final class CharacterPosition {

  // ── Predefined constants ─────────────────────────────────────────
  public static final CharacterPosition FAR_LEFT  = new CharacterPosition("FAR_LEFT",  0.10, -1.0, false);
  public static final CharacterPosition LEFT      = new CharacterPosition("LEFT",      0.25, -1.0, false);
  public static final CharacterPosition CENTER    = new CharacterPosition("CENTER",    0.50, -1.0, false);
  public static final CharacterPosition RIGHT     = new CharacterPosition("RIGHT",     0.75, -1.0, false);
  public static final CharacterPosition FAR_RIGHT = new CharacterPosition("FAR_RIGHT", 0.90, -1.0, false);

  /** Distance in pixels that a character slides while it appears. */
  private static final double TWEEN_OFFSET = 60.0;

  // ── Fields ───────────────────────────────────────────────────────
  private final String name;
  /** Horizontal center of the character as a fraction of the screen width. */
  private final double xFraction;  // 0-1 centre of character on screen
  /**
   * Vertical position of the character's feet as a fraction of the screen height; negative for the usual
   * baseline.
   */
  private final double yFraction;  // <0 means "use default baseline"
  private final boolean custom;
  /** Position that this one is drawn like, or {@code null} if it stands for itself. */
  private final CharacterPosition basePosition;
  private final String displaySlot;

  /**
   * Creates a position that isn't derived from another one.
   *
   * @param custom whether the author defined it. Only the predefined positions, which use fixed layout rules,
   *     are not custom.
   */
  private CharacterPosition(String name, double xFraction, double yFraction, boolean custom) {
    this(name, xFraction, yFraction, custom, null, null);
  }

  /**
   * Creates a position.
   *
   * @param name name that identifies the position
   * @param xFraction horizontal center as a fraction of the screen width
   * @param yFraction vertical position of the feet as a fraction of the screen height; negative for the
   *     baseline
   * @param custom whether the author defined it
   * @param basePosition position to draw like, or {@code null}
   * @param displaySlot name of the display slot, or {@code null}
   */
  private CharacterPosition(String name,
                            double xFraction,
                            double yFraction,
                            boolean custom,
                            CharacterPosition basePosition,
                            String displaySlot) {
    this.name = name;
    this.xFraction = xFraction;
    this.yFraction = yFraction;
    this.custom = custom;
    this.basePosition = basePosition;
    this.displaySlot = displaySlot;
  }

  /**
   * Creates a position declared with the {@code @position} directive.
   *
   * @param name name used in the script. Positions with the same name are equal, even if their coordinates
   *     differ.
   * @param x horizontal center as a fraction of the screen width
   * @param y vertical position of the feet as a fraction of the screen height; negative for the baseline
   */
  public static CharacterPosition named(String name, double x, double y) {
    return new CharacterPosition(name, x, y, true);
  }

  /**
   * Creates a position declared with the {@code @position} directive, with the feet at the usual baseline.
   *
   * @param name name used in the script
   * @param x horizontal center as a fraction of the screen width
   */
  public static CharacterPosition named(String name, double x) {
    return new CharacterPosition(name, x, -1.0, true);
  }

  /**
   * Creates a position from coordinates written directly in the script. Its name is made from the coordinates,
   * so the same coordinates always give equal positions.
   *
   * @param x horizontal center as a fraction of the screen width
   * @param y vertical position of the feet as a fraction of the screen height; negative for the baseline
   */
  public static CharacterPosition at(double x, double y) {
    String syntheticName = "_at_" + x + "_" + y;
    return new CharacterPosition(syntheticName, x, y, true);
  }

  /**
   * Creates a position from a horizontal coordinate written directly in the script, with the feet at the usual
   * baseline.
   *
   * @param x horizontal center as a fraction of the screen width
   */
  public static CharacterPosition at(double x) {
    return at(x, -1.0);
  }

  /**
   * Creates a separate position that is drawn exactly like {@code base}. Its name contains the slot, so it
   * isn't equal to {@code base} and both can hold a character at the same time. If {@code base} belongs to a
   * slot itself, the position that it was derived from is used.
   *
   * @param base position to draw like; {@code null} means {@link #CENTER}
   * @param displaySlot name of the slot. If it is blank, {@code base} itself is returned.
   */
  public static CharacterPosition slotted(CharacterPosition base, String displaySlot) {
    String slot = displaySlot == null ? "" : displaySlot.trim();
    if (slot.isEmpty()) return base == null ? CENTER : base;
    CharacterPosition resolvedBase = base == null ? CENTER : base.getBasePosition();
    return new CharacterPosition(
        resolvedBase.getName() + "#slot:" + slot,
        resolvedBase.getXFraction(),
        resolvedBase.getYFraction(),
        resolvedBase.isCustom(),
        resolvedBase,
        slot);
  }

  /**
   * Finds a predefined position by its name or a short form such as {@code FL} or {@code centre}. Case doesn't
   * matter.
   *
   * @param token name from a script; may be {@code null}
   * @return the position, or {@code null} if the name stands for none of them
   */
  public static CharacterPosition predefined(String token) {
    if (token == null || token.isBlank()) return null;
    return switch (token.trim().toUpperCase(java.util.Locale.ENGLISH)) {
      case "FAR_LEFT", "FL", "FARLEFT" -> FAR_LEFT;
      case "LEFT", "L"                 -> LEFT;
      case "CENTER", "C", "CENTRE"     -> CENTER;
      case "RIGHT", "R"                -> RIGHT;
      case "FAR_RIGHT", "FR", "FARRIGHT" -> FAR_RIGHT;
      default -> null;
    };
  }

  // ── Accessors ────────────────────────────────────────────────────
  /**
   * Returns the name that identifies the position. Positions made by {@link #at(double, double)} and
   * {@link #slotted} have generated names.
   */
  public String  getName()      { return name; }
  /**
   * Returns the horizontal center as a fraction of the screen width. For the predefined positions this is only
   * approximate, because {@link #computeScreenX} places them by their edges.
   */
  public double  getXFraction() { return xFraction; }
  /**
   * Returns the vertical position of the feet as a fraction of the screen height. Negative means the usual
   * baseline, see {@link #hasCustomY}.
   */
  public double  getYFraction() { return yFraction; }
  /**
   * Returns whether the author defined this position, in contrast to the five predefined ones. A slot position
   * takes this from its base.
   */
  public boolean isCustom()     { return custom; }
  /** Returns whether the position also sets the height on the screen, instead of using the baseline. */
  public boolean hasCustomY()   { return yFraction >= 0.0; }
  /** Returns whether the position belongs to a named slot of a display preset. */
  public boolean isDisplaySlot() { return displaySlot != null && !displaySlot.isBlank(); }
  /** Returns the name of the display slot, or {@code null} if this isn't a slot position. */
  public String  getDisplaySlot() { return displaySlot; }
  /** Returns the position that this one was derived from, or this position itself. */
  public CharacterPosition getBasePosition() { return basePosition == null ? this : basePosition; }

  // ── Rendering helpers ────────────────────────────────────────────

  /**
   * Returns where the left edge of a character's picture is drawn.
   *
   * <p>The left positions keep a fixed distance between the picture's left edge and the left side of the
   * screen, and the right ones do the same on the right, so wide characters stay on the screen. Custom
   * positions and {@link #CENTER} are centered instead.
   *
   * @param width width of the scene in pixels
   * @param spriteWidth width of the drawn picture in pixels
   * @return horizontal position in pixels; can be negative
   */
  public double computeScreenX(double width, double spriteWidth) {
    if (basePosition != null) return basePosition.computeScreenX(width, spriteWidth);
    if (custom) return width * xFraction - spriteWidth / 2.0;
    return switch (name) {
      case "FAR_LEFT"  -> width * 0.05;
      case "LEFT"      -> width * 0.2;
      case "RIGHT"     -> width * 0.8 - spriteWidth;
      case "FAR_RIGHT" -> width * 0.95 - spriteWidth;
      default          -> (width - spriteWidth) / 2.0; // CENTER and fallback
    };
  }

  /**
   * Returns where the top edge of a character's picture is drawn, so that its bottom edge stands on the
   * position's own height or on the baseline.
   *
   * @param height height of the scene in pixels
   * @param spriteHeight height of the drawn picture in pixels
   * @param baselineY usual height of the feet as a fraction of the scene height; used if the position has none
   * @return vertical position in pixels; can be negative
   */
  public double computeScreenY(double height, double spriteHeight, double baselineY) {
    if (basePosition != null) return basePosition.computeScreenY(height, spriteHeight, baselineY);
    double baseline = hasCustomY() ? yFraction : baselineY;
    return height * baseline - spriteHeight;
  }

  /**
   * Returns a number that grows from left to right. It decides the drawing order of characters with the same
   * layer order. Custom positions count in percent of the screen width, from 0 at the left edge, and the
   * predefined ones from -2 to 2.
   */
  public int getOrdinal() {
    if (basePosition != null) return basePosition.getOrdinal();
    if (custom) return (int) (xFraction * 100);
    return switch (name) {
      case "FAR_LEFT"  -> -2;
      case "LEFT"      -> -1;
      case "RIGHT"     ->  1;
      case "FAR_RIGHT" ->  2;
      default          ->  0;
    };
  }

  /**
   * Returns how far beside its place a character starts when it appears, in pixels. It comes from the nearer
   * side: negative on the left half, positive on the right half and 0 in the center.
   */
  public double getEntranceOffsetX() {
    if (basePosition != null) return basePosition.getEntranceOffsetX();
    if (custom) return xFraction < 0.5 ? -TWEEN_OFFSET : (xFraction > 0.5 ? TWEEN_OFFSET : 0.0);
    return switch (name) {
      case "FAR_LEFT", "LEFT"   -> -TWEEN_OFFSET;
      case "FAR_RIGHT", "RIGHT" ->  TWEEN_OFFSET;
      default                   ->  0.0;
    };
  }

  /**
   * Returns the layer order for a character that was given none. It grows from left to right, from -20 at the
   * left edge to 20 at the right edge, so characters on the right are drawn in front.
   */
  public int getDefaultLayerOrder() {
    if (basePosition != null) return basePosition.getDefaultLayerOrder();
    if (custom) return (int) ((xFraction - 0.5) * 40);
    return switch (name) {
      case "FAR_LEFT"  -> -20;
      case "LEFT"      -> -10;
      case "RIGHT"     ->  10;
      case "FAR_RIGHT" ->  20;
      default          ->   0;
    };
  }

  // ── Object identity ──────────────────────────────────────────────

  @Override
  public boolean equals(Object o) {
    if (this == o) return true;
    if (!(o instanceof CharacterPosition cp)) return false;
    return name.equals(cp.name);
  }

  @Override
  public int hashCode() {
    return name.hashCode();
  }

  @Override
  public String toString() {
    if (custom) return name + "(" + xFraction + "," + yFraction + ")";
    return name;
  }
}
