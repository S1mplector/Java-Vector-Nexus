package com.jvn.core.physics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.jvn.core.math.Rect;

class PhysicsWorld2DSeparationTest {
  @Test
  void bodyLeavingAStaticColliderKeepsItsVelocity() {
    PhysicsWorld2D world = worldWithTile();
    RigidBody2D body = bouncy(RigidBody2D.box(97, 50, 10, 10), 60, 0);
    world.addBody(body);

    world.step(16);

    assertEquals(60, body.getVx(), 1e-9);
  }

  @Test
  void bodyHittingAStaticColliderStillBounces() {
    PhysicsWorld2D world = worldWithTile();
    RigidBody2D body = bouncy(RigidBody2D.box(100.5, 50, 10, 10), -60, 0);
    world.addBody(body);

    world.step(16);

    assertEquals(60, body.getVx(), 1e-9);
    assertEquals(100, body.getX(), 1e-9);
  }

  @ParameterizedTest
  @CsvSource({"5,50,-10,50", "95,50,110,50", "50,5,50,-10", "50,95,50,110", "0,50,-10,50"})
  void circleCenteredInsideAStaticColliderIsPushedFullyOut(double x, double y, double outX, double outY) {
    PhysicsWorld2D world = worldWithTile();
    RigidBody2D circle = RigidBody2D.circle(x, y, 10);
    world.addBody(circle);

    world.step(16);

    assertEquals(outX, circle.getX(), 1e-9);
    assertEquals(outY, circle.getY(), 1e-9);
  }

  @ParameterizedTest
  @CsvSource({"-20,50,60,0", "110,50,-60,0", "50,-20,0,60", "50,110,0,-60"})
  void bodyReturningFromOutsideTheBoundsIsNotTurnedAway(double x, double y, double vx, double vy) {
    PhysicsWorld2D world = new PhysicsWorld2D();
    world.setBounds(new Rect(0, 0, 100, 100));
    RigidBody2D box = bouncy(RigidBody2D.box(x, y, 10, 10), vx, vy);
    RigidBody2D circle = bouncy(RigidBody2D.circle(x, y, 5), vx, vy);
    world.addBody(box);
    world.addBody(circle);
    circle.setSensor(true); // the two shapes only need to meet the bounds

    world.step(16);

    assertEquals(vx, box.getVx(), 1e-9);
    assertEquals(vy, box.getVy(), 1e-9);
    assertEquals(vx, circle.getVx(), 1e-9);
    assertEquals(vy, circle.getVy(), 1e-9);
  }

  @ParameterizedTest
  @CsvSource({"0,50,-60,0", "90,50,60,0", "50,0,0,-60", "50,90,0,60"})
  void bodyHittingTheBoundsStillBounces(double x, double y, double vx, double vy) {
    PhysicsWorld2D world = new PhysicsWorld2D();
    world.setBounds(new Rect(0, 0, 100, 100));
    RigidBody2D body = bouncy(RigidBody2D.box(x, y, 10, 10), vx, vy);
    world.addBody(body);

    world.step(16);

    assertEquals(-vx, body.getVx(), 1e-9);
    assertEquals(-vy, body.getVy(), 1e-9);
  }

  @Test
  void bodyStillRestsOnAStaticFloor() {
    PhysicsWorld2D world = worldWithTile();
    world.setGravity(0, 980);
    RigidBody2D body = RigidBody2D.box(50, -30, 10, 10);
    body.setRestitution(0);
    world.addBody(body);

    for (int i = 0; i < 200; i++) world.step(16);

    assertEquals(-10, body.getY(), 0.01);
    assertTrue(Math.abs(body.getVy()) < 1e-6);
  }

  private static PhysicsWorld2D worldWithTile() {
    PhysicsWorld2D world = new PhysicsWorld2D();
    world.addStaticRect(new Rect(0, 0, 100, 100));
    return world;
  }

  private static RigidBody2D bouncy(RigidBody2D body, double vx, double vy) {
    body.setRestitution(1);
    body.setFriction(0);
    body.setVelocity(vx, vy);
    return body;
  }
}
