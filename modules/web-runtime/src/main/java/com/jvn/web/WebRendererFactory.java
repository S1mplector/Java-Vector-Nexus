package com.jvn.web;

import com.jvn.core.scene2d.Blitter2D;
import com.jvn.core.scene2d.RendererCapabilities;
import com.jvn.render.RendererFactory;
import com.jvn.render.RenderSurface;

/**
 * Creates {@link WebRenderer}s for {@link com.jvn.render.RendererRegistry}.
 *
 * <p>It only accepts a {@link WebCanvasRenderSurface}; any other surface throws an
 * {@link IllegalArgumentException}.
 */
public class WebRendererFactory implements RendererFactory {

  @Override
  public RendererCapabilities getCapabilities() { return WebRenderer.CAPABILITIES; }

  @Override
  public Blitter2D createBlitter2D(RenderSurface surface) {
    if (surface instanceof WebCanvasRenderSurface) {
      return new WebRenderer(surface);
    }
    throw new IllegalArgumentException("WebRendererFactory requires WebCanvasRenderSurface");
  }

  @Override
  public String getRendererName() {
    return "Canvas 2D";
  }
}
