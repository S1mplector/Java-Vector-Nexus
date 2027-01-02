# JES By Example (Physics Bodies)

Send a ball through a sensor and bounce it off a platform. Both examples draw their own shapes and need no image assets.

**Difficulty:** Intermediate
**Time:** 20 minutes

## The Scene

Save this as `scripts/physics.jes` in your project. Run it as in [Hello World](01-hello-world.md), changing the path after `--jes`.

```jes
scene "PhysicsDemo" {
  entity "ball" {
    component PhysicsBody2D {
      shape: circle
      x: 400 y: 100 r: 16
      vy: 180
      restitution: 0.8
      color: rgb(1, 0.8, 0.1, 1)
    }
  }

  entity "sensor_zone" {
    component PhysicsBody2D {
      shape: box
      x: 350 y: 300 w: 100 h: 20
      static: true
      sensor: true
      onTrigger: "goalReached"
      color: rgb(1, 0.3, 0.3, 0.3)
    }
  }

  entity "platform" {
    component PhysicsBody2D {
      shape: box
      x: 200 y: 500 w: 400 h: 20
      static: true
      restitution: 0.8
    }
  }

  on key "D" do toggleDebug
}
```

The yellow ball crosses the red strip, hits the platform and travels back through the strip. Press **D** for body outlines. Set `vy` to zero and reload to see why the ball moved. A fresh JES world has zero gravity.

## `PhysicsBody2D` Property Reference

| Property | Default | Effect |
|---|---|---|
| `shape` | `circle` | Use `circle` or `box` |
| `x`, `y` | 0, 0 | Center of the circle or top left of the box |
| `r` | 0.5 | Circle radius |
| `w`, `h` | 1, 1 | Box width and height |
| `vx`, `vy` | 0, 0 | Initial velocity in world units per second |
| `mass` | 1 | A heavier dynamic body changes velocity less for the same impulse |
| `restitution` | 0.2 | Bounce factor from 0 to 1 |
| `static` | false | Keep a body in place |
| `sensor` | false | Report overlaps and let objects pass through |
| `onTrigger` | `sensorHit` | Call to fire for a sensor overlap |
| `color` | Light gray | Fill color of the body |

## Body Types

The ball is dynamic. The platform is static and solid. The red strip is static too, but `sensor: true` lets the ball pass through it. Remove that property to turn the strip into a second platform.

## Shapes

Use `shape: circle r: 16` for a ball 32 units across. Use `shape: box w: 32 h: 32` for a square of the same size. Give the body its own coordinates. A separate `Sprite2D` or `Panel2D` on the same entity does not follow the body automatically.

## Physics Properties Explained

The lower restitution of the two bodies controls the bounce. Set the platform's value to `0` to stop the ball's vertical motion at contact. A value of `1` on both surfaces keeps the normal speed on impact. Use `static: true` for a wall. A mass of zero resets to 1.

## Sensor Events

A Java host can register a handler on the loaded scene. Overlaps can fire on successive steps. Count once by keeping track of the balls that have already scored.

```java
Set<String> scored = new HashSet<>();
scene.registerCall("goalReached", props -> {
    if (props.get("other") instanceof String name && scored.add(name)) {
        System.out.println(name + " reached " + props.get("sensor"));
    }
});
```

`sensor` and `other` are entity names. An unnamed body can leave `other` absent. Without `onTrigger`, register the handler under `sensorHit`. The example runs without Java code if you only want to watch the motion.

## Physics World

The scene steps its world each frame. To add downward gravity and change surface friction, configure the world or its bodies from Java. The script component has no `friction` property.

```java
PhysicsWorld2D world = scene.getWorld();
world.setGravity(0, 980);
```

## Spawning Bodies at Runtime

Add these bindings inside the scene and press **C** or **B** with the mouse over the playfield. To choose a fixed spawn point, add `x` and `y`. These are input actions, so put them outside `timeline`.

```jes
on key "C" do spawnCircle { r: 8 restitution: 0.9 }
on key "B" do spawnBox { w: 32 h: 32 mass: 2.0 }
```

## Full Example: Pinball Board

The ball heads toward the right bumper. The red strip at the bottom triggers `ballLost`. Press **R** to return the bodies to their starting positions. Resetting also clears velocity, so reload the scene to replay the shot.

```jes
scene "Pinball" {
  entity "ball" {
    component PhysicsBody2D {
      shape: circle x: 400 y: 50 r: 12
      vx: 180 vy: 220 restitution: 0.9
      color: rgb(1, 0.8, 0.1, 1)
    }
  }
  entity "left_wall" {
    component PhysicsBody2D { shape: box x: 0 y: 0 w: 10 h: 600 static: true restitution: 0.9 }
  }
  entity "right_wall" {
    component PhysicsBody2D { shape: box x: 790 y: 0 w: 10 h: 600 static: true restitution: 0.9 }
  }
  entity "bumper_a" {
    component PhysicsBody2D { shape: circle x: 250 y: 250 r: 24 static: true restitution: 1 }
  }
  entity "bumper_b" {
    component PhysicsBody2D { shape: circle x: 550 y: 200 r: 24 static: true restitution: 1 }
  }
  entity "floor_sensor" {
    component PhysicsBody2D {
      shape: box x: 12 y: 590 w: 776 h: 10
      static: true sensor: true onTrigger: "ballLost"
      color: rgb(1, 0, 0, 0.3)
    }
  }
  on key "D" do toggleDebug
  on key "R" do resetBalls
}
```

For an automatic restart in a Java host, change the body's position and velocity together.

```java
scene.registerCall("ballLost", props -> {
    if ("ball".equals(props.get("other")) && scene.find("ball") instanceof PhysicsBodyEntity2D ball) {
        ball.getBody().setPosition(400, 50);
        ball.getBody().setVelocity(180, 220);
    }
});
```

See [JES Physics & Collision](../../scripting/jes/systems/jes-physics.md) for Java integration and raycasts.

## Next

- [VNS Bridge Integration](10-vns-bridge.md) - launching JES from VNS with data exchange
- [Back to Index](../jes-by-example.md)
