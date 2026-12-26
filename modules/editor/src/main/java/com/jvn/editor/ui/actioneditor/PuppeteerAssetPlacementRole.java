package com.jvn.editor.ui.actioneditor;

/** What an image dropped onto Puppeteer's stage is used for. */
enum PuppeteerAssetPlacementRole {
    BACKGROUND("Background", -1000.0),
    CHARACTER("Character", 0.0),
    PROP("Prop", 100.0);

    private final String displayName;
    private final double defaultZ;

    PuppeteerAssetPlacementRole(String displayName, double defaultZ) {
        this.displayName = displayName;
        this.defaultZ = defaultZ;
    }

    /** Returns the name shown to the user. */
    String displayName() {
        return displayName;
    }

    /** Returns the depth given to new images. Backgrounds are behind characters, and props in front of them. */
    double defaultZ() {
        return defaultZ;
    }
}
