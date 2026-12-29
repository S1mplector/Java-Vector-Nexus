package com.jvn.editor.ui.actioneditor;

/**
 * One image layer of a character's expression.
 *
 * @param layerId name of the layer within the character
 * @param path path of the image
 */
record ExpressionLayerSpec(String layerId, String path) {}
