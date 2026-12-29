package com.jvn.android;

import com.jvn.render.RenderSurface;

/**
 * The part of the Android screen that a game draws on.
 *
 * <p>This is part of the Android scaffold. The size of the display and its view would come from the native
 * methods below, which have no implementation yet, so creating a surface fails with an
 * {@link UnsatisfiedLinkError}. The size is meant to be read once and doesn't follow later changes such as
 * turning the device.
 */
public class AndroidRenderSurface implements RenderSurface {

  private final Object context; // android.content.Context
  private final Object surfaceView; // android.view.SurfaceView
  private final Object surfaceHolder; // android.view.SurfaceHolder
  private double cachedWidth;
  private double cachedHeight;
  private double pixelScale = 1.0;
  private boolean valid = true;

  /**
   * Creates the view and reads the size and pixel density of the display.
   *
   * @param context Android's {@code android.content.Context}
   */
  public AndroidRenderSurface(Object context) {
    this.context = context;
    this.surfaceView = createSurfaceView(context);
    this.surfaceHolder = getSurfaceHolder(surfaceView);
    this.cachedWidth = getDisplayWidth(context);
    this.cachedHeight = getDisplayHeight(context);
    this.pixelScale = getDevicePixelRatio(context);
  }

  @Override
  public double getWidth() {
    return cachedWidth;
  }

  @Override
  public double getHeight() {
    return cachedHeight;
  }

  @Override
  public double getPixelScale() {
    return pixelScale;
  }

  @Override
  public void present() {
    // Canvas drawing is done directly; surface compositor handles presentation
  }

  @Override
  public boolean isValid() {
    return valid && surfaceHolder != null;
  }

  @Override
  public void dispose() {
    valid = false;
  }

  /**
   * Get the underlying SurfaceHolder (for native Android rendering).
   */
  public Object getSurfaceHolder() {
    return surfaceHolder;
  }

  /**
   * Get the underlying SurfaceView.
   */
  public Object getSurfaceView() {
    return surfaceView;
  }

  // Android interop methods (placeholders for JNI/reflection-based access)
  private static native Object createSurfaceView(Object context) /*-{
    // Would use reflection to create android.view.SurfaceView
    return null;
  }-*/;

  /** Placeholder for getting the {@code SurfaceHolder} of a view. */
  private static native Object getSurfaceHolder(Object surfaceView) /*-{
    // Would use reflection to call getHolder() on SurfaceView
    return null;
  }-*/;

  /** Placeholder for reading the width of the display. */
  private static native double getDisplayWidth(Object context) /*-{
    // Would use reflection to get display metrics
    return 1280.0;
  }-*/;

  /** Placeholder for reading the height of the display. */
  private static native double getDisplayHeight(Object context) /*-{
    // Would use reflection to get display metrics
    return 720.0;
  }-*/;

  /** Placeholder for reading how many pixels the display has for each logical unit. */
  private static native double getDevicePixelRatio(Object context) /*-{
    // Would use reflection to get device density
    return 1.0;
  }-*/;
}
