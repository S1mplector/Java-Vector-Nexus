package com.jvn.core.scene2d;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import com.jvn.core.graphics.Camera2D;
import com.jvn.core.input.Input;

/**
 * A scene with a list of entities and an optional camera. It updates and draws the entities; subclasses fill
 * the list, usually in {@link #onEnter()}, and add their own rules in {@link #update}.
 *
 * <p>Drawing goes from the lowest to the highest depth value. The view is moved by the camera and then zoomed.
 * Each entity is drawn inside its own saved state, so its effects don't reach the next one.
 *
 * <p>Entities may be added and removed at any time through {@link #add}, {@link #remove} and {@link #clear},
 * even by an entity that is being updated or drawn. The change then happens once the whole list has been
 * processed. The scene isn't safe for use by several threads.
 */
public class Scene2DBase implements Scene2D {

  /** The entities. {@link #render} sorts them by depth, so their order can change. */
  protected final List<Entity2D> children = new ArrayList<>();

  /** Optional 2D camera for scrolling and zoom; may be {@code null}. */
  protected Camera2D camera;

  /** Optional shared input reference; may be {@code null}. */
  protected Input input;
  
  /**
   * New variables from the new method defined in Entity2D.java
   * */
   
  /** Orders entities by depth, the lowest first. */
  private static final Comparator<Entity2D> Z_COMPARATOR = (a,b) ->
      Double.compare(a.getZ(), b.getZ());
  /** Color matrix that is reused for each entity, to avoid creating one per entity and frame. */
  private final double[] scratchColorMatrix = new double[20];

  /** Entity mutations requested from update/render callbacks, applied after traversal. */
  private final List<Runnable> pendingChildMutations = new ArrayList<>();
  /** How many updates and drawings are running inside each other. The list of entities may only be changed at 0. */
  private int traversalDepth;

  // ──────────────────────────────────────────────────────────────────────────
  //  Camera & input wiring
  // ──────────────────────────────────────────────────────────────────────────

  /** @param camera the camera to use for scrolling/zoom, or {@code null} */
  public void setCamera(Camera2D camera) { this.camera = camera; }

  /** @return the current camera, or {@code null} */
  public Camera2D getCamera() { return camera; }

  /** @param input shared input state for this scene */
  public void setInput(Input input) { this.input = input; }

  /** @return the shared input state, or {@code null} */
  public Input getInput() { return input; }

  // ──────────────────────────────────────────────────────────────────────────
  //  Entity management
  // ──────────────────────────────────────────────────────────────────────────

  /**
   * Add an entity to this scene. It will be updated and rendered each frame.
   *
   * @param e the entity to add; {@code null} is silently ignored
   */
  public void add(Entity2D e) {
    if (e == null) return;
    mutateChildren(() -> children.add(e));
  }

  /**
   * Remove an entity from this scene. No-op if not present.
   *
   * @param e the entity to remove
   */
  public void remove(Entity2D e) {
    if (e == null) return;
    mutateChildren(() -> children.remove(e));
  }

  /** Removes all entities, after the current update or drawing if there is one. */
  public void clear() { mutateChildren(children::clear); }

  /**
   * Returns the list of entities itself. Changes to it take effect at once, so use {@link #add} and
   * {@link #remove} while the scene may be updating or drawing.
   */
  public java.util.List<Entity2D> getChildren() { return children; }

  // ──────────────────────────────────────────────────────────────────────────
  //  Scene lifecycle
  // ──────────────────────────────────────────────────────────────────────────

  @Override public void onEnter() {}
  @Override public void onExit() {}

  /**
   * Updates the camera and then all entities, visible or not. Subclasses should call this from their own
   * version. A negative time counts as 0.
   *
   * @param deltaMs time since the last frame in milliseconds
   */
  @Override
  public void update(long deltaMs) {
    beginTraversal();
    try {
      if (camera != null) camera.update(Math.max(0L, deltaMs));
      int childCount = children.size();
      for (int i = 0; i < childCount; i++) {
        children.get(i).update(Math.max(0L, deltaMs));
      }
    } finally {
      endTraversal();
    }
  }

  // ──────────────────────────────────────────────────────────────────────────
  //  Rendering
  // ──────────────────────────────────────────────────────────────────────────

  /**
   * Draws the visible entities, the lowest depth value first. The list is sorted only if it isn't in order
   * already. The camera is told the size of the view.
   *
   * @param width width of the view in logical pixels
   * @param height height of the view in logical pixels
   */
  @Override
  public void render(Blitter2D b, double width, double height) {
    if (b == null) return;
    beginTraversal();
    try {
      // Sort only when order actually changed; most frames remain allocation-free.
      boolean zDirty = false;
      for (int i = 1; i < children.size(); i++) {
        if (children.get(i - 1).getZ() > children.get(i).getZ()) {
          zDirty = true;
          break;
        }
      }
      if (zDirty) children.sort(Z_COMPARATOR);

      b.push();
      try {
        if (camera != null) {
          camera.setViewportSize(width, height);
          b.translate(-camera.getX(), -camera.getY());
          b.scale(camera.getZoom(), camera.getZoom());
        }
        int childCount = children.size();
        for (int i = 0; i < childCount; i++) {
          Entity2D e = children.get(i);
          if (!e.isVisible()) continue;
          b.push();
          try {
            renderEntity(b, e);
          } finally {
            // Never leak transforms, colour matrices, blur, or blend state when
            // an entity renderer fails.
            b.pop();
          }
        }
      } finally {
        b.pop();
      }
    } finally {
      endTraversal();
    }
  }

  /**
   * Applies the transform, colors and blur of one entity and draws it. The caller saves and restores the
   * drawing state.
   *
   * <p>The parallax shift is applied after the camera's zoom, so a factor of 0 keeps an entity in place on the
   * screen only without zoom. The depth of field of the camera adds to the entity's own blur, depending on its
   * distance from the focus.
   */
  private void renderEntity(Blitter2D b, Entity2D e) {
    // Apply parallax: offset the entity position relative to camera movement.
    // A parallaxX of 0.0 makes the entity fixed to the screen (HUD-like).
    if (camera != null) {
      double ox = camera.getX() * (1.0 - e.getParallaxX());
      double oy = camera.getY() * (1.0 - e.getParallaxY());
      if (ox != 0 || oy != 0) b.translate(ox, oy);
    }
    b.translate(e.getX(), e.getY());
    if (e.getRotationDeg() != 0) b.rotateDeg(e.getRotationDeg());
    if (e.getScaleX() != 1.0 || e.getScaleY() != 1.0) b.scale(e.getScaleX(), e.getScaleY());
    if (e.hasSupplementalTransform()) {
      b.transform(
          e.getMatrixMxx(),
          e.getMatrixMyx(),
          e.getMatrixMxy(),
          e.getMatrixMyy(),
          e.getMatrixTx(),
          e.getMatrixTy());
    }
    if (EntityColors.read(e, scratchColorMatrix)) {
      b.setColorMatrix(scratchColorMatrix);
    } else {
      b.clearColorMatrix();
    }
    double blurRadius = e.getBlurRadius();
    if (camera != null && camera.hasDepthOfField()) {
      double depthDistance = Math.abs(e.getZ() - camera.getFocusDepth());
      double dofBlur = Math.min(
          camera.getDepthOfFieldMaxBlur(),
          depthDistance * camera.getDepthOfFieldStrength());
      blurRadius += Math.max(0.0, dofBlur);
    }
    b.setBlurRadius(blurRadius > 1e-9 ? blurRadius : 0.0);
    e.render(b);
  }

  /** Notes that the entities are being processed, so that changes to the list have to wait. */
  private void beginTraversal() {
    traversalDepth++;
  }

  /**
   * Ends the processing and, if it was the outermost one, makes the changes that were requested meanwhile, in
   * their order.
   */
  private void endTraversal() {
    traversalDepth--;
    if (traversalDepth != 0 || pendingChildMutations.isEmpty()) return;
    for (int i = 0; i < pendingChildMutations.size(); i++) {
      pendingChildMutations.get(i).run();
    }
    pendingChildMutations.clear();
  }

  /** Changes the list of entities now or, during an update or drawing, afterwards. */
  private void mutateChildren(Runnable mutation) {
    if (traversalDepth > 0) {
      pendingChildMutations.add(mutation);
    } else {
      mutation.run();
    }
  }
}
