package com.jvn.core.phone;

import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

import com.jvn.core.scene.Scene;
import com.jvn.core.vn.VnScene;

/**
 * Modal phone scene layered on top of an active VN scene.
 */
public final class PhoneScene implements Scene {
  private final VnScene vnScene;
  private final VnPhoneData data;
  private final Consumer<VnPhoneData> persistCallback;
  private final boolean homeAccessible;

  private boolean closeRequested;
  private String currentChatId;
  private String currentCallId;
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
   * Creates the phone.
   *
   * @param data what the phone shows; {@code null} means an empty phone
   * @param persistCallback called after each change with the data to keep; may be {@code null}
   * @param initialChatId a conversation to show at once, in which case the player can't get to the home
   *     screen; blank starts at the home screen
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

  /** Opens the selected app or chat. */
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

  /** Shows a chat and marks it as read. A chat that doesn't exist is created. A blank id does nothing. */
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

  /** Shows a call. A call that doesn't exist is created. A blank id does nothing. */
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

  private void activateApp(VnPhoneData.PhoneApp app) {
    if (app == null) return;
    switch (app.getTargetType()) {
      case CHAT -> openChat(app.getTargetValue());
      case CALL -> openCall(app.getTargetValue());
      case HOME, NONE, LABEL -> showHome();
    }
  }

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
