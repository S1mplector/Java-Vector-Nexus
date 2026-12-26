package com.jvn.core.phone;

import com.jvn.core.text.TextValues;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Mutable phone data model used by runtime, preview, and project config loading.
 *
 * <p>The model stays property-file-friendly so it can be serialized through the
 * existing VN variable/save path as a single string while still supporting a
 * fuller "phone system" surface.</p>
 */
public final class VnPhoneData {
  private static final String DEFAULT_TITLE = "Phone";
  private static final String DEFAULT_SUBTITLE = "Messages";
  private static final String DEFAULT_STATUS_TIME = "9:41";
  private static final String DEFAULT_STATUS_SIGNAL = "LTE";
  private static final String DEFAULT_STATUS_BATTERY = "100%";

  private String title = DEFAULT_TITLE;
  private String subtitle = DEFAULT_SUBTITLE;
  private String wallpaperPath;
  private String accentColor = "#78b7ff";
  private String surfaceColor = "#101826";
  private String incomingBubbleColor = "#1c2738";
  private String outgoingBubbleColor = "#2563eb";
  private String skinId = "default";
  private String skinBackgroundPath;
  private String skinTopBarPath;
  private String skinBottomBarPath;
  private String skinMessageFieldPath;
  private String skinNavLeadingPath;
  private String skinNavTrailingPrimaryPath;
  private String skinNavTrailingSecondaryPath;
  private String skinComposerLeadingPath;
  private String skinComposerTrailingPrimaryPath;
  private String skinComposerTrailingSecondaryPath;
  private String skinStatusBackdropPath;
  private String skinStatusIconPath;
  private String skinFloatingActionPath;
  private String incomingBubbleImagePath;
  private String outgoingBubbleImagePath;
  private HomeMode homeMode = HomeMode.THREADS;
  private String statusTimeText = DEFAULT_STATUS_TIME;
  private String statusModeText;
  private String statusSignalText = DEFAULT_STATUS_SIGNAL;
  private String statusBatteryText = DEFAULT_STATUS_BATTERY;

  private final LinkedHashMap<String, Contact> contacts = new LinkedHashMap<>();
  private final LinkedHashMap<String, Chat> chats = new LinkedHashMap<>();
  private final List<String> chatOrder = new ArrayList<>();
  private final LinkedHashMap<String, PhoneApp> apps = new LinkedHashMap<>();
  private final List<String> appOrder = new ArrayList<>();
  private final LinkedHashMap<String, Call> calls = new LinkedHashMap<>();
  private final List<String> callOrder = new ArrayList<>();

  /** Returns the title of the home screen, or the default one if none is set. */
  public String getTitle() {
    return title == null || title.isBlank() ? DEFAULT_TITLE : title;
  }

  /** Sets the title of the home screen. Blank means the default one. */
  public void setTitle(String title) {
    this.title = blankToNull(title);
  }

  /** Returns the subtitle of the home screen, or the default one if none is set. */
  public String getSubtitle() {
    return subtitle == null || subtitle.isBlank() ? DEFAULT_SUBTITLE : subtitle;
  }

  /** Sets the subtitle of the home screen. Blank means the default one. */
  public void setSubtitle(String subtitle) {
    this.subtitle = blankToNull(subtitle);
  }

  /** Returns the path of the wallpaper, or {@code null} if none is set. */
  public String getWallpaperPath() {
    return wallpaperPath;
  }

  /** Sets the path of the wallpaper. Blank means none. */
  public void setWallpaperPath(String wallpaperPath) {
    this.wallpaperPath = blankToNull(wallpaperPath);
  }

  /** Returns the accent color, or {@code null} if none is set. */
  public String getAccentColor() {
    return accentColor;
  }

  /** Sets the accent color. Blank means none. */
  public void setAccentColor(String accentColor) {
    this.accentColor = blankToNull(accentColor);
  }

  /** Returns the background color of the phone, or {@code null} if none is set. */
  public String getSurfaceColor() {
    return surfaceColor;
  }

  /** Sets the background color of the phone. Blank means none. */
  public void setSurfaceColor(String surfaceColor) {
    this.surfaceColor = blankToNull(surfaceColor);
  }

  /** Returns the color of messages from others, or {@code null} if none is set. */
  public String getIncomingBubbleColor() {
    return incomingBubbleColor;
  }

  /** Sets the color of messages from others. Blank means none. */
  public void setIncomingBubbleColor(String incomingBubbleColor) {
    this.incomingBubbleColor = blankToNull(incomingBubbleColor);
  }

  /** Returns the color of the player's messages, or {@code null} if none is set. */
  public String getOutgoingBubbleColor() {
    return outgoingBubbleColor;
  }

  /** Sets the color of the player's messages. Blank means none. */
  public void setOutgoingBubbleColor(String outgoingBubbleColor) {
    this.outgoingBubbleColor = blankToNull(outgoingBubbleColor);
  }

  /** Returns the name of the skin, {@code default} if none is set. */
  public String getSkinId() {
    return skinId == null || skinId.isBlank() ? "default" : skinId;
  }

  /** Sets the name of the skin, which is put in lower case. Blank means {@code default}. */
  public void setSkinId(String skinId) {
    String normalized = blankToNull(skinId);
    this.skinId = normalized == null ? "default" : normalized.toLowerCase(Locale.ROOT);
  }

  /** Returns the path of the skin's background image, or {@code null} if none is set. */
  public String getSkinBackgroundPath() {
    return skinBackgroundPath;
  }

  /** Sets the path of the skin's background image. Blank means none. */
  public void setSkinBackgroundPath(String skinBackgroundPath) {
    this.skinBackgroundPath = blankToNull(skinBackgroundPath);
  }

  /** Returns the path of the skin's image for the top bar, or {@code null} if none is set. */
  public String getSkinTopBarPath() {
    return skinTopBarPath;
  }

  /** Sets the path of the skin's image for the top bar. Blank means none. */
  public void setSkinTopBarPath(String skinTopBarPath) {
    this.skinTopBarPath = blankToNull(skinTopBarPath);
  }

  /** Returns the path of the skin's image for the bottom bar, or {@code null} if none is set. */
  public String getSkinBottomBarPath() {
    return skinBottomBarPath;
  }

  /** Sets the path of the skin's image for the bottom bar. Blank means none. */
  public void setSkinBottomBarPath(String skinBottomBarPath) {
    this.skinBottomBarPath = blankToNull(skinBottomBarPath);
  }

  /** Returns the path of the skin's image for the message field, or {@code null} if none is set. */
  public String getSkinMessageFieldPath() {
    return skinMessageFieldPath;
  }

  /** Sets the path of the skin's image for the message field. Blank means none. */
  public void setSkinMessageFieldPath(String skinMessageFieldPath) {
    this.skinMessageFieldPath = blankToNull(skinMessageFieldPath);
  }

  /** Returns the path of the skin's first image in the top bar, or {@code null} if none is set. */
  public String getSkinNavLeadingPath() {
    return skinNavLeadingPath;
  }

  /** Sets the path of the skin's first image in the top bar. Blank means none. */
  public void setSkinNavLeadingPath(String skinNavLeadingPath) {
    this.skinNavLeadingPath = blankToNull(skinNavLeadingPath);
  }

  /** Returns the path of the skin's main image at the end of the top bar, or {@code null} if none is set. */
  public String getSkinNavTrailingPrimaryPath() {
    return skinNavTrailingPrimaryPath;
  }

  /** Sets the path of the skin's main image at the end of the top bar. Blank means none. */
  public void setSkinNavTrailingPrimaryPath(String skinNavTrailingPrimaryPath) {
    this.skinNavTrailingPrimaryPath = blankToNull(skinNavTrailingPrimaryPath);
  }

  /** Returns the path of the skin's second image at the end of the top bar, or {@code null} if none is set. */
  public String getSkinNavTrailingSecondaryPath() {
    return skinNavTrailingSecondaryPath;
  }

  /** Sets the path of the skin's second image at the end of the top bar. Blank means none. */
  public void setSkinNavTrailingSecondaryPath(String skinNavTrailingSecondaryPath) {
    this.skinNavTrailingSecondaryPath = blankToNull(skinNavTrailingSecondaryPath);
  }

  /** Returns the path of the skin's image before the message field, or {@code null} if none is set. */
  public String getSkinComposerLeadingPath() {
    return skinComposerLeadingPath;
  }

  /** Sets the path of the skin's image before the message field. Blank means none. */
  public void setSkinComposerLeadingPath(String skinComposerLeadingPath) {
    this.skinComposerLeadingPath = blankToNull(skinComposerLeadingPath);
  }

  /** Returns the path of the skin's main image after the message field, or {@code null} if none is set. */
  public String getSkinComposerTrailingPrimaryPath() {
    return skinComposerTrailingPrimaryPath;
  }

  /** Sets the path of the skin's main image after the message field. Blank means none. */
  public void setSkinComposerTrailingPrimaryPath(String skinComposerTrailingPrimaryPath) {
    this.skinComposerTrailingPrimaryPath = blankToNull(skinComposerTrailingPrimaryPath);
  }

  /** Returns the path of the skin's second image after the message field, or {@code null} if none is set. */
  public String getSkinComposerTrailingSecondaryPath() {
    return skinComposerTrailingSecondaryPath;
  }

  /** Sets the path of the skin's second image after the message field. Blank means none. */
  public void setSkinComposerTrailingSecondaryPath(String skinComposerTrailingSecondaryPath) {
    this.skinComposerTrailingSecondaryPath = blankToNull(skinComposerTrailingSecondaryPath);
  }

  /** Returns the path of the skin's image behind the status, or {@code null} if none is set. */
  public String getSkinStatusBackdropPath() {
    return skinStatusBackdropPath;
  }

  /** Sets the path of the skin's image behind the status. Blank means none. */
  public void setSkinStatusBackdropPath(String skinStatusBackdropPath) {
    this.skinStatusBackdropPath = blankToNull(skinStatusBackdropPath);
  }

  /** Returns the path of the skin's status icon, or {@code null} if none is set. */
  public String getSkinStatusIconPath() {
    return skinStatusIconPath;
  }

  /** Sets the path of the skin's status icon. Blank means none. */
  public void setSkinStatusIconPath(String skinStatusIconPath) {
    this.skinStatusIconPath = blankToNull(skinStatusIconPath);
  }

  /** Returns the path of the skin's image for the floating button, or {@code null} if none is set. */
  public String getSkinFloatingActionPath() {
    return skinFloatingActionPath;
  }

  /** Sets the path of the skin's image for the floating button. Blank means none. */
  public void setSkinFloatingActionPath(String skinFloatingActionPath) {
    this.skinFloatingActionPath = blankToNull(skinFloatingActionPath);
  }

  /** Returns the path of the image behind messages from others, or {@code null} if none is set. */
  public String getIncomingBubbleImagePath() {
    return incomingBubbleImagePath;
  }

  /** Sets the path of the image behind messages from others. Blank means none. */
  public void setIncomingBubbleImagePath(String incomingBubbleImagePath) {
    this.incomingBubbleImagePath = blankToNull(incomingBubbleImagePath);
  }

  /** Returns the path of the image behind the player's messages, or {@code null} if none is set. */
  public String getOutgoingBubbleImagePath() {
    return outgoingBubbleImagePath;
  }

  /** Sets the path of the image behind the player's messages. Blank means none. */
  public void setOutgoingBubbleImagePath(String outgoingBubbleImagePath) {
    this.outgoingBubbleImagePath = blankToNull(outgoingBubbleImagePath);
  }

  /** Returns what the home screen shows, never {@code null}. */
  public HomeMode getHomeMode() {
    return homeMode == null ? HomeMode.THREADS : homeMode;
  }

  /** Sets what the home screen shows. {@code null} means {@code THREADS}. */
  public void setHomeMode(HomeMode homeMode) {
    this.homeMode = homeMode == null ? HomeMode.THREADS : homeMode;
  }

  /** Sets what the home screen shows, by its name in scripts. */
  public void setHomeMode(String token) {
    this.homeMode = HomeMode.fromToken(token);
  }

  /** Returns the time in the status bar, or the default one if none is set. */
  public String getStatusTimeText() {
    return TextValues.firstNonBlankOrEmpty(statusTimeText, DEFAULT_STATUS_TIME);
  }

  /** Sets the time in the status bar. Blank means the default one. */
  public void setStatusTimeText(String statusTimeText) {
    this.statusTimeText = blankToNull(statusTimeText);
  }

  /** Returns the text for the mode in the status bar, or {@code null} if none is set. */
  public String getStatusModeText() {
    return statusModeText;
  }

  /** Sets the text for the mode in the status bar. Blank means none. */
  public void setStatusModeText(String statusModeText) {
    this.statusModeText = blankToNull(statusModeText);
  }

  /** Returns the signal in the status bar, or the default one if none is set. */
  public String getStatusSignalText() {
    return TextValues.firstNonBlankOrEmpty(statusSignalText, DEFAULT_STATUS_SIGNAL);
  }

  /** Sets the signal in the status bar. Blank means the default one. */
  public void setStatusSignalText(String statusSignalText) {
    this.statusSignalText = blankToNull(statusSignalText);
  }

  /** Returns the battery level in the status bar, or the default one if none is set. */
  public String getStatusBatteryText() {
    return TextValues.firstNonBlankOrEmpty(statusBatteryText, DEFAULT_STATUS_BATTERY);
  }

  /** Sets the battery level in the status bar. Blank means the default one. */
  public void setStatusBatteryText(String statusBatteryText) {
    this.statusBatteryText = blankToNull(statusBatteryText);
  }

  /** Returns the live map of contacts by id. */
  public Map<String, Contact> getContacts() {
    return contacts;
  }

  /** Returns the live map of conversations by id. */
  public Map<String, Chat> getChats() {
    return chats;
  }

  /** Returns the live list of conversation ids in the order in which they are shown. */
  public List<String> getChatOrder() {
    return chatOrder;
  }

  /** Returns the live map of apps by id. */
  public Map<String, PhoneApp> getApps() {
    return apps;
  }

  /** Returns the live list of app ids in the order in which they are shown. */
  public List<String> getAppOrder() {
    return appOrder;
  }

  /** Returns the live map of calls by id. */
  public Map<String, Call> getCalls() {
    return calls;
  }

  /** Returns the live list of call ids in the order in which they are shown. */
  public List<String> getCallOrder() {
    return callOrder;
  }

  /** Returns a contact, or {@code null} if there is none with this id. Case doesn't matter. */
  public Contact getContact(String id) {
    return contacts.get(normalizeId(id));
  }

  /**
   * Returns a contact and creates it first if needed.
   *
   * @throws IllegalArgumentException if the id is blank
   */
  public Contact getOrCreateContact(String id) {
    String normalized = normalizeId(id);
    if (normalized == null) throw new IllegalArgumentException("contact id cannot be blank");
    return contacts.computeIfAbsent(normalized, Contact::new);
  }

  /** Returns a chat, or {@code null} if there is none with this id. Case doesn't matter. */
  public Chat getChat(String id) {
    return chats.get(normalizeId(id));
  }

  /**
   * Returns a chat and creates it first if needed. A new chat comes last.
   *
   * @throws IllegalArgumentException if the id is blank
   */
  public Chat getOrCreateChat(String id) {
    String normalized = normalizeId(id);
    if (normalized == null) throw new IllegalArgumentException("chat id cannot be blank");
    Chat chat = chats.computeIfAbsent(normalized, Chat::new);
    ensureChatOrder(normalized);
    return chat;
  }

  /** Returns an app, or {@code null} if there is none with this id. Case doesn't matter. */
  public PhoneApp getApp(String id) {
    return apps.get(normalizeId(id));
  }

  /**
   * Returns an app and creates it first if needed. A new app comes last.
   *
   * @throws IllegalArgumentException if the id is blank
   */
  public PhoneApp getOrCreateApp(String id) {
    String normalized = normalizeId(id);
    if (normalized == null) throw new IllegalArgumentException("app id cannot be blank");
    PhoneApp app = apps.computeIfAbsent(normalized, PhoneApp::new);
    ensureAppOrder(normalized);
    return app;
  }

  /** Returns a call, or {@code null} if there is none with this id. Case doesn't matter. */
  public Call getCall(String id) {
    return calls.get(normalizeId(id));
  }

  /**
   * Returns a call and creates it first if needed. A new call comes last.
   *
   * @throws IllegalArgumentException if the id is blank
   */
  public Call getOrCreateCall(String id) {
    String normalized = normalizeId(id);
    if (normalized == null) throw new IllegalArgumentException("call id cannot be blank");
    Call call = calls.computeIfAbsent(normalized, Call::new);
    ensureCallOrder(normalized);
    return call;
  }

  /** Removes a conversation if it exists. */
  public void removeChat(String id) {
    String normalized = normalizeId(id);
    if (normalized == null) return;
    chats.remove(normalized);
    chatOrder.removeIf(normalized::equals);
  }

  /** Removes an app if it exists. */
  public void removeApp(String id) {
    String normalized = normalizeId(id);
    if (normalized == null) return;
    apps.remove(normalized);
    appOrder.removeIf(normalized::equals);
  }

  /** Removes a call if it exists. */
  public void removeCall(String id) {
    String normalized = normalizeId(id);
    if (normalized == null) return;
    calls.remove(normalized);
    callOrder.removeIf(normalized::equals);
  }

  /** Removes all conversations. */
  public void clearChats() {
    chats.clear();
    chatOrder.clear();
  }

  /** Removes all apps. */
  public void clearApps() {
    apps.clear();
    appOrder.clear();
  }

  /** Removes all calls. */
  public void clearCalls() {
    calls.clear();
    callOrder.clear();
  }

  /** Sets the order of the chats by id. Chats that aren't named come after those that are. */
  public void setChatOrder(List<String> order) {
    replaceOrder(chatOrder, order);
  }

  /** Sets the order of the apps by id. Apps that aren't named come after those that are. */
  public void setAppOrder(List<String> order) {
    replaceOrder(appOrder, order);
  }

  /** Sets the order of the calls by id. Calls that aren't named come after those that are. */
  public void setCallOrder(List<String> order) {
    replaceOrder(callOrder, order);
  }

  /** Returns a new list of all chats in display order. */
  public List<Chat> orderedChats() {
    return orderedValues(chats, chatOrder);
  }

  /** Returns a new list of all apps in display order. */
  public List<PhoneApp> orderedApps() {
    return orderedValues(apps, appOrder);
  }

  /** Returns a new list of all calls in display order. */
  public List<Call> orderedCalls() {
    return orderedValues(calls, callOrder);
  }

  /** Puts a chat first in the display order. */
  public void moveChatToFront(String id) {
    String normalized = normalizeId(id);
    if (normalized == null) return;
    ensureChatOrder(normalized);
    chatOrder.removeIf(normalized::equals);
    chatOrder.add(0, normalized);
  }

  /**
   * Adds a text message to a chat.
   *
   * @see #appendMessage(String, String, String, String, MessageType, String, String, String, List, boolean)
   */
  public void appendMessage(String chatId, String senderId, String text, String timeText, boolean unread) {
    appendMessage(chatId, senderId, text, timeText, MessageType.TEXT, null, null, null, List.of(), unread);
  }

  /**
   * Adds a message to a chat, puts the chat first and sets whether it is unread. The chat and the sender are
   * created if they don't exist.
   *
   * @param senderId contact who wrote the message; blank for none
   * @param timeText time shown with the message; may be {@code null}
   * @param type kind of message; {@code null} means text
   * @param assetPath image or audio file for such messages
   * @param caption text below an image
   * @param durationText length shown for an audio message
   * @param options answers offered by a menu message
   * @throws IllegalArgumentException if the chat id is blank
   */
  public void appendMessage(String chatId,
                            String senderId,
                            String text,
                            String timeText,
                            MessageType type,
                            String assetPath,
                            String caption,
                            String durationText,
                            List<String> options,
                            boolean unread) {
    Chat chat = getOrCreateChat(chatId);
    String normalizedSender = normalizeId(senderId);
    if (normalizedSender != null) {
      Contact sender = getOrCreateContact(normalizedSender);
      if (sender.getDisplayName() == null || sender.getDisplayName().isBlank()) {
        sender.setDisplayName(sender.getId());
      }
      chat.addParticipant(sender.getId());
    }
    if (chat.getTitle() == null || chat.getTitle().isBlank()) {
      chat.setTitle(defaultChatTitle(chat));
    }
    chat.getMessages().add(new Message(
        nextMessageId(chat),
        normalizedSender,
        text,
        blankToNull(timeText),
        type,
        assetPath,
        caption,
        durationText,
        options));
    chat.setUnread(unread);
    moveChatToFront(chat.getId());
  }

  /** Removes all messages of a chat and marks it as read. An unknown chat is ignored. */
  public void clearMessages(String chatId) {
    Chat chat = getChat(chatId);
    if (chat == null) return;
    chat.getMessages().clear();
    chat.setUnread(false);
  }

  /** Sets whether a conversation is unread. Does nothing if it doesn't exist. */
  public void markChatUnread(String chatId, boolean unread) {
    Chat chat = getChat(chatId);
    if (chat == null) return;
    chat.setUnread(unread);
  }

  /** Returns the chat's title or, if it has none, the names of its participants. */
  public String defaultChatTitle(Chat chat) {
    if (chat == null) return "Conversation";
    if (chat.getTitle() != null && !chat.getTitle().isBlank()) return chat.getTitle();
    List<String> participants = chat.getParticipants();
    if (participants.size() == 1) {
      Contact contact = getContact(participants.get(0));
      if (contact != null && contact.getDisplayName() != null && !contact.getDisplayName().isBlank()) {
        return contact.getDisplayName();
      }
      return participants.get(0);
    }
    if (participants.isEmpty()) return "Conversation";
    List<String> names = new ArrayList<>();
    for (String participant : participants) {
      Contact contact = getContact(participant);
      names.add(contact != null && contact.getDisplayName() != null && !contact.getDisplayName().isBlank()
          ? contact.getDisplayName()
          : participant);
    }
    return String.join(", ", names);
  }

  /** Adds a chat to the end of the display order unless it is already in it. */
  public void ensureChatOrder(String chatId) {
    ensureOrder(chatOrder, chatId);
  }

  /** Adds an app to the end of the display order unless it is already in it. */
  public void ensureAppOrder(String appId) {
    ensureOrder(appOrder, appId);
  }

  /** Adds a call to the end of the display order unless it is already in it. */
  public void ensureCallOrder(String callId) {
    ensureOrder(callOrder, callId);
  }

  private static void ensureOrder(List<String> order, String id) {
    String normalized = normalizeId(id);
    if (normalized == null || order == null) return;
    if (!order.contains(normalized)) {
      order.add(normalized);
    }
  }

  private static <T> List<T> orderedValues(LinkedHashMap<String, T> map, List<String> order) {
    List<T> ordered = new ArrayList<>();
    Set<String> seen = new LinkedHashSet<>();
    for (String id : order) {
      T item = map.get(id);
      if (item != null && seen.add(id)) ordered.add(item);
    }
    for (Map.Entry<String, T> entry : map.entrySet()) {
      if (seen.add(entry.getKey())) ordered.add(entry.getValue());
    }
    return ordered;
  }

  private static void replaceOrder(List<String> target, List<String> source) {
    target.clear();
    if (source == null) return;
    Set<String> seen = new LinkedHashSet<>();
    for (String id : source) {
      String normalized = normalizeId(id);
      if (normalized != null && seen.add(normalized)) {
        target.add(normalized);
      }
    }
  }

  private static String nextMessageId(Chat chat) {
    int idx = chat == null ? 1 : chat.getMessages().size() + 1;
    String candidate = "m" + idx;
    if (chat == null) return candidate;
    Set<String> used = new LinkedHashSet<>();
    for (Message message : chat.getMessages()) {
      if (message != null && message.getId() != null && !message.getId().isBlank()) {
        used.add(message.getId());
      }
    }
    while (used.contains(candidate)) {
      idx++;
      candidate = "m" + idx;
    }
    return candidate;
  }

  /** Trims an id and puts it in lower case. A blank id becomes {@code null}. */
  public static String normalizeId(String raw) {
    if (raw == null) return null;
    String value = raw.trim();
    if (value.isEmpty()) return null;
    return value.toLowerCase(Locale.ROOT);
  }

  private static String blankToNull(String value) {
    if (value == null) return null;
    String trimmed = value.trim();
    return trimmed.isEmpty() ? null : trimmed;
  }

  /** What the home screen shows: the list of chats or a grid of apps. */
  public enum HomeMode {
    THREADS("threads"),
    APPS("apps");

    private final String token;

    HomeMode(String token) {
      this.token = token;
    }

    /** Returns the name used in scripts and saves. */
    public String token() {
      return token;
    }

    /** Reads a mode from a config file. Anything other than {@code apps} means {@link #THREADS}. */
    public static HomeMode fromToken(String token) {
      if (token == null || token.isBlank()) return THREADS;
      return "apps".equalsIgnoreCase(token.trim()) ? APPS : THREADS;
    }
  }

  /** What tapping an app does. */
  public enum AppTargetType {
    NONE("none"),
    HOME("home"),
    CHAT("chat"),
    CALL("call"),
    LABEL("label");

    private final String token;

    AppTargetType(String token) {
      this.token = token;
    }

    /** Returns the name used in scripts and saves. */
    public String token() {
      return token;
    }

    /**
     * Reads a type from a config file, accepting aliases such as {@code thread}. Blank and unknown values
     * mean {@link #NONE}.
     */
    public static AppTargetType fromToken(String token) {
      if (token == null || token.isBlank()) return NONE;
      String normalized = token.trim().toLowerCase(Locale.ROOT);
      return switch (normalized) {
        case "home" -> HOME;
        case "chat", "thread" -> CHAT;
        case "call", "video", "voice" -> CALL;
        case "label" -> LABEL;
        default -> NONE;
      };
    }
  }

  /** The kind of a message. */
  public enum MessageType {
    TEXT("text"),
    IMAGE("image"),
    AUDIO("audio"),
    MENU("menu"),
    DATE("date"),
    LABEL("label");

    private final String token;

    MessageType(String token) {
      this.token = token;
    }

    /** Returns the name used in scripts and saves. */
    public String token() {
      return token;
    }

    /** Returns whether this is a line in the conversation that nobody wrote, such as a date. */
    public boolean isSystemType() {
      return this == DATE || this == LABEL;
    }

    /**
     * Reads a type from a config file, accepting aliases such as {@code photo}. Blank and unknown values mean
     * {@link #TEXT}.
     */
    public static MessageType fromToken(String token) {
      if (token == null || token.isBlank()) return TEXT;
      String normalized = token.trim().toLowerCase(Locale.ROOT);
      return switch (normalized) {
        case "image", "photo" -> IMAGE;
        case "audio", "voice" -> AUDIO;
        case "menu", "choices", "choice" -> MENU;
        case "date" -> DATE;
        case "label", "marker" -> LABEL;
        default -> TEXT;
      };
    }
  }

  /** A person on the phone. */
  public static final class Contact {
    private final String id;
    private String displayName;
    private String avatarPath;
    private String color;
    private boolean self;

    /**
     * Creates a contact with only an id, which is put in lower case.
     *
     * @throws IllegalArgumentException if the id is blank
     */
    public Contact(String id) {
      String normalized = normalizeId(id);
      if (normalized == null) throw new IllegalArgumentException("contact id cannot be blank");
      this.id = normalized;
    }

    /** Returns the id. */
    public String getId() {
      return id;
    }

    /** Returns the name shown to the player, or {@code null} if none is set. */
    public String getDisplayName() {
      return displayName;
    }

    /** Sets the name shown to the player. Blank means none. */
    public void setDisplayName(String displayName) {
      this.displayName = blankToNull(displayName);
    }

    /** Returns the path of the contact's picture, or {@code null} if none is set. */
    public String getAvatarPath() {
      return avatarPath;
    }

    /** Sets the path of the contact's picture. Blank means none. */
    public void setAvatarPath(String avatarPath) {
      this.avatarPath = blankToNull(avatarPath);
    }

    /** Returns the color of the contact, or {@code null} if none is set. */
    public String getColor() {
      return color;
    }

    /** Sets the color of the contact. Blank means none. */
    public void setColor(String color) {
      this.color = blankToNull(color);
    }

    /** Returns whether this is the player. The ids {@code mc}, {@code player} and {@code self} always are. */
    public boolean isSelf() {
      return self || "mc".equals(id) || "player".equals(id) || "self".equals(id);
    }

    /** Sets whether this contact is the player. */
    public void setSelf(boolean self) {
      this.self = self;
    }
  }

  /** A conversation with its participants and messages. */
  public static final class Chat {
    private final String id;
    private String title;
    private String iconPath;
    private final List<String> participants = new ArrayList<>();
    private final List<Message> messages = new ArrayList<>();
    private boolean unread;
    private String composerText;
    private String composerHint;

    /**
     * Creates an empty chat. The id is put in lower case.
     *
     * @throws IllegalArgumentException if the id is blank
     */
    public Chat(String id) {
      String normalized = normalizeId(id);
      if (normalized == null) throw new IllegalArgumentException("chat id cannot be blank");
      this.id = normalized;
    }

    /** Returns the id. */
    public String getId() {
      return id;
    }

    /** Returns the title of the conversation, or {@code null} if none is set. */
    public String getTitle() {
      return title;
    }

    /** Sets the title of the conversation. Blank means none. */
    public void setTitle(String title) {
      this.title = blankToNull(title);
    }

    /** Returns the path of the conversation's icon, or {@code null} if none is set. */
    public String getIconPath() {
      return iconPath;
    }

    /** Sets the path of the conversation's icon. Blank means none. */
    public void setIconPath(String iconPath) {
      this.iconPath = blankToNull(iconPath);
    }

    /** Returns the live list of the participants' ids. */
    public List<String> getParticipants() {
      return participants;
    }

    /** Replaces the participants. {@code null} removes them all. */
    public void setParticipants(List<String> participants) {
      this.participants.clear();
      if (participants == null) return;
      for (String participant : participants) {
        addParticipant(participant);
      }
    }

    /** Adds a contact id unless it is blank or already there. This doesn't create the contact. */
    public void addParticipant(String participantId) {
      String normalized = normalizeId(participantId);
      if (normalized == null || participants.contains(normalized)) return;
      participants.add(normalized);
    }

    /** Returns the live list of messages, oldest first. */
    public List<Message> getMessages() {
      return messages;
    }

    /** Returns whether there are messages that the player hasn't seen. */
    public boolean isUnread() {
      return unread;
    }

    /** Sets whether there are messages that the player hasn't seen. */
    public void setUnread(boolean unread) {
      this.unread = unread;
    }

    /** Returns the text in the message field, or {@code null} if there is none. */
    public String getComposerText() {
      return composerText;
    }

    /** Sets the text in the message field. Blank means none. */
    public void setComposerText(String composerText) {
      this.composerText = blankToNull(composerText);
    }

    /** Returns the hint in the empty message field, or {@code null} if none is set. */
    public String getComposerHint() {
      return composerHint;
    }

    /** Sets the hint in the empty message field. Blank means none. */
    public void setComposerHint(String composerHint) {
      this.composerHint = blankToNull(composerHint);
    }

    /** Returns the newest message, or {@code null} if there is none. */
    public Message getLastMessage() {
      return messages.isEmpty() ? null : messages.get(messages.size() - 1);
    }

    /** Returns the text to show for this chat in the list of chats. */
    public String getLastPreview() {
      Message last = getLastMessage();
      return last == null ? "No messages yet" : last.getPreviewText();
    }
  }

  /** An icon on the home screen. */
  public static final class PhoneApp {
    private final String id;
    private String title;
    private String iconPath;
    private String badgeText;
    private String accentColor;
    private int page;
    private AppTargetType targetType = AppTargetType.NONE;
    private String targetValue;

    /**
     * Creates an app that does nothing when tapped. The id is put in lower case.
     *
     * @throws IllegalArgumentException if the id is blank
     */
    public PhoneApp(String id) {
      String normalized = normalizeId(id);
      if (normalized == null) throw new IllegalArgumentException("app id cannot be blank");
      this.id = normalized;
    }

    /** Returns the id. */
    public String getId() {
      return id;
    }

    /** Returns the name of the app, or {@code null} if none is set. */
    public String getTitle() {
      return title;
    }

    /** Sets the name of the app. Blank means none. */
    public void setTitle(String title) {
      this.title = blankToNull(title);
    }

    /** Returns the path of the app's icon, or {@code null} if none is set. */
    public String getIconPath() {
      return iconPath;
    }

    /** Sets the path of the app's icon. Blank means none. */
    public void setIconPath(String iconPath) {
      this.iconPath = blankToNull(iconPath);
    }

    /** Returns the text on the app's badge, or {@code null} for no badge. */
    public String getBadgeText() {
      return badgeText;
    }

    /** Sets the text on the app's badge. Blank means no badge. */
    public void setBadgeText(String badgeText) {
      this.badgeText = blankToNull(badgeText);
    }

    /** Returns the accent color of the app, or {@code null} if none is set. */
    public String getAccentColor() {
      return accentColor;
    }

    /** Sets the accent color of the app. Blank means none. */
    public void setAccentColor(String accentColor) {
      this.accentColor = blankToNull(accentColor);
    }

    /** Returns the page of the home screen with the app, starting at 0. */
    public int getPage() {
      return page;
    }

    /** Sets the page of the home screen with the app. Negative numbers mean 0. */
    public void setPage(int page) {
      this.page = Math.max(0, page);
    }

    /** Returns what the app opens, never {@code null}. */
    public AppTargetType getTargetType() {
      return targetType == null ? AppTargetType.NONE : targetType;
    }

    /** Sets what the app opens. {@code null} means nothing. */
    public void setTargetType(AppTargetType targetType) {
      this.targetType = targetType == null ? AppTargetType.NONE : targetType;
    }

    /** Sets what the app opens, by its name in scripts. */
    public void setTargetType(String token) {
      this.targetType = AppTargetType.fromToken(token);
    }

    /** Returns which conversation, call or other target the app opens, or {@code null} if none is set. */
    public String getTargetValue() {
      return targetValue;
    }

    /** Sets which conversation, call or other target the app opens. Blank means none. */
    public void setTargetValue(String targetValue) {
      this.targetValue = blankToNull(targetValue);
    }
  }

  /** A voice or video call. */
  public static final class Call {
    private final String id;
    private String title;
    private String subtitle;
    private String avatarPath;
    private String statusText;
    private String participantId;
    private boolean video;

    /**
     * Creates a call. The id is put in lower case.
     *
     * @throws IllegalArgumentException if the id is blank
     */
    public Call(String id) {
      String normalized = normalizeId(id);
      if (normalized == null) throw new IllegalArgumentException("call id cannot be blank");
      this.id = normalized;
    }

    /** Returns the id. */
    public String getId() {
      return id;
    }

    /** Returns the title of the call, or {@code null} if none is set. */
    public String getTitle() {
      return title;
    }

    /** Sets the title of the call. Blank means none. */
    public void setTitle(String title) {
      this.title = blankToNull(title);
    }

    /** Returns the subtitle of the call, or {@code null} if none is set. */
    public String getSubtitle() {
      return subtitle;
    }

    /** Sets the subtitle of the call. Blank means none. */
    public void setSubtitle(String subtitle) {
      this.subtitle = blankToNull(subtitle);
    }

    /** Returns the path of the picture for the call, or {@code null} if none is set. */
    public String getAvatarPath() {
      return avatarPath;
    }

    /** Sets the path of the picture for the call. Blank means none. */
    public void setAvatarPath(String avatarPath) {
      this.avatarPath = blankToNull(avatarPath);
    }

    /** Returns the status of the call as text, or {@code null} if none is set. */
    public String getStatusText() {
      return statusText;
    }

    /** Sets the status of the call as text. Blank means none. */
    public void setStatusText(String statusText) {
      this.statusText = blankToNull(statusText);
    }

    /** Returns the id of the contact in the call, or {@code null} if none is set. */
    public String getParticipantId() {
      return participantId;
    }

    /** Sets the id of the contact in the call. */
    public void setParticipantId(String participantId) {
      this.participantId = normalizeId(participantId);
    }

    /** Returns whether it is a video call. */
    public boolean isVideo() {
      return video;
    }

    /** Sets whether it is a video call. */
    public void setVideo(boolean video) {
      this.video = video;
    }
  }

  /** One message, unmodifiable. */
  public static final class Message {
    private final String id;
    private final String senderId;
    private final String text;
    private final String timeText;
    private final MessageType type;
    private final String assetPath;
    private final String caption;
    private final String durationText;
    private final List<String> options;

    /**
     * Creates a text message.
     *
     * @param senderId id of the contact who sent it
     * @param timeText time to show, as text
     */
    public Message(String id, String senderId, String text, String timeText) {
      this(id, senderId, text, timeText, MessageType.TEXT, null, null, null, List.of());
    }

    /**
     * Creates a message. Missing texts become {@code null} except for {@code text}, which becomes empty; a
     * {@code null} type means text, and blank options are left out.
     */
    public Message(String id,
                   String senderId,
                   String text,
                   String timeText,
                   MessageType type,
                   String assetPath,
                   String caption,
                   String durationText,
                   List<String> options) {
      String normalizedId = blankToNull(id);
      this.id = normalizedId == null ? "message" : normalizedId;
      this.senderId = normalizeId(senderId);
      this.text = Objects.requireNonNullElse(text, "");
      this.timeText = blankToNull(timeText);
      this.type = type == null ? MessageType.TEXT : type;
      this.assetPath = blankToNull(assetPath);
      this.caption = blankToNull(caption);
      this.durationText = blankToNull(durationText);
      List<String> normalizedOptions = new ArrayList<>();
      if (options != null) {
        for (String option : options) {
          String normalized = blankToNull(option);
          if (normalized != null) normalizedOptions.add(normalized);
        }
      }
      this.options = Collections.unmodifiableList(normalizedOptions);
    }

    /** Returns the id. */
    public String getId() {
      return id;
    }

    /** Returns the id of the contact who sent the message. */
    public String getSenderId() {
      return senderId;
    }

    /** Returns the text of the message. */
    public String getText() {
      return text;
    }

    /** Returns the time to show, as text. */
    public String getTimeText() {
      return timeText;
    }

    /** Returns the kind of the message. */
    public MessageType getType() {
      return type;
    }

    /** Returns the path of the image or other file in the message. */
    public String getAssetPath() {
      return assetPath;
    }

    /** Returns the caption of the file in the message. */
    public String getCaption() {
      return caption;
    }

    /** Returns the length to show, as text. */
    public String getDurationText() {
      return durationText;
    }

    /** Returns the answers that the player can choose from. */
    public List<String> getOptions() {
      return options;
    }

    /** Returns a short text for the list of chats. */
    public String getPreviewText() {
      return switch (type) {
        case IMAGE -> joinPreview("[Image]", TextValues.firstNonBlankOrEmpty(caption, text, assetPath));
        case AUDIO -> joinPreview("[Audio]", TextValues.firstNonBlankOrEmpty(caption, durationText, text, assetPath));
        case MENU -> options.isEmpty() ? "[Menu]" : "[Menu] " + options.get(0);
        case DATE -> TextValues.firstNonBlankOrEmpty(text, caption, "Date");
        case LABEL -> TextValues.firstNonBlankOrEmpty(text, caption, "Marker");
        case TEXT -> TextValues.firstNonBlankOrEmpty(text, caption, "Message");
      };
    }

    private static String joinPreview(String prefix, String value) {
      String resolved = blankToNull(value);
      return resolved == null ? prefix : prefix + " " + resolved;
    }
  }
}
