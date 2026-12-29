package com.jvn.core.phone;

import static com.jvn.core.phone.VnPhoneValues.splitPipe;
import static com.jvn.core.phone.VnPhoneValues.parseInt;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.function.Supplier;

import com.jvn.core.text.TextValues;
import com.jvn.core.vn.VnArgTokenizer;
import com.jvn.core.vn.VnScene;
import com.jvn.core.vn.VnState;

/**
 * Shared phone command handler used by runtime and preview.
 */
public final class VnPhoneCommands {
  /** Names of the options that {@link #mutateMessages} knows. */
  private static final Set<String> MESSAGE_OPTIONS = Set.of("time", "timestamp", "at", "unread", "type", "asset", "image",
      "audio", "path", "caption", "duration", "options", "choices", "menu");
  /** Something that can be an option of a message: a name, the separator and the value. */
  private static final Pattern MESSAGE_OPTION = Pattern.compile("[A-Za-z][A-Za-z0-9_-]*([=:])(.+)", Pattern.DOTALL);

  private VnPhoneCommands() {
  }

  /** What the caller should do with the phone screen after a command. */
  public enum Action {
    NONE,
    OPEN_HOME,
    OPEN_CHAT,
    OPEN_CALL,
    CLOSE
  }

  /**
   * The outcome of a command.
   *
   * @param action what to do with the phone screen
   * @param targetId chat or call to open, or {@code null}
   */
  public record Result(Action action, String targetId) {
    /** Returns the result that opens and closes nothing. */
    public static Result none() {
      return new Result(Action.NONE, null);
    }

    /** Returns the result that opens the home screen. */
    public static Result openHome() {
      return new Result(Action.OPEN_HOME, null);
    }

    /** Returns the result that opens a conversation. */
    public static Result openChat(String chatId) {
      return new Result(Action.OPEN_CHAT, VnPhoneData.normalizeId(chatId));
    }

    /** Returns the result that opens a call. */
    public static Result openCall(String callId) {
      return new Result(Action.OPEN_CALL, VnPhoneData.normalizeId(callId));
    }

    /** Returns the result that closes the phone. */
    public static Result close() {
      return new Result(Action.CLOSE, null);
    }
  }

  /**
   * Runs a {@code phone} command from a script. Changes to the phone's data are made here; opening and
   * closing the screen is left to the caller. A mistake in the command shows a message to the player and
   * gives {@link Action#NONE}.
   *
   * @param payload the command with its arguments
   * @param scene the running story; without one, nothing happens
   * @param seedSupplier provides the initial phone data if the story has none yet
   */
  public static Result handle(String payload, VnScene scene, Supplier<VnPhoneData> seedSupplier) {
    if (scene == null || scene.getState() == null) return Result.none();
    VnState state = scene.getState();
    List<String> tokens = VnArgTokenizer.tokenize(payload);
    if (tokens.isEmpty()) {
      state.showHudMessage("phone: missing command", 1200);
      return Result.none();
    }

    String cmd = tokens.get(0).trim().toLowerCase(Locale.ROOT);
    return switch (cmd) {
      case "open", "show" -> handleOpen(tokens, state);
      case "chat" -> handleOpenChat(tokens, state);
      case "call" -> handleCalls(tokens, state, seedSupplier);
      case "close", "hide" -> Result.close();
      case "contact" -> mutateContacts(tokens, state, seedSupplier);
      case "thread" -> mutateThreads(tokens, state, seedSupplier);
      case "app" -> mutateApps(tokens, state, seedSupplier);
      case "message" -> mutateMessages(tokens, state, seedSupplier);
      case "unread" -> mutateUnread(tokens, state, seedSupplier);
      case "clear" -> mutateClear(tokens, state, seedSupplier);
      default -> {
        state.showHudMessage("phone: unknown command '" + cmd + "'", 1400);
        yield Result.none();
      }
    };
  }

  private static Result handleOpen(List<String> tokens, VnState state) {
    if (tokens.size() <= 1) return Result.openHome();
    String second = tokens.get(1).trim().toLowerCase(Locale.ROOT);
    if ("home".equals(second)) return Result.openHome();
    if ("chat".equals(second)) {
      if (tokens.size() < 3) {
        state.showHudMessage("phone open chat: missing chat id", 1400);
        return Result.none();
      }
      return Result.openChat(tokens.get(2));
    }
    if ("call".equals(second)) {
      if (tokens.size() < 3) {
        state.showHudMessage("phone open call: missing call id", 1400);
        return Result.none();
      }
      return Result.openCall(tokens.get(2));
    }
    return Result.openChat(tokens.get(1));
  }

  private static Result handleOpenChat(List<String> tokens, VnState state) {
    if (tokens.size() < 2) {
      state.showHudMessage("phone chat: missing chat id", 1400);
      return Result.none();
    }
    return Result.openChat(tokens.get(1));
  }

  private static Result mutateContacts(List<String> tokens, VnState state, Supplier<VnPhoneData> seedSupplier) {
    if (tokens.size() < 2) {
      state.showHudMessage("phone contact: missing id", 1400);
      return Result.none();
    }
    VnPhoneData data = VnPhoneStateStore.load(state, seedSupplier);
    VnPhoneData.Contact contact = data.getOrCreateContact(tokens.get(1));
    for (KeyValue option : parseOptions(tokens, 2)) {
      switch (option.key()) {
        case "name", "display", "displayname" -> contact.setDisplayName(option.value());
        case "avatar", "icon" -> contact.setAvatarPath(option.value());
        case "color", "accent" -> contact.setColor(option.value());
        case "self", "player" -> contact.setSelf(TextValues.parseBoolean(option.value(), contact.isSelf()));
        default -> state.showHudMessage("phone contact: ignored option '" + option.key() + "'", 900);
      }
    }
    if (contact.getDisplayName() == null || contact.getDisplayName().isBlank()) {
      contact.setDisplayName(contact.getId());
    }
    VnPhoneStateStore.save(state, data);
    return Result.none();
  }

  private static Result mutateThreads(List<String> tokens, VnState state, Supplier<VnPhoneData> seedSupplier) {
    if (tokens.size() < 2) {
      state.showHudMessage("phone thread: missing id", 1400);
      return Result.none();
    }
    VnPhoneData data = VnPhoneStateStore.load(state, seedSupplier);
    VnPhoneData.Chat chat = data.getOrCreateChat(tokens.get(1));
    for (KeyValue option : parseOptions(tokens, 2)) {
      switch (option.key()) {
        case "title", "name" -> chat.setTitle(option.value());
        case "icon", "avatar" -> chat.setIconPath(option.value());
        case "participants", "members" -> {
          chat.setParticipants(splitCsv(option.value()));
          for (String participant : chat.getParticipants()) {
            VnPhoneData.Contact contact = data.getOrCreateContact(participant);
            if (contact.getDisplayName() == null || contact.getDisplayName().isBlank()) {
              contact.setDisplayName(contact.getId());
            }
          }
        }
        case "unread" -> chat.setUnread(TextValues.parseBoolean(option.value(), chat.isUnread()));
        case "composer", "composertext", "typing" -> chat.setComposerText(option.value());
        case "composerhint", "hint" -> chat.setComposerHint(option.value());
        default -> state.showHudMessage("phone thread: ignored option '" + option.key() + "'", 900);
      }
    }
    if (chat.getTitle() == null || chat.getTitle().isBlank()) {
      chat.setTitle(data.defaultChatTitle(chat));
    }
    VnPhoneStateStore.save(state, data);
    return Result.none();
  }

  private static Result mutateApps(List<String> tokens, VnState state, Supplier<VnPhoneData> seedSupplier) {
    if (tokens.size() < 2) {
      state.showHudMessage("phone app: missing id", 1400);
      return Result.none();
    }
    VnPhoneData data = VnPhoneStateStore.load(state, seedSupplier);
    VnPhoneData.PhoneApp app = data.getOrCreateApp(tokens.get(1));
    for (KeyValue option : parseOptions(tokens, 2)) {
      switch (option.key()) {
        case "title", "name" -> app.setTitle(option.value());
        case "icon", "avatar" -> app.setIconPath(option.value());
        case "badge" -> app.setBadgeText(option.value());
        case "accent", "color" -> app.setAccentColor(option.value());
        case "page" -> app.setPage(parseInt(option.value(), app.getPage()));
        case "target", "route" -> app.setTargetType(option.value());
        case "targetvalue", "chat", "call", "value" -> {
          if ("chat".equals(option.key())) app.setTargetType(VnPhoneData.AppTargetType.CHAT);
          if ("call".equals(option.key())) app.setTargetType(VnPhoneData.AppTargetType.CALL);
          app.setTargetValue(option.value());
        }
        default -> state.showHudMessage("phone app: ignored option '" + option.key() + "'", 900);
      }
    }
    VnPhoneStateStore.save(state, data);
    return Result.none();
  }

  private static Result handleCalls(List<String> tokens, VnState state, Supplier<VnPhoneData> seedSupplier) {
    if (tokens.size() < 2) {
      state.showHudMessage("phone call: missing id", 1400);
      return Result.none();
    }
    boolean openRequested = tokens.size() == 2 || (tokens.size() >= 3 && !tokens.get(2).contains("=") && !tokens.get(2).contains(":"));
    if (openRequested && tokens.size() == 2) {
      return Result.openCall(tokens.get(1));
    }

    VnPhoneData data = VnPhoneStateStore.load(state, seedSupplier);
    VnPhoneData.Call call = data.getOrCreateCall(tokens.get(1));
    for (KeyValue option : parseOptions(tokens, 2)) {
      switch (option.key()) {
        case "title", "name" -> call.setTitle(option.value());
        case "subtitle" -> call.setSubtitle(option.value());
        case "avatar", "icon" -> call.setAvatarPath(option.value());
        case "status" -> call.setStatusText(option.value());
        case "participant", "contact" -> call.setParticipantId(option.value());
        case "video" -> call.setVideo(TextValues.parseBoolean(option.value(), call.isVideo()));
        case "open" -> {
          if (TextValues.parseBoolean(option.value(), false)) {
            VnPhoneStateStore.save(state, data);
            return Result.openCall(call.getId());
          }
        }
        default -> state.showHudMessage("phone call: ignored option '" + option.key() + "'", 900);
      }
    }
    VnPhoneStateStore.save(state, data);
    return Result.none();
  }

  private static Result mutateMessages(List<String> tokens, VnState state, Supplier<VnPhoneData> seedSupplier) {
    if (tokens.size() < 3) {
      state.showHudMessage("phone message: expected chat sender text", 1500);
      return Result.none();
    }
    String chatId = tokens.get(1);
    String senderId = null;
    int textStart = 2;
    if (tokens.size() >= 4 && parseMessageOption(tokens.get(2)) == null) {
      senderId = tokens.get(2);
      textStart = 3;
    }

    List<KeyValue> options = new ArrayList<>();
    String text = collectMessageText(tokens, textStart, options);
    String time = null;
    boolean unread = true;
    VnPhoneData.MessageType type = VnPhoneData.MessageType.TEXT;
    String asset = null;
    String caption = null;
    String duration = null;
    List<String> menuOptions = List.of();
    for (KeyValue option : options) {
      switch (option.key()) {
        case "time", "timestamp", "at" -> time = option.value();
        case "unread" -> unread = TextValues.parseBoolean(option.value(), true);
        case "type" -> type = VnPhoneData.MessageType.fromToken(option.value());
        case "asset", "image", "audio", "path" -> {
          asset = option.value();
          if ("image".equals(option.key())) type = VnPhoneData.MessageType.IMAGE;
          if ("audio".equals(option.key())) type = VnPhoneData.MessageType.AUDIO;
        }
        case "caption" -> caption = option.value();
        case "duration" -> duration = option.value();
        case "options", "choices", "menu" -> {
          menuOptions = splitPipe(option.value());
          if ("menu".equals(option.key()) || "choices".equals(option.key())) {
            type = VnPhoneData.MessageType.MENU;
          }
        }
        default -> state.showHudMessage("phone message: ignored option '" + option.key() + "'", 900);
      }
    }

    if (senderId != null && text.isBlank() && asset == null && caption == null && menuOptions.isEmpty()) {
      // Only one text and options: "chat text time=...", without a sender.
      text = senderId;
      senderId = null;
    }

    boolean hasPayload = !(text == null || text.isBlank())
        || !(asset == null || asset.isBlank())
        || !(caption == null || caption.isBlank())
        || !menuOptions.isEmpty();
    if (!hasPayload) {
      state.showHudMessage("phone message: missing text or payload", 1400);
      return Result.none();
    }

    if ((type == VnPhoneData.MessageType.DATE || type == VnPhoneData.MessageType.LABEL) && senderId != null && senderId.contains("=")) {
      senderId = null;
    }
    VnPhoneData data = VnPhoneStateStore.load(state, seedSupplier);
    data.appendMessage(chatId, senderId, text, time, type, asset, caption, duration, menuOptions, unread);
    VnPhoneStateStore.save(state, data);
    return Result.none();
  }

  private static Result mutateUnread(List<String> tokens, VnState state, Supplier<VnPhoneData> seedSupplier) {
    if (tokens.size() < 2) {
      state.showHudMessage("phone unread: missing chat id", 1400);
      return Result.none();
    }
    boolean unread = tokens.size() < 3 || TextValues.parseBoolean(tokens.get(2), true);
    VnPhoneData data = VnPhoneStateStore.load(state, seedSupplier);
    data.markChatUnread(tokens.get(1), unread);
    VnPhoneStateStore.save(state, data);
    return Result.none();
  }

  private static Result mutateClear(List<String> tokens, VnState state, Supplier<VnPhoneData> seedSupplier) {
    if (tokens.size() < 2) {
      state.showHudMessage("phone clear: missing chat id", 1400);
      return Result.none();
    }
    VnPhoneData data = VnPhoneStateStore.load(state, seedSupplier);
    data.clearMessages(tokens.get(1));
    VnPhoneStateStore.save(state, data);
    return Result.none();
  }

  /** Joins the text of a message and adds its options to the list. */
  private static String collectMessageText(List<String> tokens, int start, List<KeyValue> options) {
    List<String> textParts = new ArrayList<>();
    for (int i = Math.max(0, start); i < tokens.size(); i++) {
      KeyValue option = parseMessageOption(tokens.get(i));
      if (option != null) {
        options.add(option);
      } else {
        textParts.add(tokens.get(i));
      }
    }
    return String.join(" ", textParts).trim();
  }

  /**
   * Reads an option of a message. Its text may contain colons and equals signs too, as in "See you at 10:30",
   * so only these count as options:
   * <ul>
   * <li>a known name with its value, such as {@code time=08:14}; after a colon, the value must follow directly
   * <li>any other name with an equals sign and no spaces, such as {@code tiem=08:14}, so that a typing mistake
   * is reported instead of shown to the player
   * </ul>
   *
   * @return the option, or {@code null} if the argument belongs to the text
   */
  private static KeyValue parseMessageOption(String token) {
    KeyValue option = parseOption(token);
    if (option == null) return null;
    Matcher matcher = MESSAGE_OPTION.matcher(token);
    if (!matcher.matches()) return null;
    boolean colon = ":".equals(matcher.group(1));
    String value = matcher.group(2);
    boolean valueFollowsDirectly = !Character.isWhitespace(value.charAt(0));
    if (MESSAGE_OPTIONS.contains(option.key())) return !colon || valueFollowsDirectly ? option : null;
    return !colon && value.chars().noneMatch(Character::isWhitespace) ? option : null;
  }

  private static List<KeyValue> parseOptions(List<String> tokens, int start) {
    List<KeyValue> options = new ArrayList<>();
    for (int i = start; i < tokens.size(); i++) {
      KeyValue option = parseOption(tokens.get(i));
      if (option != null) options.add(option);
    }
    return options;
  }

  private static KeyValue parseOption(String token) {
    if (token == null || token.isBlank()) return null;
    int eq = token.indexOf('=');
    int colon = token.indexOf(':');
    int sep = eq > 0 && colon > 0 ? Math.min(eq, colon) : Math.max(eq, colon);
    if (sep <= 0 || sep >= token.length() - 1) return null;
    String key = token.substring(0, sep).trim().toLowerCase(Locale.ROOT);
    String value = token.substring(sep + 1).trim();
    if (key.isEmpty() || value.isEmpty()) return null;
    return new KeyValue(key, value);
  }

  private static List<String> splitCsv(String csv) {
    List<String> values = new ArrayList<>();
    if (csv == null || csv.isBlank()) return values;
    for (String token : csv.split(",")) {
      String normalized = VnPhoneData.normalizeId(token);
      if (normalized != null && !values.contains(normalized)) {
        values.add(normalized);
      }
    }
    return values;
  }

  private record KeyValue(String key, String value) {
  }
}
