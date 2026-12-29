package com.jvn.core.vn;

/**
 * One option of a choice menu, with its text and where it leads.
 *
 * <p>A choice can be unavailable for two reasons: it is disabled, or its condition is false.
 * {@link VnState#isChoiceAvailable} checks both. An unavailable choice stays in the list, so indexes don't
 * depend on the story's variables.
 *
 * <p>Instances don't change.
 */
public class Choice {
  private final String text;
  private final String targetLabel;
  private final boolean enabled;
  private final String condition;

  private Choice(Builder builder) {
    this.text = builder.text;
    this.targetLabel = builder.targetLabel;
    this.enabled = builder.enabled;
    this.condition = builder.condition;
  }

  /** Returns the text as written in the script, before translation and before variables are filled in. */
  public String getText() { return text; }
  /** Returns the label where the story continues, or {@code null} to go on with the next step. */
  public String getTargetLabel() { return targetLabel; }
  /**
   * Returns whether the choice can be picked at all. This doesn't consider the condition; see
   * {@link VnState#isChoiceAvailable}.
   */
  public boolean isEnabled() { return enabled; }
  /**
   * Returns the condition for {@link VnConditionEvaluator}, or {@code null} if there is none. It is calculated
   * each time the choice is checked, with the variables at that time.
   */
  public String getCondition() { return condition; }

  /** Starts a choice that is enabled and has an empty text, no target and no condition. */
  public static Builder builder() { return new Builder(); }

  /** Collects the settings of a choice. Without a target label, the story goes on after the choice. */
  public static class Builder {
    private String text = "";
    private String targetLabel = null;
    private boolean enabled = true;
    private String condition = null;

    public Builder text(String text) { this.text = text; return this; }
    /** Sets the label where the story continues. {@code null} means the next step. */
    public Builder targetLabel(String label) { this.targetLabel = label; return this; }
    /** Sets whether the choice can be picked. It is by default. */
    public Builder enabled(boolean enabled) { this.enabled = enabled; return this; }
    /**
     * Sets the condition under which the choice can be picked. Blank means always. An invalid condition makes
     * it unavailable.
     */
    public Builder condition(String condition) { this.condition = condition; return this; }
    public Choice build() { return new Choice(this); }
  }
}
