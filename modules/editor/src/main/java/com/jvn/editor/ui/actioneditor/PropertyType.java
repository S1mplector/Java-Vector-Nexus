package com.jvn.editor.ui.actioneditor;

/**
 * The built-in properties that Puppeteer can animate, of either an entity or the camera.
 *
 * <p>The matrix, blur, brightness and depth of field properties have no fixed place in timeline code. They are
 * written as custom properties with a key such as {@code effect.blur}, and {@link #fromTimelineCustomKey}
 * recognizes them again. Other custom properties have no constant here and are stored in {@link EntityTrack} by
 * their key.
 */
public enum PropertyType {
    X("x", "Position X"),
    Y("y", "Position Y"),
    Z("z", "Depth"),
    PIVOT_X("pivotX", "Pivot X"),
    PIVOT_Y("pivotY", "Pivot Y"),
    ROTATION("rotation", "Rotation"),
    SCALE_X("scaleX", "Scale X"),
    SCALE_Y("scaleY", "Scale Y"),
    MIRROR_X("mirrorX", "Mirror X"),
    ALPHA("alpha", "Opacity"),
    VISIBILITY("visible", "Visible"),
    MATRIX_MXX("matrixMxx", "Matrix MXX", "matrix.mxx"),
    MATRIX_MXY("matrixMxy", "Matrix MXY", "matrix.mxy"),
    MATRIX_MYX("matrixMyx", "Matrix MYX", "matrix.myx"),
    MATRIX_MYY("matrixMyy", "Matrix MYY", "matrix.myy"),
    MATRIX_TX("matrixTx", "Matrix TX", "matrix.tx"),
    MATRIX_TY("matrixTy", "Matrix TY", "matrix.ty"),
    BLUR("blur", "Blur", "effect.blur"),
    BRIGHTNESS("brightness", "Brightness", "effect.brightness"),
    CAMERA_X("cameraX", "Camera X"),
    CAMERA_Y("cameraY", "Camera Y"),
    CAMERA_ZOOM("cameraZoom", "Camera Zoom"),
    CAMERA_DOF_FOCUS("cameraDofFocus", "DOF Focus", "dof.focus"),
    CAMERA_DOF_STRENGTH("cameraDofStrength", "DOF Strength", "dof.strength"),
    CAMERA_DOF_MAX_BLUR("cameraDofMaxBlur", "DOF Max Blur", "dof.maxBlur");

    private final String code;
    private final String displayName;
    private final String timelineCustomKey;

    /** Creates a property that timelines know by itself. */
    PropertyType(String code, String displayName) {
        this(code, displayName, null);
    }

    /**
     * Creates a property.
     *
     * @param code name in code
     * @param displayName name shown to the user
     * @param timelineCustomKey key of the custom property that stands for it in timelines, or {@code null}
     */
    PropertyType(String code, String displayName, String timelineCustomKey) {
        this.code = code;
        this.displayName = displayName;
        this.timelineCustomKey = timelineCustomKey;
    }

    /** Returns the property's name in code, such as {@code scaleX}. */
    public String getCode() { return code; }
    /** Returns the name shown to the user. */
    public String getDisplayName() { return displayName; }
    /**
     * Returns the key, such as {@code effect.blur}, of a property that timelines treat as a custom one, or
     * {@code null} for other properties.
     */
    public String getTimelineCustomKey() { return timelineCustomKey; }
    /** Returns whether timelines treat this as a custom property. */
    public boolean isTimelineCustomProperty() { return timelineCustomKey != null && !timelineCustomKey.isBlank(); }

    /** Returns whether the property belongs to an entity. */
    public boolean isEntityProperty() {
        return this == X || this == Y || this == Z || this == PIVOT_X || this == PIVOT_Y || this == ROTATION ||
               this == SCALE_X || this == SCALE_Y || this == MIRROR_X || this == ALPHA || this == VISIBILITY ||
               this == MATRIX_MXX || this == MATRIX_MXY || this == MATRIX_MYX || this == MATRIX_MYY ||
               this == MATRIX_TX || this == MATRIX_TY || this == BLUR || this == BRIGHTNESS;
    }

    /** Returns whether the property belongs to the camera. */
    public boolean isCameraProperty() {
        return this == CAMERA_X || this == CAMERA_Y || this == CAMERA_ZOOM
            || this == CAMERA_DOF_FOCUS || this == CAMERA_DOF_STRENGTH || this == CAMERA_DOF_MAX_BLUR;
    }

    /**
     * Returns the value that the property has without keyframes: 1 for scale, opacity, visibility, zoom and
     * brightness, 0.5 for the pivot and 0 for most others.
     */
    public double getDefaultValue() {
        return switch (this) {
            case SCALE_X, SCALE_Y, ALPHA, VISIBILITY, CAMERA_ZOOM, MATRIX_MXX, MATRIX_MYY, BRIGHTNESS -> 1.0;
            case PIVOT_X, PIVOT_Y -> 0.5;
            default -> 0.0;
        };
    }

    /**
     * Returns the property with a custom key, or {@code null} if there is none. {@code effect.exposure} also
     * means {@link #BRIGHTNESS}.
     */
    public static PropertyType fromTimelineCustomKey(String key) {
        if (key == null || key.isBlank()) return null;
        key = key.trim();
        if ("effect.exposure".equals(key)) return BRIGHTNESS;
        for (PropertyType property : values()) {
            if (key.equals(property.timelineCustomKey)) return property;
        }
        return null;
    }
}
