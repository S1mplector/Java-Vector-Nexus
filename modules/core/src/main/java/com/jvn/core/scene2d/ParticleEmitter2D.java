package com.jvn.core.scene2d;

import com.jvn.core.math.Scalars;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Creates, moves and draws many small particles, for effects such as sparks, snow or falling leaves.
 *
 * <p>While it is emitting, new particles appear at a steady rate; {@link #burst} adds some at once. Each gets a
 * random speed, direction, lifetime and size from the ranges set here, then moves under gravity and wind, and
 * changes its size and color evenly from start to end values. A particle is drawn as an image, a circle or a
 * streak.
 *
 * <p>Positions of particles are relative to the entity, so existing ones move along with it. Colors are shared:
 * changing them also affects particles that exist already.
 */
public class ParticleEmitter2D extends Entity2D {
  /** Bound direct emitter updates even when it is driven outside Engine's clamped loop. */
  private static final double MAX_UPDATE_SECONDS = 0.25;
  /** Shortest lifetime, which keeps the age of a particle from being divided by 0. */
  private static final double MIN_LIFE_SECONDS = 0.001;
  /** The shape of particles without a texture: a circle, or a streak along the direction of movement. */
  public enum RenderMode {
    /** A filled circle. */
    CIRCLE,
    /** A line along the direction of movement, such as rain. */
    STREAK
  }


  /** One particle. The emitter reuses these objects after a particle has disappeared. */
  public static class Particle {
    /** Position relative to the emitter's entity position. */
    double x, y;
    /** Velocity in world units per second. */
    double vx, vy;
    /** Elapsed life and maximum lifetime in seconds. */
    double life, maxLife;
    /** Current display size and start/end sizes for interpolation. */
    double size, startSize, endSize;
    /** Current RGBA colour components [0.0, 1.0]. */
    double r, g, b, a;
    /** Current rotation (degrees) and angular velocity (deg/sec). */
    double rotation, rotationSpeed;
    /**
     * Per-particle texture path picked at spawn from the emitter's texture
     * pool. {@code null} means the particle uses the emitter's single-texture
     * fallback (or shape rendering if that is also unset).
     */
    String texturePath;
  }

  /** Pool of currently alive particles. */
  private final List<Particle> particles = new ArrayList<>();
  
  /** Pool of dead particles available for reuse to avoid allocations*/
  private final List<Particle> pool = new ArrayList<>();
  
  /** Random number generator for particle initialisation. */
  private final Random rnd = new Random();

  // ── Emission settings ──────────────────────────────────────────────────

  /** Particles emitted per second during continuous emission. */
  private double emissionRate = 10;

  /** Fractional emission accumulator (carries over between frames). */
  private double emissionAccum = 0;

  /** Maximum number of concurrent alive particles. */
  private int maxParticles = 500;

  /** Whether continuous emission is active. */
  private boolean emitting = true;

  // ── Particle lifetime & size ──────────────────────────────────────────

  /** Minimum particle lifetime in seconds. */
  private double minLife = 1.0;

  /** Maximum particle lifetime in seconds. */
  private double maxLife = 3.0;

  /** Minimum initial particle size (radius or half-width). */
  private double minSize = 2.0;

  /** Maximum initial particle size. */
  private double maxSize = 8.0;

  /** End-of-life size as a fraction of start size (0.1 = shrink to 10%). */
  private double endSizeScale = 0.1;

  // ── Velocity & physics ────────────────────────────────────────────────

  /** Minimum initial speed (world units/sec). */
  private double minSpeed = 50;

  /** Maximum initial speed. */
  private double maxSpeed = 150;

  /** Minimum emission angle in degrees (0 = right). */
  private double minAngle = 0;

  /** Maximum emission angle in degrees. */
  private double maxAngle = 360;

  /** Minimum spawn X offset relative to the emitter origin. */
  private double minSpawnX = 0;

  /** Maximum spawn X offset relative to the emitter origin. */
  private double maxSpawnX = 0;

  /** Minimum spawn Y offset relative to the emitter origin. */
  private double minSpawnY = 0;

  /** Maximum spawn Y offset relative to the emitter origin. */
  private double maxSpawnY = 0;

  /** Vertical gravity acceleration (positive = downward). */
  private double gravityY = 100;

  /**
   * Horizontal acceleration applied every frame, used to model wind or drift.
   * Positive values push particles to the right, negative to the left.
   * Defaults to {@code 0} (still air).
   */
  private double windX = 0;

  // ── Colour ────────────────────────────────────────────────────────────

  /** Start colour RGBA (particles are born with this colour). */
  private double startR = 1, startG = 0.5, startB = 0.2, startA = 1;

  /** End colour RGBA (particles lerp to this colour before dying). */
  private double endR = 1, endG = 0.2, endB = 0.1, endA = 0;

  // ── Visual ────────────────────────────────────────────────────────────

  /** Whether to use additive blend mode (glowing effects). */
  private boolean useAdditive = true;

  /**
   * Optional single-texture path used when the texture pool is empty;
   * {@code null} = draw filled circles. Kept for backward compatibility with
   * authoring tools that bind to a single texture field.
   */
  private String texture = null;

  /**
   * Optional pool of texture paths. When non-empty, each spawned particle
   * picks one path uniformly at random, allowing presets to render varied
   * sprites (e.g. nine distinct sakura petal shapes) from a single emitter.
   */
  private final List<String> textures = new ArrayList<>();

  /** Shape renderer used when no texture is set. */
  private RenderMode renderMode = RenderMode.CIRCLE;

  /** Multiplier for velocity-derived streak length. */
  private double streakLengthScale = 0.05;

  /** Default constructor — creates an emitter with default fire-like settings. */
  public ParticleEmitter2D() {}

  // ──────────────────────────────────────────────────────────────────────────
  //  Configuration setters & getters
  // ──────────────────────────────────────────────────────────────────────────

  /** @param rate particles per second */
  public void setEmissionRate(double rate) {
    this.emissionRate = Double.isFinite(rate) ? Math.max(0.0, rate) : 0.0;
  }
  /** @return particles per second */
  public double getEmissionRate() { return emissionRate; }
  /** @param max maximum concurrent alive particles */
  public void setMaxParticles(int max) {
    this.maxParticles = Math.max(0, max);
    trimToMaxParticles();
  }
  /** @return maximum concurrent alive particles */
  public int getMaxParticles() { return maxParticles; }
  /** @param emit whether continuous emission is active */
  public void setEmitting(boolean emit) { this.emitting = emit; }
  /** @return {@code true} when continuous emission is active */
  public boolean isEmitting() { return emitting; }

  /**
   * Sets how long particles live, in seconds. Reversed limits are swapped, and values that aren't positive
   * become a very short time or the other limit.
   */
  public void setLifeRange(double min, double max) {
    min = positiveFinite(min, MIN_LIFE_SECONDS);
    max = positiveFinite(max, min);
    this.minLife = Math.min(min, max);
    this.maxLife = Math.max(min, max);
  }
  /** @return minimum lifetime (seconds) */
  public double getMinLife() { return minLife; }
  /** @return maximum lifetime (seconds) */
  public double getMaxLife() { return maxLife; }

  /**
   * Sets the size of new particles and how it changes. Reversed limits are swapped, and negative values become
   * 0.
   *
   * @param min smallest diameter in pixels
   * @param max largest diameter in pixels
   * @param endScale factor for the size at the end of the lifetime
   */
  public void setSizeRange(double min, double max, double endScale) { 
    min = nonNegativeFinite(min, 0.0);
    max = nonNegativeFinite(max, min);
    this.minSize = Math.min(min, max);
    this.maxSize = Math.max(min, max);
    this.endSizeScale = nonNegativeFinite(endScale, 0.0);
  }
  /** @return minimum initial size */
  public double getMinSize() { return minSize; }
  /** @return maximum initial size */
  public double getMaxSize() { return maxSize; }
  /** @return end-of-life size as fraction of start size */
  public double getEndSizeScale() { return endSizeScale; }

  /**
   * Sets the speed of new particles in pixels per second. Reversed limits are swapped, and a negative speed
   * moves against the direction.
   */
  public void setSpeedRange(double min, double max) {
    min = finiteOrZero(min);
    max = finiteOrZero(max);
    this.minSpeed = Math.min(min, max);
    this.maxSpeed = Math.max(min, max);
  }
  /** @return minimum initial speed */
  public double getMinSpeed() { return minSpeed; }
  /** @return maximum initial speed */
  public double getMaxSpeed() { return maxSpeed; }

  /**
   * Sets the directions of new particles in degrees. 0 is to the right and 90 is down. Reversed limits are
   * swapped.
   */
  public void setAngleRange(double min, double max) {
    min = finiteOrZero(min);
    max = finiteOrZero(max);
    this.minAngle = Math.min(min, max);
    this.maxAngle = Math.max(min, max);
  }
  /** @return minimum emission angle (degrees) */
  public double getMinAngle() { return minAngle; }
  /** @return maximum emission angle (degrees) */
  public double getMaxAngle() { return maxAngle; }

  /**
   * Set the rectangular spawn area relative to the emitter origin. The default
   * area is a single point at {@code (0, 0)}, preserving the legacy emitter
   * behaviour.
   */
  public void setSpawnArea(double minX, double maxX, double minY, double maxY) {
    minX = finiteOrZero(minX);
    maxX = finiteOrZero(maxX);
    minY = finiteOrZero(minY);
    maxY = finiteOrZero(maxY);
    this.minSpawnX = Math.min(minX, maxX);
    this.maxSpawnX = Math.max(minX, maxX);
    this.minSpawnY = Math.min(minY, maxY);
    this.maxSpawnY = Math.max(minY, maxY);
  }
  /** Reset spawning back to the emitter origin. */
  public void clearSpawnArea() { setSpawnArea(0, 0, 0, 0); }
  /** @return minimum spawn X offset */
  public double getMinSpawnX() { return minSpawnX; }
  /** @return maximum spawn X offset */
  public double getMaxSpawnX() { return maxSpawnX; }
  /** @return minimum spawn Y offset */
  public double getMinSpawnY() { return minSpawnY; }
  /** @return maximum spawn Y offset */
  public double getMaxSpawnY() { return maxSpawnY; }

  /** @param gy vertical gravity acceleration (positive = downward) */
  public void setGravity(double gy) { this.gravityY = finiteOrZero(gy); }
  /** @return vertical gravity */
  public double getGravityY() { return gravityY; }

  /**
   * Set horizontal wind acceleration (world units / sec²). Positive values push
   * particles to the right; negative push to the left. Useful for snow drift,
   * slanted rain, and similar weather effects.
   *
   * @param wx horizontal acceleration
   */
  public void setWindX(double wx) { this.windX = finiteOrZero(wx); }
  /** @return horizontal wind acceleration (world units / sec²) */
  public double getWindX() { return windX; }

  /** Set the start colour (RGBA, [0.0, 1.0]). */
  public void setStartColor(double r, double g, double b, double a) {
    this.startR = Scalars.clampFinite(r, 0.0, 1.0);
    this.startG = Scalars.clampFinite(g, 0.0, 1.0);
    this.startB = Scalars.clampFinite(b, 0.0, 1.0);
    this.startA = Scalars.clampFinite(a, 0.0, 1.0);
  }
  /** @return start red */
  public double getStartR() { return startR; }
  /** @return start green */
  public double getStartG() { return startG; }
  /** @return start blue */
  public double getStartB() { return startB; }
  /** @return start alpha */
  public double getStartA() { return startA; }

  /** Set the end colour (RGBA, [0.0, 1.0]). */
  public void setEndColor(double r, double g, double b, double a) {
    this.endR = Scalars.clampFinite(r, 0.0, 1.0);
    this.endG = Scalars.clampFinite(g, 0.0, 1.0);
    this.endB = Scalars.clampFinite(b, 0.0, 1.0);
    this.endA = Scalars.clampFinite(a, 0.0, 1.0);
  }
  /** @return end red */
  public double getEndR() { return endR; }
  /** @return end green */
  public double getEndG() { return endG; }
  /** @return end blue */
  public double getEndB() { return endB; }
  /** @return end alpha */
  public double getEndA() { return endA; }

  /**
   * Set the single fallback texture path. Calling this also clears any
   * configured texture pool, restoring legacy single-sprite behaviour.
   *
   * @param path texture asset path, or {@code null} for filled circles
   */
  public void setTexture(String path) {
    this.texture = path;
    this.textures.clear();
  }
  /** @return single texture path, or {@code null} */
  public String getTexture() { return texture; }

  /**
   * Configure a pool of texture paths. When the pool is non-empty each
   * spawned particle picks one entry uniformly at random — useful for
   * varied sprite presets such as falling petals or autumn leaves.
   * Passing {@code null} or an empty list clears the pool and falls back
   * to the single texture (or shape rendering) defined by
   * {@link #setTexture(String)}.
   */
  public void setTextures(List<String> paths) {
    this.textures.clear();
    if (paths != null) {
      for (String p : paths) {
        if (p != null && !p.isBlank()) this.textures.add(p);
      }
    }
    // Keep `texture` in sync as a sensible single-sprite fallback for code
    // that still inspects the legacy field (e.g. JES export, inspector view).
    this.texture = this.textures.isEmpty() ? null : this.textures.get(0);
  }
  /** @return immutable view of the texture pool (empty when only a single
   *          texture or no texture is configured) */
  public List<String> getTextures() { return java.util.Collections.unmodifiableList(textures); }
  /** @param mode particle renderer used when no texture is set */
  public void setRenderMode(RenderMode mode) { this.renderMode = mode == null ? RenderMode.CIRCLE : mode; }
  /** @return particle renderer used when no texture is set */
  public RenderMode getRenderMode() { return renderMode; }
  /** @param scale multiplier applied to velocity magnitude for streak length */
  public void setStreakLengthScale(double scale) {
    this.streakLengthScale = nonNegativeFinite(scale, 0.0);
  }
  /** @return velocity multiplier used for streak length */
  public double getStreakLengthScale() { return streakLengthScale; }
  /** @param add whether to use additive blend mode */
  public void setAdditive(boolean add) { this.useAdditive = add; }
  /** @return {@code true} if additive blending is active */
  public boolean isAdditive() { return useAdditive; }

  // ──────────────────────────────────────────────────────────────────────────
  //  Emission
  // ──────────────────────────────────────────────────────────────────────────

  /**
   * Instantly emit a burst of particles (up to the max particle cap).
   *
   * @param count number of particles to spawn
   */
  public void burst(int count) {
    for (int i = 0; i < count && particles.size() < maxParticles; i++) {
      emit();
    }
  }

  /**
   * Adds one particle with random properties, reusing an old object if there is one. It doesn't check the
   * limit.
   */
  private void emit() {
    // Particle p = new Particle();
    
    // Initializing the particle
    Particle p; 
    if (pool.isEmpty()) {
		p = new Particle();
	} else {
		p = pool.remove(pool.size() - 1);
	}
    
    p.x = randomRange(minSpawnX, maxSpawnX);
    p.y = randomRange(minSpawnY, maxSpawnY);
    
    double angle = Math.toRadians(minAngle + rnd.nextDouble() * (maxAngle - minAngle));
    double speed = minSpeed + rnd.nextDouble() * (maxSpeed - minSpeed);
    p.vx = Math.cos(angle) * speed;
    p.vy = Math.sin(angle) * speed;
    
    p.maxLife = minLife + rnd.nextDouble() * (maxLife - minLife);
    p.life = 0;
    
    p.startSize = minSize + rnd.nextDouble() * (maxSize - minSize);
    p.endSize = p.startSize * endSizeScale;
    p.size = p.startSize;
    
    p.r = startR;
    p.g = startG;
    p.b = startB;
    p.a = startA;
    
    p.rotation = rnd.nextDouble() * 360;
    p.rotationSpeed = (rnd.nextDouble() - 0.5) * 360;

    // Pick a texture from the pool (if any) so each particle can render a
    // different sprite. Falls back to the legacy single-texture field at
    // render time when the pool is empty.
    p.texturePath = textures.isEmpty() ? null : textures.get(rnd.nextInt(textures.size()));

    particles.add(p);
  }
  
  /**
   * Adds new particles, moves the existing ones and removes those whose time is over. At most a quarter of a
   * second is simulated, however long the frame took.
   *
   * @param deltaMs time since the last frame in milliseconds; nothing happens for 0 or less
   */
  @Override
  public void update(long deltaMs) {
    if (deltaMs <= 0) return;
    double dt = Math.min(deltaMs / 1000.0, MAX_UPDATE_SECONDS);
    
    // Continuous emission: accumulate fractional particles and spawn whole ones
    if (emitting) {
      emissionAccum += emissionRate * dt;
      int capacity = Math.max(0, maxParticles - particles.size());
      int emitCount = (int) Math.min(capacity, Math.floor(emissionAccum));
      for (int i = 0; i < emitCount; i++) {
        emit();
      }
      emissionAccum -= emitCount;
      // Do not bank an enormous burst while the emitter is at capacity.
      if (capacity == emitCount && emissionAccum >= 1.0) emissionAccum %= 1.0;
    }
    
    // Update particles (using swap-and-pop to avoid O(N) array shifts)
    for (int i = 0; i < particles.size(); ) {
      Particle p = particles.get(i);
      
      p.life += dt;
      if (p.life >= p.maxLife) {
        // Recycle to pool
        pool.add(p);
        // Swap with last element and remove last
        int lastIdx = particles.size() - 1;
        particles.set(i, particles.get(lastIdx));
        particles.remove(lastIdx);
        continue; // Don't increment i, as we need to process the swapped particle
      }
      
      // Physics
      p.x += p.vx * dt;
      p.y += p.vy * dt;
      p.vx += windX * dt;
      p.vy += gravityY * dt;
      p.rotation += p.rotationSpeed * dt;
      
      // Interpolation
      double t = p.life / p.maxLife;
      p.size = p.startSize + (p.endSize - p.startSize) * t;
      p.r = startR + (endR - startR) * t;
      p.g = startG + (endG - startG) * t;
      p.b = startB + (endB - startB) * t;
      p.a = startA + (endA - startA) * t;
      
      i++;
    }
  }
  
  /** Draws all particles. With additive drawing on, overlapping particles become brighter. */
  @Override
  public void render(Blitter2D b) {
    if (b == null || particles.isEmpty()) return;
    
    b.push();
    try {
      if (useAdditive) b.setBlendMode("additive");
      for (Particle p : particles) {
        b.push();
        try {
          b.translate(p.x, p.y);
          b.setGlobalAlpha(p.a);
          renderParticle(b, p);
        } finally {
          b.pop();
        }
      }
    } finally {
      if (useAdditive) b.setBlendMode("normal");
      b.pop();
    }
  }

  /** Draws one particle at the current position: its own image, else the common one, else a streak or circle. */
  private void renderParticle(Blitter2D b, Particle p) {
    String tex = p.texturePath != null ? p.texturePath : texture;
    if (tex != null) {
      b.rotateDeg(p.rotation);
      double hs = p.size / 2;
      b.drawImage(tex, -hs, -hs, p.size, p.size);
    } else if (renderMode == RenderMode.STREAK) {
      double speed = Math.hypot(p.vx, p.vy);
      double len = Math.max(p.size * 3.0, speed * streakLengthScale);
      double ux = speed > 1e-6 ? p.vx / speed : 0.0;
      double uy = speed > 1e-6 ? p.vy / speed : 1.0;
      b.setStroke(p.r, p.g, p.b, 1.0);
      b.setStrokeWidth(Math.max(0.75, p.size));
      b.setStrokeCap("round");
      b.drawLine(-ux * len, -uy * len, ux * len * 0.18, uy * len * 0.18);
    } else {
      b.setFill(p.r, p.g, p.b, p.a);
      b.fillCircle(0, 0, p.size / 2);
    }
  }
  
  /** @return the number of currently alive particles */
  public int getParticleCount() { return particles.size(); }

  /** Remove all alive particles immediately. */
  public void clear() {
    pool.addAll(particles);
    particles.clear();
    emissionAccum = 0;
  }

  /** Removes the newest particles until the limit is kept. */
  private void trimToMaxParticles() {
    while (particles.size() > maxParticles) {
      pool.add(particles.remove(particles.size() - 1));
    }
  }

  /** Returns the value, or 0 if it isn't finite. */
  private static double finiteOrZero(double value) {
    return Double.isFinite(value) ? value : 0.0;
  }

  /** Returns the value, but at least 0. A value that isn't finite gives the fallback. */
  private static double nonNegativeFinite(double value, double fallback) {
    return Double.isFinite(value) ? Math.max(0.0, value) : fallback;
  }

  /** Returns the value, or the fallback if it isn't both positive and finite. */
  private static double positiveFinite(double value, double fallback) {
    return Double.isFinite(value) && value > 0.0 ? value : fallback;
  }

  /** Returns a random number between two limits, or the lower one if they are practically equal. */
  private double randomRange(double min, double max) {
    if (Math.abs(max - min) < 1e-9) return min;
    return min + rnd.nextDouble() * (max - min);
  }
}
