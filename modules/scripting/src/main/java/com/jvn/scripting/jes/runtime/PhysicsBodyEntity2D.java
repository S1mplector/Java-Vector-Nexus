package com.jvn.scripting.jes.runtime;

import com.jvn.core.physics.RigidBody2D;
import com.jvn.core.scene2d.Blitter2D;
import com.jvn.core.scene2d.Entity2D;

/**
 * Draws a rigid body as a circle or box. The shape's place comes from the body, in world units; the entity's
 * own position is an additional offset.
 */
public class PhysicsBodyEntity2D extends Entity2D {
  private final RigidBody2D body;
  private double r = 0.9, g = 0.9, b = 0.9, a = 1.0;
  private double sr = 0, sg = 0, sb = 0, sa = 1.0, sw = 0.01;

  /** Creates an entity that draws a body. The body must be added to a physics world separately to move. */
  public PhysicsBodyEntity2D(RigidBody2D body) { this.body = body; }
  /** Returns the drawn body. */
  public RigidBody2D getBody() { return body; }

  /** Sets the fill color, with components from 0 to 1. The alpha also applies to the outline. */
  public void setColor(double r, double g, double b, double a) { this.r = r; this.g = g; this.b = b; this.a = a; }
  /**
   * Sets the outline color, with components from 0 to 1, and its width in world units. A width of zero or
   * less draws no outline.
   */
  public void setStroke(double r, double g, double b, double a, double w) { this.sr = r; this.sg = g; this.sb = b; this.sa = a; this.sw = Math.max(0, w); }
  /** Returns the red part of the fill color, from 0 to 1. */
  public double getColorR() { return r; }
  /** Returns the green part of the fill color, from 0 to 1. */
  public double getColorG() { return g; }
  /** Returns the blue part of the fill color, from 0 to 1. */
  public double getColorB() { return b; }
  /** Returns the opacity of the fill and outline, from 0 to 1. */
  public double getColorA() { return a; }

  @Override
  public void render(Blitter2D blit) {
    if (body == null) return;
    blit.push();
    blit.setGlobalAlpha(a);
    blit.setFill(r, g, b, a);
    if (body.getShapeType() == RigidBody2D.ShapeType.CIRCLE) {
      double cx = body.getCircle().x;
      double cy = body.getCircle().y;
      double rr = body.getCircle().r;
      blit.fillCircle(cx, cy, rr);
      if (sw > 0) { blit.setStroke(sr, sg, sb, sa); blit.setStrokeWidth(sw); blit.strokeCircle(cx, cy, rr); }
    } else {
      var aabb = body.getAabb();
      blit.fillRect(aabb.x, aabb.y, aabb.w, aabb.h);
      if (sw > 0) { blit.setStroke(sr, sg, sb, sa); blit.setStrokeWidth(sw); blit.strokeRect(aabb.x, aabb.y, aabb.w, aabb.h); }
    }
    blit.pop();
  }
}
