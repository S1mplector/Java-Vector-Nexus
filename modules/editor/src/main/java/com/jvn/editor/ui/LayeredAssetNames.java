package com.jvn.editor.ui;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.UnaryOperator;

/** Names, groups and attributes derived from layered character image paths. */
final class LayeredAssetNames {
  static final Map<String, String> GROUP_TOKEN_ALIASES = Map.ofEntries(
      Map.entry("eye", "eyes"),
      Map.entry("eyes", "eyes"),
      Map.entry("mouth", "mouth"),
      Map.entry("lip", "mouth"),
      Map.entry("lips", "mouth"),
      Map.entry("brow", "brow"),
      Map.entry("eyebrow", "brow"),
      Map.entry("eyebrows", "brow"),
      Map.entry("base", "base"),
      Map.entry("body", "body"),
      Map.entry("hair", "hair"),
      Map.entry("face", "face"),
      Map.entry("faces", "face"),
      Map.entry("snoot", "snoot"),
      Map.entry("snoots", "snoot"),
      Map.entry("outfit", "outfit"),
      Map.entry("clothes", "outfit"),
      Map.entry("accessory", "accessory"),
      Map.entry("accessories", "accessory"),
      Map.entry("acc", "accessory"),
      Map.entry("add", "add"),
      Map.entry("addition", "add"),
      Map.entry("additions", "add")
  );

  private LayeredAssetNames() {}

  static String sanitizeId(String raw) {
    if (raw == null) return "";
    String s = raw.trim().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_]+", "_");
    s = s.replaceAll("^_+", "").replaceAll("_+$", "");
    return s;
  }

  static String sanitizeLabel(String raw) {
    if (raw == null) return "";
    String s = raw.trim().replaceAll("[\\s]+", "_");
    s = s.replaceAll("[^a-zA-Z0-9_]+", "_");
    s = s.replaceAll("^_+", "").replaceAll("_+$", "");
    return s;
  }

  static String parentPath(String path) {
    if (path == null || path.isBlank()) return "";
    int slash = path.lastIndexOf('/');
    return slash <= 0 ? "" : path.substring(0, slash);
  }

  static String takeLastPathToken(String path) {
    if (path == null || path.isBlank()) return "";
    int slash = path.lastIndexOf('/');
    return slash < 0 ? path : path.substring(slash + 1);
  }

  static String[] splitTokens(String raw) {
    if (raw == null || raw.isBlank()) return new String[0];
    return raw.split("[\\s._-]+");
  }

  static String normalizeGroupToken(String rawToken) {
    String token = sanitizeId(rawToken);
    if (token.isBlank()) return "";
    return GROUP_TOKEN_ALIASES.getOrDefault(token, "");
  }

  /**
   * Returns the part of a file name after the last word that names the group, such as {@code angry} for
   * {@code mia_eyes_angry} and the group {@code eyes}. Returns that word if it is the last one, and the last word of the
   * name if none names the group.
   *
   * @param groupOfToken returns the group that a word stands for, or blank
   */
  static String labelAfterGroup(String baseName, String group, UnaryOperator<String> groupOfToken) {
    String[] tokens = splitTokens(baseName);
    if (tokens.length == 0) return "";
    String wanted = sanitizeId(group);
    int labelStart = tokens.length - 1;
    for (int i = 0; i < tokens.length; i++) {
      String tokenGroup = groupOfToken.apply(tokens[i]);
      if (!tokenGroup.isBlank() && tokenGroup.equals(wanted)) labelStart = Math.min(i + 1, tokens.length - 1);
    }
    return sanitizeLabel(String.join("_", Arrays.copyOfRange(tokens, labelStart, tokens.length)));
  }

  static String deriveSetIdFromRelative(String relative) {
    String path = relative == null ? "" : relative.replace('\\', '/');
    String parent = parentPath(path);
    if (parent.isBlank()) return "(root)";

    String[] parts = parent.split("/");
    int characterIndex = findPathSegmentIndex(parts, "characters");
    if (characterIndex >= 0 && characterIndex + 1 < parts.length) {
      return String.join("/", Arrays.copyOfRange(parts, 0, characterIndex + 2));
    }
    if (parts.length >= 3 && "assets".equals(parts[0]) && "characters".equals(parts[1])) {
      return "assets/characters/" + parts[2];
    }
    if (parts.length >= 2 && "assets".equals(parts[0])) {
      return "assets/" + parts[1];
    }
    if (parts.length >= 2) {
      return parts[0] + "/" + parts[1];
    }
    return parent;
  }

  static int findPathSegmentIndex(String[] parts, String segment) {
    if (parts == null || segment == null || segment.isBlank()) return -1;
    for (int i = 0; i < parts.length; i++) {
      if (segment.equalsIgnoreCase(parts[i])) return i;
    }
    return -1;
  }

  static Map<String, String> parseAttributeAssignments(String raw) {
    Map<String, String> out = new LinkedHashMap<>();
    if (raw == null || raw.isBlank()) return out;
    String[] tokens = raw.split("[,\\s]+");
    for (String token : tokens) {
      if (token == null) continue;
      String part = token.trim();
      if (part.isEmpty()) continue;
      String[] kv;
      if (part.contains("=")) {
        kv = part.split("=", 2);
      } else if (part.contains(":")) {
        kv = part.split(":", 2);
      } else if (part.contains("_")) {
        kv = part.split("_", 2);
      } else {
        continue;
      }
      if (kv.length != 2) continue;
      String group = sanitizeId(kv[0]);
      String value = sanitizeId(kv[1]);
      if (group.isBlank() || value.isBlank()) continue;
      out.put(group, value);
    }
    return out;
  }

  static Map<String, String> parseAttributeShortforms(String raw) {
    Map<String, String> out = new LinkedHashMap<>();
    if (raw == null || raw.isBlank()) return out;
    String[] lines = raw.split("\\R");
    for (String line : lines) {
      if (line == null) continue;
      String work = line.trim();
      if (work.isBlank() || work.startsWith("#")) continue;
      int eq = work.indexOf('=');
      if (eq <= 0) continue;
      String key = sanitizeId(work.substring(0, eq));
      String value = work.substring(eq + 1).trim();
      if (key.isBlank() || value.isBlank()) continue;
      out.put(key, value);
    }
    return out;
  }
}
