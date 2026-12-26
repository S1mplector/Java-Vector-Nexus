package com.jvn.fx.vn;

import static com.jvn.fx.vn.VnBoundsPolygons.clipToLocalPolygon;
import static com.jvn.fx.vn.VnBoundsPolygons.hasPolygon;
import static com.jvn.fx.vn.VnBoundsPolygons.parseBoundsPoints;
import static com.jvn.fx.vn.VnBoundsPolygons.strokeLocalPolygon;
import static com.jvn.fx.vn.VnColors.parseColor;
import static com.jvn.fx.vn.VnSpriteLayout.characterScale;
import static com.jvn.fx.vn.VnStateVariables.readBooleanVariable;
import static com.jvn.fx.vn.VnStateVariables.readDoubleVariable;
import static com.jvn.fx.vn.VnStateVariables.readStringVariable;
import static com.jvn.fx.vn.VnStyledText.lineHeight;
import static com.jvn.fx.vn.VnStyledText.resolveAlignedTextX;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import java.util.function.UnaryOperator;

import com.jvn.core.math.Scalars;
import com.jvn.core.text.TextCharacters;
import com.jvn.core.text.TextValues;
import com.jvn.core.ui.BoundsPointCodec;
import com.jvn.core.vn.BubbleAnchor;
import com.jvn.core.vn.CharacterPosition;
import com.jvn.core.vn.DialogueLine;
import com.jvn.core.vn.DialoguePresentationMode;
import com.jvn.core.vn.VnCharacter;
import com.jvn.core.vn.VnNode;
import com.jvn.core.vn.VnNodeType;
import com.jvn.core.vn.VnScenario;
import com.jvn.core.vn.VnState;
import com.jvn.core.vn.text.TextParser;
import com.jvn.core.vn.text.TextSpan;
import com.jvn.core.vn.ui.VnUiActionButtonSpec;
import com.jvn.core.vn.ui.VnUiLayoutSpec;
import com.jvn.fx.ui.AeroGlass;
import com.jvn.fx.ui.CanvasClips;
import com.jvn.fx.ui.FxTextMetrics;
import com.jvn.fx.ui.RenderedBoundsListener;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;

/** Draws dialogue as a text box, an NVL page or a speech bubble, and fades it in and out. */
final class VnDialogueRenderer {
  private static final String VAR_DIALOGUE_FADE_MS = "ui.dialogueFadeMs";
  private static final String VAR_DIALOGUE_UI = "ui.dialogueUi";
  private static final String VAR_DIALOGUE_STYLE = "ui.dialogueStyle";
  private static final String VAR_TEXT_BOX_ASSET = "ui.textBoxAsset";
  private static final String VAR_TEXT_BOX_ASSET_ENABLED = "ui.textBoxAssetEnabled";
  private static final String VAR_TEXT_BOX_BUTTONS = "ui.textBoxButtons";
  private static final String VAR_TEXT_BOX_BUTTONS_ENABLED = "ui.textBoxButtonsEnabled";

  private final GraphicsContext gc;
  private final FxTextMetrics textMetrics;
  private final VnStyledText styledText;
  private final Function<String, Image> loadImage;
  private final UnaryOperator<String> resolveText;
  private VnUiLayoutSpec layout;
  private VnUiAppearance ui;
  private List<VnUiActionButtonSpec> buttons = List.of();
  private RenderedBoundsListener boundsListener;

  // Set for each frame by beginFrame.
  private VnState state;
  private long animationTime;
  private double characterHeightFactor;
  private double characterBaselineY;
  private VnState fadeState;
  private DialogueLine fadeLine;
  private boolean fadeVisible;
  private double fadeAlpha;
  private double fadeFrom;
  private double fadeTarget;
  private long fadeStartedAtNanos;

  VnDialogueRenderer(GraphicsContext gc, FxTextMetrics textMetrics, VnStyledText styledText,
                     Function<String, Image> loadImage, UnaryOperator<String> resolveText) {
    this.gc = gc;
    this.textMetrics = textMetrics;
    this.styledText = styledText;
    this.loadImage = loadImage;
    this.resolveText = resolveText;
  }

  void setStyle(VnUiLayoutSpec layout, VnUiAppearance ui) {
    this.layout = layout;
    this.ui = ui;
  }

  void setRenderedBoundsListener(RenderedBoundsListener listener) {
    boundsListener = listener;
  }

  List<VnUiActionButtonSpec> getButtons() {
    return buttons;
  }

  void setButtons(List<VnUiActionButtonSpec> buttons) {
    this.buttons = buttons == null ? List.of() : List.copyOf(buttons);
  }

  void beginFrame(VnState state, DialogueLine displayedDialogue, boolean frozen, long animationTime,
                  double characterHeightFactor, double characterBaselineY) {
    this.state = state;
    this.animationTime = animationTime;
    this.characterHeightFactor = characterHeightFactor;
    this.characterBaselineY = characterBaselineY;
    boolean requestedVisible = state != null
        && !state.isUiHidden()
        && displayedDialogue != null;

    if (state != fadeState) {
      fadeState = state;
      fadeLine = requestedVisible ? displayedDialogue : null;
      fadeVisible = requestedVisible;
      fadeAlpha = 0.0;
      fadeFrom = fadeAlpha;
      fadeTarget = requestedVisible ? 1.0 : 0.0;
      fadeStartedAtNanos = System.nanoTime();
    } else if (requestedVisible != fadeVisible) {
      fadeVisible = requestedVisible;
      fadeFrom = fadeAlpha;
      fadeTarget = requestedVisible ? 1.0 : 0.0;
      fadeStartedAtNanos = System.nanoTime();
    }

    if (requestedVisible) {
      fadeLine = displayedDialogue;
    }
    if (frozen) {
      fadeFrom = fadeAlpha;
      fadeStartedAtNanos = System.nanoTime();
    } else {
      double durationMs = 500.0;
      Double configured = readDoubleVariable(state, VAR_DIALOGUE_FADE_MS);
      if (configured != null && Double.isFinite(configured)) {
        durationMs = Scalars.clampFinite(configured, 0.0, 10_000.0);
      }
      if (durationMs <= 0.0) {
        fadeAlpha = fadeTarget;
      } else {
        double elapsedMs = Math.max(0.0, (System.nanoTime() - fadeStartedAtNanos) / 1_000_000.0);
        double progress = Scalars.clampFinite(elapsedMs / durationMs, 0.0, 1.0);
        fadeAlpha = fadeFrom + (fadeTarget - fadeFrom) * progress;
      }
    }
    if (!requestedVisible && fadeAlpha <= 0.001) {
      fadeLine = null;
    }
  }

  /** The last line, while it fades out after the dialogue box is hidden; otherwise null. */
  DialogueLine fadingLine() {
    return fadeAlpha > 0.001 ? fadeLine : null;
  }

  void render(
      DialogueLine dialogue,
      VnState state,
      VnScenario scenario,
      double width,
      double height,
      int hoveredButtonIndex
  ) {
    if (dialogue == null || fadeAlpha <= 0.001) return;
    gc.save();
    gc.setGlobalAlpha(gc.getGlobalAlpha() * Scalars.clampFinite(fadeAlpha, 0.0, 1.0));
    renderDialogue(dialogue, state, scenario, width, height, hoveredButtonIndex);
    gc.restore();
  }

  void renderNvlHistory(VnState state, double width, double height) {
    renderNvlEntries(collectNvlEntries(state, null), width, height);
  }

  VnUiActionButtonSpec hoveredButton(VnState state, double width, double height, double mouseX, double mouseY) {
    int idx = hoveredButtonIndex(state, width, height, mouseX, mouseY);
    if (idx < 0 || idx >= buttons.size()) return null;
    return buttons.get(idx);
  }

  int hoveredButtonIndex(VnState state, double width, double height, double mouseX, double mouseY) {
    if (state == null || state.isUiHidden()) return -1;
    if (state.getDialoguePresentationMode() != DialoguePresentationMode.STANDARD) return -1;
    if (!shouldRenderTextBoxButtons(state)) return -1;
    if (buttons == null || buttons.isEmpty()) return -1;
    VnNode currentNode = state.getCurrentNode();
    if (currentNode == null || currentNode.getType() != VnNodeType.DIALOGUE) return -1;

    TextBoxGeometry textBox = computeTextBoxGeometry(width, height);
    for (int i = buttons.size() - 1; i >= 0; i--) {
      VnUiActionButtonSpec button = buttons.get(i);
      if (button == null || !button.enabled()) continue;
      VnButtonGeometry geometry = computeButtonGeometry(button, textBox, width, height);
      if (buttonContainsPoint(button, geometry, mouseX, mouseY)) return i;
    }
    return -1;
  }

  TextBoxGeometry computeTextBoxGeometry(double width, double height) {
    double textBoxX = Scalars.clampFinite(width * layout.textBoxX(), 0, width);
    double textBoxY = Scalars.clampFinite(height * layout.textBoxY(), 0, height);
    double maxBoxWidth = Math.max(1, width - textBoxX);
    double maxBoxHeight = Math.max(1, height - textBoxY);
    double textBoxWidth = Scalars.clampFinite(width * layout.textBoxWidth(), 1, maxBoxWidth);
    double textBoxHeight = Scalars.clampFinite(height * layout.textBoxHeight(), 1, maxBoxHeight);
    return new TextBoxGeometry(textBoxX, textBoxY, textBoxWidth, textBoxHeight);
  }

  private void renderDialogue(
      DialogueLine dialogue,
      VnState state,
      VnScenario scenario,
      double width,
      double height,
      int hoveredButtonIndex) {
    if (dialogue == null) return;
    DialoguePresentationMode mode = state == null ? DialoguePresentationMode.STANDARD : state.getDialoguePresentationMode();
    switch (mode) {
      case NVL -> renderNvlDialogue(dialogue, state, width, height);
      case BUBBLE -> renderBubbleDialogue(dialogue, state, scenario, width, height);
      default -> renderStandardDialogue(dialogue, state, width, height, hoveredButtonIndex);
    }
  }

  private void renderStandardDialogue(DialogueLine dialogue, VnState state, double width, double height, int hoveredButtonIndex) {
    if (dialogue == null) return;
    boolean defaultDialogueStyle = shouldUseDefaultDialogueUi(state) || shouldUseDefaultDialogueStyle(state);
    boolean glass = !defaultDialogueStyle && ui.glass;
    Color activeTextBoxFillColor = defaultDialogueStyle ? VnUiAppearance.TEXTBOX_COLOR : ui.textBoxFillColor;
    Color activeNameBoxFillColor = defaultDialogueStyle ? VnUiAppearance.NAME_BOX_COLOR : ui.nameBoxFillColor;
    Color activeNameTextFillColor = resolveSpeakerColor(
        dialogue,
        defaultDialogueStyle ? Color.web("#FFD78A") : ui.nameTextFillColor);
    Color activeDialogueTextFillColor = defaultDialogueStyle ? VnUiAppearance.TEXT_COLOR : ui.dialogueTextFillColor;
    double fscale = state == null ? 1.0 : state.getSettings().getUiFontScale();
    Font activeNameFont = defaultDialogueStyle
        ? Font.font(ui.interfaceFontFamily, FontWeight.BOLD, VnUiAppearance.DEFAULT_NAME_FONT_SIZE * fscale)
        : ui.nameFont;
    Font activeDialogueFont = defaultDialogueStyle
        ? Font.font(ui.interfaceFontFamily, FontWeight.NORMAL, VnUiAppearance.DEFAULT_DIALOGUE_FONT_SIZE * fscale)
        : ui.dialogueFont;
    double activeNameBoxOpacity = defaultDialogueStyle ? 1.0 : ui.nameBoxRenderOpacity;

    TextBoxGeometry textBox = computeTextBoxGeometry(width, height);
    double textBoxX = textBox.x();
    double textBoxY = textBox.y();
    double textBoxWidth = textBox.width();
    double textBoxHeight = textBox.height();
    if (boundsListener != null) boundsListener.accept("Dialogue box", textBoxX, textBoxY, textBoxWidth, textBoxHeight, 0, 0, width, height);

    // Draw text box background (asset if provided, otherwise default fill).
    String speakerName = resolveText.apply(dialogue.getSpeakerName());
    boolean hasSpeaker = speakerName != null && !speakerName.isEmpty();
    boolean useTextBoxAsset = shouldUseTextBoxAsset(state);
    Image activeTextBoxImage = useTextBoxAsset
        ? (hasSpeaker || ui.narrationTextBoxImage == null ? ui.textBoxImage : ui.narrationTextBoxImage)
        : null;
    boolean clipTextBox = useTextBoxAsset && hasPolygon(ui.textBoxBoundsPolygon);
    if (clipTextBox) {
      gc.save();
      clipToLocalPolygon(gc, ui.textBoxBoundsPolygon, textBoxX, textBoxY, textBoxWidth, textBoxHeight);
    }
    if (activeTextBoxImage != null) {
      gc.drawImage(activeTextBoxImage, textBoxX, textBoxY, textBoxWidth, textBoxHeight);
      if (ui.textBoxAssetOverlayOpacity > 0.001) {
        gc.setFill(withOpacity(activeTextBoxFillColor, ui.textBoxAssetOverlayOpacity));
        gc.fillRect(textBoxX, textBoxY, textBoxWidth, textBoxHeight);
      }
    } else if (glass) {
      AeroGlass.DIALOGUE.draw(gc, textBoxX, textBoxY, textBoxWidth, textBoxHeight, 14);
    } else {
      gc.setFill(activeTextBoxFillColor);
      gc.fillRect(textBoxX, textBoxY, textBoxWidth, textBoxHeight);
    }
    if (clipTextBox) gc.restore();

    // Draw name box if speaker exists
    if (hasSpeaker) {
      double nameBoxX = textBoxX + layout.nameBoxXOffset();
      double nameBoxY = textBoxY + layout.nameBoxYOffset();
      double nameBoxW;
      if (layout.nameBoxAutoWidth()) {
        double textW = textMetrics.width(speakerName, activeNameFont);
        nameBoxW = Math.max(textW + layout.nameTextXOffset() * 2, layout.nameBoxWidth());
      } else {
        nameBoxW = layout.nameBoxWidth();
      }
      double nameBoxH = layout.nameBoxHeight();
      if (boundsListener != null) boundsListener.accept("Speaker name", nameBoxX, nameBoxY, nameBoxW, nameBoxH, textBoxX, textBoxY, textBoxWidth, textBoxHeight);
      Image activeNameBoxImage = defaultDialogueStyle ? null : ui.nameBoxImage;
      boolean clipNameBox = !defaultDialogueStyle && hasPolygon(ui.nameBoxBoundsPolygon);
      if (clipNameBox) {
        gc.save();
        clipToLocalPolygon(gc, ui.nameBoxBoundsPolygon, nameBoxX, nameBoxY, nameBoxW, nameBoxH);
      }
      double prevAlpha = gc.getGlobalAlpha();
      if (activeNameBoxOpacity < 0.999) gc.setGlobalAlpha(prevAlpha * activeNameBoxOpacity);
      if (activeNameBoxImage != null) {
        gc.drawImage(activeNameBoxImage, nameBoxX, nameBoxY, nameBoxW, nameBoxH);
      } else if (glass) {
        AeroGlass.DIALOGUE.draw(gc, nameBoxX, nameBoxY, nameBoxW, nameBoxH, 7);
      } else {
        gc.setFill(activeNameBoxFillColor);
        gc.fillRect(nameBoxX, nameBoxY, nameBoxW, nameBoxH);
      }
      gc.setGlobalAlpha(prevAlpha);
      if (clipNameBox) gc.restore();

      gc.setFill(activeNameTextFillColor);
      gc.setFont(activeNameFont);
      double nameContentX = nameBoxX + layout.nameTextXOffset();
      double nameContentW = Math.max(0, nameBoxW - layout.nameTextXOffset() * 2);
      double nameTextW = textMetrics.width(speakerName, activeNameFont);
      double nameTextBaselineY = layout.nameTextYAlign() >= 0.0
          ? styledText.resolvePaddedTextBaselineY(
              nameBoxY,
              nameBoxH,
              layout.nameTextTopPadding(),
              layout.nameTextBottomPadding(),
              activeNameFont,
              layout.nameTextYAlign())
          : nameBoxY + layout.nameTextBaselineOffset();
      gc.fillText(
          speakerName,
          resolveAlignedTextX(nameContentX, nameContentW, nameTextW, ui.nameTextXAlign),
          nameTextBaselineY
      );
    }

    // Parse and render dialogue text with effects
    String fullText = resolveText.apply(dialogue.getText());
    List<TextSpan> spans = styledText.parse(fullText);
    int plainLength = TextParser.plainLength(fullText);
    int revealedLength = Math.min(state.getTextRevealProgress(), plainLength);

    double textX = textBoxX + layout.dialogueTextHorizontalPadding();
    double textTop = textBoxY + layout.dialogueTextTopPadding();
    double textWidth = Math.max(
        60,
        textBoxWidth - layout.dialogueTextHorizontalPadding() - layout.dialogueTextRightPadding());
    double textHeight = Math.max(
        20,
        textBoxHeight - layout.dialogueTextTopPadding() - layout.dialogueTextBottomPadding());
    double textBaselineY = textTop + textMetrics.ascent(activeDialogueFont);
    gc.save();
    if (!defaultDialogueStyle && hasPolygon(ui.dialogueTextBoundsPolygon)) {
      clipToLocalPolygon(gc, ui.dialogueTextBoundsPolygon, textX, textTop, textWidth, textHeight);
    } else {
      CanvasClips.clipRect(gc, textX, textTop, textWidth, textHeight);
    }
    List<VnStyledText.StyledLine> dialogueLines = styledText.layout(
        spans,
        revealedLength,
        textWidth,
        activeDialogueFont,
        activeDialogueTextFillColor);
    styledText.drawLines(
        dialogueLines,
        textX,
        textBaselineY,
        textWidth,
        ui.dialogueTextXAlign,
        activeDialogueFont,
        activeDialogueTextFillColor, animationTime);
    gc.restore();

    // Draw continue indicator if text is fully revealed
    if (revealedLength >= plainLength && state.isWaitingForInput()) {
      drawContinueIndicatorAfterText(
          dialogueLines,
          textX,
          textBaselineY,
          textWidth,
          ui.dialogueTextXAlign,
          activeDialogueFont,
          textBoxX + textBoxWidth - 30,
          textBoxY + textBoxHeight - 20);
    }

    renderTextBoxButtons(textBox, width, height, hoveredButtonIndex, state);
  }

  private void renderNvlDialogue(DialogueLine dialogue, VnState state, double width, double height) {
    renderNvlEntries(collectNvlEntries(state, dialogue), width, height);
  }

  private void renderNvlEntries(List<DialogueRenderEntry> entries, double width, double height) {
    if (entries == null || entries.isEmpty()) return;
    double panelX = Scalars.clampFinite(layout.nvlX() * width, 0.0, width);
    double panelY = Scalars.clampFinite(layout.nvlY() * height, 0.0, height);
    double panelW = Scalars.clampFinite(layout.nvlWidth() * width, 120.0, width - panelX);
    double panelH = Scalars.clampFinite(layout.nvlHeight() * height, 80.0, height - panelY);
    if (boundsListener != null) boundsListener.accept("NVL panel", panelX, panelY, panelW, panelH, 0, 0, width, height);
    double pad = layout.nvlPadding();
    double speakerW = Math.max(40.0, layout.nvlSpeakerWidth());
    double entryGap = Math.max(0.0, layout.nvlEntryGap());
    double bodyGap = 16.0;

    if (ui.glass && ui.nvlPanelImage == null) {
      AeroGlass.DIALOGUE.draw(gc, panelX, panelY, panelW, panelH, 18);
    } else {
      drawPanel(ui.nvlPanelImage, ui.nvlPanelFillColor, ui.nvlPanelOpacity, panelX, panelY, panelW, panelH, 18.0, null, 0.0);
    }

    gc.save();
    CanvasClips.clipRect(gc, panelX, panelY, panelW, panelH);

    double y = panelY + pad + ui.nameFont.getSize();
    double textX = panelX + pad + speakerW + bodyGap;
    double textWidth = Math.max(80.0, panelW - pad * 2 - speakerW - bodyGap);
    double speakerX = panelX + pad;

    for (DialogueRenderEntry entry : lastFittingEntries(entries, panelH - pad, textWidth, entryGap)) {
      if (y > panelY + panelH) break;
      String speaker = entry.speaker() == null ? "" : entry.speaker();
      gc.setFill(parseColor(entry.speakerColor(), ui.nvlSpeakerTextFillColor));
      gc.setFont(ui.nameFont);
      gc.fillText(truncateText(speaker, Math.max(20.0, speakerW - 8.0), ui.nameFont), speakerX, y);

      String text = entry.text() == null ? "" : entry.text();
      List<TextSpan> spans = styledText.parse(text);
      int revealed = Math.min(entry.revealedChars(), TextParser.plainLength(text));
      double bodyTop = y;
      styledText.draw(spans, revealed, textX, bodyTop, textWidth, 0.0, ui.dialogueFont, ui.nvlTextFillColor, animationTime);
      double bodyHeight = styledText.measureHeight(spans, revealed, textWidth, ui.dialogueFont, ui.nvlTextFillColor);
      y += nvlEntryHeight(bodyHeight) + entryGap;
    }

    gc.restore();
  }

  /** Leaves out the oldest entries that would push the newest one out of the panel. */
  private List<DialogueRenderEntry> lastFittingEntries(
      List<DialogueRenderEntry> entries, double height, double textWidth, double entryGap) {
    int first = entries.size() - 1;
    double used = 0.0;
    for (int i = first; i >= 0; i--) {
      // Measure the whole text, so that entries don't disappear while the newest one is still being typed.
      String text = entries.get(i).text() == null ? "" : entries.get(i).text();
      used += nvlEntryHeight(styledText.measureHeight(
          styledText.parse(text), TextParser.plainLength(text), textWidth, ui.dialogueFont, ui.nvlTextFillColor));
      if (used > height) break;
      first = i;
      used += entryGap;
    }
    return entries.subList(first, entries.size());
  }

  private double nvlEntryHeight(double bodyHeight) {
    return Math.max(ui.nameFont.getSize() * 1.2, bodyHeight);
  }

  private List<DialogueRenderEntry> collectNvlEntries(VnState state, DialogueLine currentDialogue) {
    List<DialogueRenderEntry> entries = new ArrayList<>();
    if (state == null) return entries;
    List<com.jvn.core.vn.VnHistory.HistoryEntry> historyEntries = state.getHistory().getEntries();
    int maxEntries = Math.max(1, layout.nvlMaxEntries());
    int start = Math.max(0, historyEntries.size() - maxEntries);
    for (int i = start; i < historyEntries.size(); i++) {
      var entry = historyEntries.get(i);
      String text = entry.getText() == null ? "" : entry.getText();
      entries.add(new DialogueRenderEntry(
          entry.getSpeaker(),
          entry.getSpeakerColor(),
          text,
          TextParser.plainLength(text)));
    }
    if (currentDialogue != null && !entries.isEmpty()) {
      String text = resolveText.apply(currentDialogue.getText());
      entries.set(entries.size() - 1, new DialogueRenderEntry(
          resolveText.apply(currentDialogue.getSpeakerName()),
          currentDialogue.getSpeakerColor(),
          text,
          Math.min(state.getTextRevealProgress(), TextParser.plainLength(text))));
    }
    return entries;
  }

  private void renderBubbleDialogue(
      DialogueLine dialogue,
      VnState state,
      VnScenario scenario,
      double width,
      double height) {
    if (dialogue == null) return;
    String speaker = resolveText.apply(dialogue.getSpeakerName());
    String fullText = resolveText.apply(dialogue.getText());
    List<TextSpan> spans = styledText.parse(fullText);
    int revealedChars = Math.min(state.getTextRevealProgress(), TextParser.plainLength(fullText));

    BubbleGeometry bubble = resolveBubbleGeometry(
        dialogue, state, scenario, width, height, speaker, spans, revealedChars);
    if (boundsListener != null) boundsListener.accept("Bubble", bubble.x(), bubble.y(), bubble.width(), bubble.height(), 0, 0, width, height);
    drawBubblePanel(bubble);

    double pad = layout.bubbleTextPadding();
    double textX = bubble.x() + pad;
    double contentWidth = Math.max(80.0, bubble.width() - pad * 2);
    double y = bubble.y() + pad + ui.nameFont.getSize();
    if (speaker != null && !speaker.isBlank()) {
      gc.setFill(resolveSpeakerColor(dialogue, ui.bubbleSpeakerTextFillColor));
      gc.setFont(ui.nameFont);
      gc.fillText(speaker, textX, y);
      y += ui.nameFont.getSize() * 0.95;
    }
    styledText.draw(spans, revealedChars, textX, y, contentWidth, 0.0, ui.dialogueFont, ui.bubbleTextFillColor, animationTime);

    if (revealedChars >= TextParser.plainLength(fullText) && state.isWaitingForInput()) {
      double indicatorY = bubble.tailOnTop() ? bubble.y() + bubble.height() - 14.0 : bubble.y() + bubble.height() - 18.0;
      drawContinueIndicator(bubble.x() + bubble.width() - 24.0, indicatorY);
    }
  }

  private BubbleGeometry resolveBubbleGeometry(
      DialogueLine dialogue,
      VnState state,
      VnScenario scenario,
      double width,
      double height,
      String speaker,
      List<TextSpan> spans,
      int revealedChars
  ) {
    double maxWidth = Scalars.clampFinite(width * layout.bubbleWidthFactor(), 180.0, Math.min(width - 32.0, 620.0));
    double pad = layout.bubbleTextPadding();
    double contentWidth = Math.max(120.0, maxWidth - pad * 2);
    double textHeight = styledText.measureHeight(spans, revealedChars, contentWidth, ui.dialogueFont, ui.bubbleTextFillColor);
    double speakerHeight = (speaker == null || speaker.isBlank()) ? 0.0 : ui.nameFont.getSize() * 1.15;
    double bubbleH = Math.max(layout.bubbleMinHeight(), pad * 2 + textHeight + speakerHeight);
    double tailSize = layout.bubbleTailSize();

    double anchorX = width * 0.5;
    double anchorY = height * 0.58;
    String characterId = dialogue.getCharacterId();
    VnCharacter dialogueCharacter = scenario == null || characterId == null
        ? null
        : scenario.getCharacter(characterId);
    double dialogueCharacterScale = characterScale(dialogueCharacter);
    if (characterId != null && !characterId.isBlank()) {
      BubbleAnchor pref = state.getBubbleAnchorPreference(characterId);
      if (pref != BubbleAnchor.AUTO) {
        anchorX = switch (pref) {
          case LEFT -> width * 0.25;
          case CENTER -> width * 0.50;
          case RIGHT -> width * 0.75;
          default -> anchorX;
        };
      } else {
        CharacterPosition position = state.getCharacterPosition(characterId);
        VnState.CharacterVisual visual = null;
        VnState.TimelineDisplacement displacement = state.getSettledTimelineDisplacement(characterId);
        if (position == null) {
          VnState.DetachedCharacterSlot detached = state.getDetachedCharacter(characterId);
          if (detached != null) {
            position = detached.getBasePosition();
            visual = detached.getVisual();
          }
        }
        if (position == null) position = state.getCharacterDefinedPosition(characterId);
        if (position == null) position = dialogue.getPosition();
        if (position != null) {
          anchorX = width * position.getXFraction();
          double spriteHeight = height * characterHeightFactor * dialogueCharacterScale;
          double topY = position.computeScreenY(height, spriteHeight, characterBaselineY);
          if (visual == null) visual = state.getCharacterVisual(position);
          if (visual != null) {
            anchorX += visual.getOffsetX()
                + visual.getSlideDistance(position, place -> width * place.getXFraction());
            topY += visual.getOffsetY() + visual.getSlideDistance(
                position, place -> place.computeScreenY(height, spriteHeight, characterBaselineY));
            VnState.TimelineTransform before = visual.getSlideTransform();
            if (before != null) {
              anchorX += before.getX();
              topY += before.getY();
            }
          }
          if (displacement != null) {
            if (displacement.hasX() && (visual == null || !visual.isOffsetX())) {
              anchorX += displacement.getX();
            }
            if (displacement.hasY() && (visual == null || !visual.isOffsetY())) {
              topY += displacement.getY();
            }
          }
          anchorY = topY + spriteHeight * 0.22;
        }
      }
      anchorX += state.getBubbleOffsetXPreference(characterId);
      anchorY += state.getBubbleOffsetYPreference(characterId);
    } else if (dialogue.getPosition() != null) {
      anchorX = width * dialogue.getPosition().getXFraction();
      double spriteHeight = height * characterHeightFactor * dialogueCharacterScale;
      anchorY = dialogue.getPosition().computeScreenY(height, spriteHeight, characterBaselineY) + spriteHeight * 0.22;
    }

    double bubbleX = Scalars.clampFinite(anchorX - maxWidth / 2.0, 16.0, Math.max(16.0, width - maxWidth - 16.0));
    double bubbleY = anchorY - bubbleH - tailSize - layout.bubbleYOffset();
    boolean tailOnTop = false;
    if (bubbleY < 16.0) {
      bubbleY = anchorY + tailSize + Math.max(8.0, layout.bubbleYOffset() * 0.35);
      tailOnTop = true;
    }
    bubbleY = Scalars.clampFinite(bubbleY, 16.0, Math.max(16.0, height - bubbleH - 16.0));
    return new BubbleGeometry(bubbleX, bubbleY, maxWidth, bubbleH, anchorX, anchorY, tailSize, tailOnTop);
  }

  private void drawBubblePanel(BubbleGeometry bubble) {
    if (bubble == null) return;
    boolean glass = ui.glass && ui.bubbleImage == null;
    if (glass) {
      AeroGlass.DIALOGUE.draw(gc, bubble.x(), bubble.y(), bubble.width(), bubble.height(), ui.bubbleCornerRadius);
    } else {
      drawPanel(
        ui.bubbleImage,
        ui.bubbleFillColor,
        ui.bubbleOpacity,
        bubble.x(),
        bubble.y(),
        bubble.width(),
        bubble.height(),
        ui.bubbleCornerRadius,
        ui.bubbleBorderFillColor,
        ui.bubbleBorderWidth
      );
    }

    double tailHalf = bubble.tailSize() * 0.58;
    double tailCenter = Scalars.clampFinite(
        bubble.anchorX(),
        bubble.x() + bubble.tailSize(),
        bubble.x() + bubble.width() - bubble.tailSize());
    double baseY = bubble.tailOnTop() ? bubble.y() : bubble.y() + bubble.height();
    double tipY = bubble.anchorY();
    double[] xs = new double[] {tailCenter - tailHalf, tailCenter + tailHalf, bubble.anchorX()};
    double[] ys = bubble.tailOnTop()
        ? new double[] {baseY, baseY, tipY}
        : new double[] {baseY, baseY, tipY};
    gc.setFill(glass ? Color.rgb(24, 53, 84, .85) : withOpacity(ui.bubbleFillColor, ui.bubbleOpacity));
    gc.fillPolygon(xs, ys, 3);
    gc.setStroke(glass ? Color.rgb(51, 103, 148, .92) : ui.bubbleBorderFillColor);
    gc.setLineWidth(ui.bubbleBorderWidth);
    gc.strokePolygon(xs, ys, 3);
  }

  private void drawPanel(
      Image asset,
      Color fillColor,
      double opacity,
      double x,
      double y,
      double width,
      double height,
      double radius,
      Color borderColor,
      double borderWidth
  ) {
    double prevAlpha = gc.getGlobalAlpha();
    gc.setGlobalAlpha(prevAlpha * Scalars.clampFinite(opacity, 0.0, 1.0));
    if (asset != null) {
      gc.drawImage(asset, x, y, width, height);
    } else {
      gc.setFill(fillColor);
      gc.fillRoundRect(x, y, width, height, radius, radius);
    }
    gc.setGlobalAlpha(prevAlpha);
    if (borderColor != null && borderWidth > 0.0) {
      gc.setStroke(borderColor);
      gc.setLineWidth(borderWidth);
      gc.strokeRoundRect(x, y, width, height, radius, radius);
    }
  }

  private void renderTextBoxButtons(TextBoxGeometry textBox, double viewportWidth, double viewportHeight, int hoveredButtonIndex, VnState state) {
    if (!shouldRenderTextBoxButtons(state)) return;
    if (buttons == null || buttons.isEmpty()) return;
    for (int i = 0; i < buttons.size(); i++) {
      VnUiActionButtonSpec button = buttons.get(i);
      if (button == null) continue;
      VnButtonGeometry geometry = computeButtonGeometry(button, textBox, viewportWidth, viewportHeight);
      if (boundsListener != null) boundsListener.accept("Button · " + button.id(), geometry.x(), geometry.y(), geometry.width(), geometry.height(),
          button.viewportSpace() ? 0 : textBox.x(), button.viewportSpace() ? 0 : textBox.y(),
          button.viewportSpace() ? viewportWidth : textBox.width(), button.viewportSpace() ? viewportHeight : textBox.height());
      boolean hovered = i == hoveredButtonIndex;
      boolean enabled = button.enabled();

      Image asset = TextValues.firstNonBlank(button.assetPath(), null) != null ? loadImage.apply(button.assetPath()) : null;
      Image hoverAsset = TextValues.firstNonBlank(button.hoverAssetPath(), null) != null ? loadImage.apply(button.hoverAssetPath()) : asset;
      Image disabledAsset = TextValues.firstNonBlank(button.disabledAssetPath(), null) != null ? loadImage.apply(button.disabledAssetPath()) : asset;
      Image drawAsset = !enabled
          ? firstNonNull(disabledAsset, asset)
          : (hovered ? firstNonNull(hoverAsset, asset) : asset);
      boolean imageBacked = drawAsset != null;
      List<BoundsPointCodec.Point> buttonPolygon = parseBoundsPoints(button.boundsPoints());
      boolean clipButton = hasPolygon(buttonPolygon);
      if (imageBacked) {
        if (clipButton) {
          gc.save();
          clipToLocalPolygon(gc, buttonPolygon, geometry.x(), geometry.y(), geometry.width(), geometry.height());
        }
        if (!enabled) gc.setGlobalAlpha(0.55);
        gc.drawImage(drawAsset, geometry.x(), geometry.y(), geometry.width(), geometry.height());
        gc.setGlobalAlpha(1.0);
        if (clipButton) gc.restore();
      } else {
        Color fill = !enabled
            ? Color.rgb(38, 40, 48, 0.7)
            : (hovered ? Color.rgb(90, 120, 180, 0.8) : Color.rgb(32, 36, 46, 0.78));
        if (clipButton) {
          gc.save();
          clipToLocalPolygon(gc, buttonPolygon, geometry.x(), geometry.y(), geometry.width(), geometry.height());
          gc.setFill(fill);
          gc.fillRect(geometry.x(), geometry.y(), geometry.width(), geometry.height());
          gc.restore();
        } else {
          gc.setFill(fill);
          gc.fillRoundRect(geometry.x(), geometry.y(), geometry.width(), geometry.height(), 8, 8);
        }
        gc.setStroke(!enabled
            ? Color.rgb(120, 125, 136, 0.75)
            : (hovered ? Color.rgb(170, 210, 255, 0.95) : Color.rgb(120, 135, 170, 0.82)));
        gc.setLineWidth(hovered ? 2.0 : 1.2);
        if (clipButton) {
          strokeLocalPolygon(gc, buttonPolygon, geometry.x(), geometry.y(), geometry.width(), geometry.height());
        } else {
          gc.strokeRoundRect(geometry.x(), geometry.y(), geometry.width(), geometry.height(), 8, 8);
        }

        gc.setFill(!enabled ? Color.rgb(172, 176, 188, 0.75) : (hovered ? Color.rgb(245, 252, 255) : Color.rgb(225, 232, 246)));
        gc.setFont(Font.font(ui.choiceFont.getFamily(), FontWeight.BOLD, Scalars.clampFinite(geometry.height() * 0.42, 10, 18)));
        String label = button.label() == null || button.label().isBlank() ? button.id() : button.label();
        double textW = textMetrics.width(label, gc.getFont());
        double textX = geometry.x() + Math.max(8, (geometry.width() - textW) / 2.0);
        double textY = geometry.y() + geometry.height() * 0.64;
        gc.fillText(label, textX, textY);
      }
    }
  }

  private boolean buttonContainsPoint(VnUiActionButtonSpec button, VnButtonGeometry geometry, double mouseX, double mouseY) {
    if (button == null || geometry == null) return false;
    String raw = button.boundsPoints();
    if (raw != null && !raw.isBlank()) {
      List<BoundsPointCodec.Point> points = BoundsPointCodec.parse(raw);
      if (points.size() >= 3) {
        return BoundsPointCodec.containsInRect(
            points,
            geometry.x(),
            geometry.y(),
            geometry.width(),
            geometry.height(),
            mouseX,
            mouseY
        );
      }
    }
    return geometry.contains(mouseX, mouseY);
  }

  private VnButtonGeometry computeButtonGeometry(
      VnUiActionButtonSpec button,
      TextBoxGeometry textBox,
      double viewportWidth,
      double viewportHeight
  ) {
    double baseX = button.viewportSpace() ? 0.0 : textBox.x();
    double baseY = button.viewportSpace() ? 0.0 : textBox.y();
    double baseW = button.viewportSpace() ? Math.max(1.0, viewportWidth) : textBox.width();
    double baseH = button.viewportSpace() ? Math.max(1.0, viewportHeight) : textBox.height();
    double x = baseX + baseW * button.x();
    double y = baseY + baseH * button.y();
    double width = Math.max(8, baseW * button.width());
    double height = Math.max(8, baseH * button.height());
    return new VnButtonGeometry(x, y, width, height);
  }

  private void drawContinueIndicatorAfterText(
      List<VnStyledText.StyledLine> lines,
      double startX,
      double startY,
      double maxWidth,
      double xAlign,
      Font baseFont,
      double fallbackX,
      double fallbackY
  ) {
    if (usesSpinningArrow() || ui.continueIndicatorImage == null || lines == null || lines.isEmpty()) {
      drawContinueIndicator(fallbackX, fallbackY);
      return;
    }

    VnStyledText.StyledLine lastLine = lines.get(lines.size() - 1);
    double lineHeight = lineHeight(baseFont);
    double lineX = resolveAlignedTextX(startX, maxWidth, lastLine.width(), xAlign);
    double imageWidth = ui.continueIndicatorImage.getWidth();
    double imageHeight = ui.continueIndicatorImage.getHeight();
    double x = lineX + lastLine.width() + 4.0;
    double y = startY + (lines.size() - 1) * lineHeight - imageHeight + baseFont.getSize() * 0.42;
    if (x + imageWidth > startX + maxWidth) {
      x = startX + maxWidth - imageWidth;
      y += lineHeight;
    }
    gc.drawImage(ui.continueIndicatorImage, x, y, imageWidth, imageHeight);
  }

  private void drawContinueIndicator(double x, double y) {
    if (usesSpinningArrow()) {
      SpinningArrow.draw(gc, x, y, animationTime, Boolean.TRUE.equals(readBooleanVariable(state, "ui.reduceMotion")));
      return;
    }
    // Bounce animation: offset Y by sine wave
    double bounce = Math.sin(animationTime * 0.005) * 4;
    double animY = y + bounce;
    
    gc.setFill(VnUiAppearance.TEXT_COLOR);
    gc.fillPolygon(
      new double[]{x, x + 10, x + 5},
      new double[]{animY, animY, animY + 10},
      3
    );
  }

  private boolean usesSpinningArrow() {
    return "spinning_arrow".equalsIgnoreCase(readStringVariable(state, "ui.continueIndicator"));
  }

  private boolean shouldUseDefaultDialogueUi(VnState state) {
    return disablesCustomDialogueUi(readStringVariable(state, VAR_DIALOGUE_UI));
  }

  private boolean shouldUseDefaultDialogueStyle(VnState state) {
    return shouldUseDefaultDialogueUi(state)
        || disablesCustomDialogueUi(readStringVariable(state, VAR_DIALOGUE_STYLE));
  }

  private boolean shouldUseTextBoxAsset(VnState state) {
    if (shouldUseDefaultDialogueUi(state)) return false;
    Boolean enabled = readBooleanVariable(state, VAR_TEXT_BOX_ASSET_ENABLED);
    if (enabled != null) return enabled;

    String mode = readStringVariable(state, VAR_TEXT_BOX_ASSET);
    if (mode == null) return true;
    String normalized = mode.trim().toLowerCase(Locale.ROOT);
    return switch (normalized) {
      case "default", "builtin", "built-in", "solid", "fill", "none", "off", "false", "0", "no" -> false;
      default -> true;
    };
  }

  private boolean shouldRenderTextBoxButtons(VnState state) {
    if (shouldUseDefaultDialogueUi(state)) return false;
    Boolean enabled = readBooleanVariable(state, VAR_TEXT_BOX_BUTTONS_ENABLED);
    if (enabled != null) return enabled;
    String mode = readStringVariable(state, VAR_TEXT_BOX_BUTTONS);
    if (mode == null) return true;
    return !disablesCustomDialogueUi(mode);
  }

  private boolean disablesCustomDialogueUi(String raw) {
    if (raw == null || raw.isBlank()) return false;
    String normalized = raw.trim().toLowerCase(Locale.ROOT);
    return switch (normalized) {
      case "default", "builtin", "built-in", "solid", "fill", "plain", "none", "off", "false", "0", "no" -> true;
      default -> false;
    };
  }

  private Color resolveSpeakerColor(DialogueLine dialogue, Color fallback) {
    if (dialogue == null) return fallback;
    return parseColor(dialogue.getSpeakerColor(), fallback);
  }

  private String truncateText(String text, double maxWidth, Font font) {
    if (text == null) return "";
    if (textMetrics.width(text, font) <= maxWidth) return text;
    String ellipsis = "...";
    double ellipsisWidth = textMetrics.width(ellipsis, font);
    int[] ends = TextCharacters.boundaries(text);
    for (int i = ends.length - 1; i > 0; i--) {
      String base = text.substring(0, ends[i]);
      if (textMetrics.width(base, font) + ellipsisWidth <= maxWidth) {
        return base + ellipsis;
      }
    }
    return ellipsis;
  }

  private static Image firstNonNull(Image primary, Image fallback) {
    return primary != null ? primary : fallback;
  }

  private static Color withOpacity(Color base, double opacity) {
    if (base == null) base = Color.BLACK;
    double clamped = opacity;
    if (Double.isNaN(clamped) || Double.isInfinite(clamped)) clamped = 0.0;
    if (clamped < 0.0) clamped = 0.0;
    if (clamped > 1.0) clamped = 1.0;
    return Color.color(base.getRed(), base.getGreen(), base.getBlue(), clamped);
  }

  private record DialogueRenderEntry(
      String speaker,
      String speakerColor,
      String text,
      int revealedChars
  ) {}

  private record BubbleGeometry(
      double x,
      double y,
      double width,
      double height,
      double anchorX,
      double anchorY,
      double tailSize,
      boolean tailOnTop
  ) {}

  record TextBoxGeometry(double x, double y, double width, double height) {}
}
