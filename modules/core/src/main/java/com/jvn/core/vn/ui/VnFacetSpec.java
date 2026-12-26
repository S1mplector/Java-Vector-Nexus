package com.jvn.core.vn.ui;

import com.jvn.core.text.TextValues;
import java.util.List;

/**
 * A composable, reactive JVN UI tree loaded from a {@code .facet} file.
 *
 * <p>Facets deliberately build on the existing overlay lifecycle: they add
 * nested presentation nodes without introducing a second screen stack.</p>
 */
public record VnFacetSpec(String rootId, List<Node> nodes) {
  public VnFacetSpec {
    rootId = TextValues.trimOr(rootId, "root");
    nodes = nodes == null ? List.of() : List.copyOf(nodes);
  }

  /**
   * One element of the tree. Text, value and condition are evaluated anew for each frame.
   *
   * @param id identifier, unique within the facet
   * @param type kind of element
   * @param parent id of the element that contains it
   * @param text text to show
   * @param value path of an image, or fill level of a bar from 0 through 1
   * @param visibleIf condition for showing it; empty for always
   * @param x left edge as a fraction of the parent's width
   * @param y top edge as a fraction of the parent's height
   * @param width width as a fraction of the parent's
   * @param height height as a fraction of the parent's
   * @param source project file shown by a code element
   * @param region region of that file; empty for all of it
   */
  public record Node(
      String id,
      Type type,
      String parent,
      String text,
      String value,
      String visibleIf,
      double x,
      double y,
      double width,
      double height,
      String source,
      String region
  ) {
    public Node(String id, Type type, String parent, String text, String value, String visibleIf,
                double x, double y, double width, double height) {
      this(id, type, parent, text, value, visibleIf, x, y, width, height, "", "");
    }

    public Node {
      id = TextValues.trimOr(id, "node");
      type = type == null ? Type.TEXT : type;
      parent = TextValues.trimOr(parent, "root");
      text = text == null ? "" : text.trim();
      value = value == null ? "" : value.trim();
      visibleIf = visibleIf == null ? "" : visibleIf.trim();
      source = TextValues.trimOr(source, "");
      region = TextValues.trimOr(region, "");
      x = sane(x, 0.0);
      y = sane(y, 0.0);
      width = sane(width, 1.0);
      height = sane(height, 0.1);
    }
  }

  /** The kinds of elements. */
  public enum Type {
    GROUP, TEXT, IMAGE, BAR, CODE;

    /** Reads a type name. Case doesn't matter. Blank and unknown names mean {@code TEXT}. */
    public static Type parse(String raw) {
      if (raw == null || raw.isBlank()) return TEXT;
      try {
        return valueOf(raw.trim().toUpperCase(java.util.Locale.ROOT));
      } catch (IllegalArgumentException ignored) {
        return TEXT;
      }
    }
  }

  private static double sane(double value, double fallback) {
    return Double.isFinite(value) ? value : fallback;
  }
}
