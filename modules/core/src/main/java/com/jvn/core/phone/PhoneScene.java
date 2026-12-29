package com.jvn.core.phone;

import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

import com.jvn.core.scene.Scene;
import com.jvn.core.vn.VnScene;

/**
 * The phone that a story shows on top of itself, with a home screen, conversations and calls. While it is open,
 * the story below isn't updated, because only the top scene is.
 *
 * <p>This class holds what is open and selected, and changes the {@link VnPhoneData}. Drawing and input are
 * done elsewhere, by the phone renderer and the launcher in {@code fx}. They close the scene when
 * {@link #consumeCloseRequested()} says so. {@link VnPhoneCommands} runs the script commands for the phone.
 *
 * <p>Everything that changes the data here passes it to a callback at once, so that the story can keep it.
 */
public final class PhoneScene implements Scene {
  /** The story that opened the phone; used only by callers. */
  private final VnScene vnScene;
  /** What the phone shows. It is changed in place. */
  private final VnPhoneData data;
  /** Keeps the data after each change; never {@code null}. */
  private final Consumer<VnPhoneData> persistCallback;
  /** Whether the player can get to the home screen, see {@link #canReturnHome()}. */
  private final boolean homeAccessible;

  /** Whether the player asked to close the phone and nobody has reacted yet. */
  private boolean closeRequested;
  /**
   * Id of the open conversation, or {@code null}. At most one of this and {@link #currentCallId} is set; if
   * neither is, the home screen is open.
   */
  private String currentChatId;
  /** Id of the open call, or {@code null}. */
  private String currentCallId;
  /** Index of the selected entry of the home screen, which lists apps or chats depending on its mode. */
  private int selectedHomeIndex;

  /**
   * Creates the phone with its home screen open.
   *
   * @param data what the phone shows; {@code null} means an empty phone
   * @param persistCallback called after each change with the data to keep; may be {@code null}
   */
  public PhoneScene(VnScene vnScene, VnPhoneData data, Consumer<VnPhoneData> persistCallback) {
    this(vnScene, data, persistCallback, null);
  }

  /**
   * Creates the phone. If it starts with a conversation, that is marked as read and the data is passed to the
   * callback here already.
   *
   * @param vnScene the story that opens the phone
   * @param data what the phone shows; {@code null} means an empty phone
   * @param persistCallback called after each change with the data to keep; may be {@code null}
   * @param initialChatId a conversation to show at once, in which case the player can't get to the home screen;
   *     blank starts at the home screen
   */
  public PhoneScene(VnScene vnScene,
                    VnPhoneData data,
                    Consumer<VnPhoneData> persistCallback,
                    String initialChatId) {
    this.vnScene = vnScene;
    this.data = data == null ? new VnPhoneData() : data;
    this.persistCallback = persistCallback == null ? ignored -> { } : persistCallback;
    this.homeAccessible = initialChatId == null || initialChatId.isBlank();
    if (initialChatId != null && !initialChatId.isBlank()) {
      openChat(initialChatId);
    } else {
      this.currentChatId = null;
      this.currentCallId = null;
      this.selectedHomeIndex = 0;
    }
  }

  /** Returns the story that opened the phone. */
  public VnScene getVnScene() {
    return vnScene;
  }

  /** Returns what the phone shows, never {@code null}. */
  public VnPhoneData getData() {
    return data;
  }

  /** Returns the conversations in the order in which they are shown. */
  public List<VnPhoneData.Chat> getOrderedChats() {
    return data.orderedChats();
  }

  /** Returns the apps in the order in which they are shown. */
  public List<VnPhoneData.PhoneApp> getOrderedApps() {
    return data.orderedApps();
  }

  /** Returns whether the home screen is open. */
  public boolean isShowingHome() {
    return currentChatId == null && currentCallId == null;
  }

  /**
   * Returns whether the player can get to the home screen. They can't if the phone was opened with a
   * conversation.
   */
  public boolean canReturnHome() {
    return homeAccessible;
  }

  /** Returns whether a conversation is open. */
  public boolean isShowingChat() {
    return currentChatId != null;
  }

  /** Returns whether a call is open. */
  public boolean isShowingCall() {
    return currentCallId != null;
  }

  /** Returns the id of the open conversation, or {@code null} if none is open. */
  public String getCurrentChatId() {
    return currentChatId;
  }

  /** Returns the id of the open call, or {@code null} if none is open. */
  public String getCurrentCallId() {
    return currentCallId;
  }

  /** Returns the open conversation, or {@code null} if none is open or it no longer exists. */
  public VnPhoneData.Chat getCurrentChat() {
    return currentChatId == null ? null : data.getChat(currentChatId);
  }

  /** Returns the open call, or {@code null} if none is open or it no longer exists. */
  public VnPhoneData.Call getCurrentCall() {
    return currentCallId == null ? null : data.getCall(currentCallId);
  }

  /** Returns the index of the selected entry on the home screen. */
  public int getSelectedHomeIndex() {
    return selectedHomeIndex;
  }

  /** Selects an entry of the home screen, limited to the existing ones. */
  public void setSelectedHomeIndex(int selectedHomeIndex) {
    int max = Math.max(0, getHomeEntryCount() - 1);
    this.selectedHomeIndex = Math.max(0, Math.min(selectedHomeIndex, max));
  }

  /** Returns the number of apps or chats on the home screen, depending on its mode. */
  public int getHomeEntryCount() {
    return data.getHomeMode() == VnPhoneData.HomeMode.APPS
        ? getOrderedApps().size()
        : getOrderedChats().size();
  }

  /** Moves the selection on the home screen. Going past one end selects the entry at the other end. */
  public void moveSelection(int delta) {
    if (!isShowingHome()) return;
    int count = getHomeEntryCount();
    if (count <= 0) {
      selectedHomeIndex = 0;
      return;
    }
    int next = selectedHomeIndex + delta;
    if (next < 0) next = count - 1;
    if (next >= count) next = 0;
    selectedHomeIndex = next;
  }

  /**
   * Opens the selected app or chat. Does nothing if the home screen is empty. An index beyond the last entry
   * opens the last one.
   */
  public void openSelectedHomeEntry() {
    if (data.getHomeMode() == VnPhoneData.HomeMode.APPS) {
      List<VnPhoneData.PhoneApp> apps = getOrderedApps();
      if (apps.isEmpty()) return;
      VnPhoneData.PhoneApp app = apps.get(Math.max(0, Math.min(selectedHomeIndex, apps.size() - 1)));
      if (app != null) activateApp(app);
      return;
    }
    openSelectedChat();
  }

  /** Opens the selected chat. Does nothing if there are no chats. */
  public void openSelectedChat() {
    List<VnPhoneData.Chat> chats = getOrderedChats();
    if (chats.isEmpty()) return;
    VnPhoneData.Chat chat = chats.get(Math.max(0, Math.min(selectedHomeIndex, chats.size() - 1)));
    if (chat != null) openChat(chat.getId());
  }

  /**
   * Shows a chat, marks it as read and saves that. A chat that doesn't exist is created, and one without a
   * title gets its default title. A blank id does nothing.
   *
   * <p>The chat's position in the list of chats also becomes the selected index, even if the home screen shows
   * apps.
   */
  public void openChat(String chatId) {
    String normalized = VnPhoneData.normalizeId(chatId);
    if (normalized == null) return;
    VnPhoneData.Chat chat = data.getOrCreateChat(normalized);
    if (chat.getTitle() == null || chat.getTitle().isBlank()) {
      chat.setTitle(data.defaultChatTitle(chat));
    }
    currentCallId = null;
    currentChatId = normalized;
    chat.setUnread(false);
    syncSelectionWithChat(normalized);
    persist();
  }

  /**
   * Shows a call and saves the data. A call that doesn't exist is created, and so is the contact of its
   * participant, whose name is the contact's id if it has none. A blank id does nothing.
   */
  public void openCall(String callId) {
    String normalized = VnPhoneData.normalizeId(callId);
    if (normalized == null) return;
    VnPhoneData.Call call = data.getOrCreateCall(normalized);
    currentChatId = null;
    currentCallId = normalized;
    if (call.getParticipantId() != null) {
      VnPhoneData.Contact contact = data.getOrCreateContact(call.getParticipantId());
      if (contact.getDisplayName() == null || contact.getDisplayName().isBlank()) {
        contact.setDisplayName(contact.getId());
      }
    }
    persist();
  }

  /** Shows the home screen, even if the phone was opened directly at a chat. */
  public void showHome() {
    currentChatId = null;
    currentCallId = null;
  }

  /**
   * Goes to the home screen or, if the player is already there or may not see it, asks for the phone to be
   * closed.
   */
  public void back() {
    if ((isShowingChat() || isShowingCall()) && homeAccessible) {
      showHome();
      return;
    }
    closeRequested = true;
  }

  /** Asks the player to close the phone. */
  public void requestClose() {
    closeRequested = true;
  }

  /** Returns whether the player asked to close the phone and forgets the request. */
  public boolean consumeCloseRequested() {
    boolean result = closeRequested;
    closeRequested = false;
    return result;
  }

  /** Marks the open conversation as read and saves that. Does nothing if it isn't unread. */
  public void markCurrentChatRead() {
    VnPhoneData.Chat chat = getCurrentChat();
    if (chat == null || !chat.isUnread()) return;
    chat.setUnread(false);
    persist();
  }

  /** Passes the current data to the callback given at creation. */
  public void persist() {
    persistCallback.accept(data);
  }

  /**
   * Does what an app is for: opens its chat or call. All other apps, also those with a label as their target,
   * lead to the home screen.
   */
  private void activateApp(VnPhoneData.PhoneApp app) {
    if (app == null) return;
    switch (app.getTargetType()) {
      case CHAT -> openChat(app.getTargetValue());
      case CALL -> openCall(app.getTargetValue());
      case HOME, NONE, LABEL -> showHome();
    }
  }

  /** Selects a chat by its position in the list of chats. Keeps the selection if the chat isn't there. */
  private void syncSelectionWithChat(String chatId) {
    if (chatId == null) return;
    List<VnPhoneData.Chat> chats = getOrderedChats();
    for (int i = 0; i < chats.size(); i++) {
      VnPhoneData.Chat chat = chats.get(i);
      if (chat != null && Objects.equals(chat.getId(), chatId)) {
        selectedHomeIndex = i;
        return;
      }
    }
  }

  @Override
  public void update(long deltaMs) {
  }
}
