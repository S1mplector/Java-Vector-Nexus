package com.jvn.ios;

import com.jvn.render.RenderSurface;

/**
 * The iOS view that a game draws on.
 *
 * <p>This is part of the iOS scaffold. The view and its size would come from the native methods below, which
 * have no implementation yet, so creating a surface fails with an {@link UnsatisfiedLinkError}. The size is
 * meant to be read once and doesn't follow later changes such as turning the device.
 */
public class IosRenderSurface implements RenderSurface {

  private final Object window; // UIWindow
  private final Object view; // UIView
  private double cachedWidth;
  private double cachedHeight;
  private double pixelScale;
  private boolean valid = true;

  /**
   * Finds the main view of a window and reads its size and pixel density.
   *
   * @param window the {@code UIWindow} of the app
   */
  public IosRenderSurface(Object window) {
    this.window = window;
    this.view = getMainView(window);
    this.cachedWidth = getViewWidth(view);
    this.cachedHeight = getViewHeight(view);
    this.pixelScale = getScreenScale();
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
    // iOS rendering is handled by the view's drawing cycle and CADisplayLink
  }

  @Override
  public boolean isValid() {
    return valid && view != null;
  }

  @Override
  public void dispose() {
    valid = false;
  }

  /**
   * Get the underlying UIView.
   */
  public Object getView() {
    return view;
  }

  // iOS interop methods (via Multi-OS Engine reflection bindings)
  private static native Object getMainView(Object window) /*-{
    // Would use MOE reflection to call [window rootViewController].view
    return null;
  }-*/;

  /** Placeholder for reading the width of a view in points. */
  private static native double getViewWidth(Object view) /*-{
    // Would use MOE reflection to get view.bounds.size.width
    return 1280.0;
  }-*/;

  /** Placeholder for reading the height of a view in points. */
  private static native double getViewHeight(Object view) /*-{
    // Would use MOE reflection to get view.bounds.size.height
    return 720.0;
  }-*/;

  /** Placeholder for reading how many pixels the screen has for each point. */
  private static native double getScreenScale() /*-{
    // Would use MOE reflection to get [UIScreen mainScreen].scale
    // Typically 1.0 (iPhone), 2.0 (Retina), 3.0 (Plus), etc.
    return 1.0;
  }-*/;
}
