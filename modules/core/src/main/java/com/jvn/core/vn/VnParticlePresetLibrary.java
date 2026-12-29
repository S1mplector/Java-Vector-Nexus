package com.jvn.core.vn;

import java.util.List;

import com.jvn.core.scene2d.ParticleEmitter2D;

/**
 * Turns a {@link VnParticleCommand}, such as {@code [pfx snow intensity=0.7 wind=20]}, into the settings of a
 * {@link ParticleEmitter2D}, which simulates the particles.
 *
 * <p>Each {@link VnParticleCommand.Preset} has a method here with tuned values for amount, lifetime, size,
 * speed, direction, gravity and color. The settings of the command are then applied on top:
 * <ul>
 * <li><b>intensity</b> scales how many particles appear per second and how many there can be at once</li>
 * <li><b>speed</b> scales the range of their initial speeds</li>
 * <li><b>wind</b> is a horizontal acceleration, which lets snow drift and rain slant</li>
 * <li><b>opacity</b> scales the opacity at the beginning and end of a particle's life</li>
 * <li><b>tint</b> replaces the colors of the preset, while particles still fade as they usually do</li>
 * <li><b>size</b> scales the range of sizes</li>
 * <li><b>texture</b> is drawn for each particle in place of the preset's shape or pictures</li>
 * </ul>
 *
 * <p>Duration and prewarming are not settings of the emitter; whoever runs it takes care of them. Weather
 * presets start their particles above the scene, spread over its width, so they need the size of the scene.
 */
public final class VnParticlePresetLibrary {

  /** Most particles that an effect can have at once, whatever its intensity. */
  private static final int DEFAULT_MAX_PARTICLES = 600;

  /**
   * Scene width in pixels that {@link #apply(ParticleEmitter2D, VnParticleCommand)} assumes, with a height in
   * the ratio 16:9.
   */
  public static final double REFERENCE_SCENE_WIDTH = 1280.0;

  /**
   * Pictures of the nine sakura petals. Each particle of the sakura preset shows one of them at random. They
   * are resources of the {@code fx} module, so only games drawn with it can show them.
   */
  public static final List<String> SAKURA_PETAL_TEXTURES = List.of(
      "com/jvn/fx/particles/sakura/petal1.png",
      "com/jvn/fx/particles/sakura/petal2.png",
      "com/jvn/fx/particles/sakura/petal3.png",
      "com/jvn/fx/particles/sakura/petal4.png",
      "com/jvn/fx/particles/sakura/petal5.png",
      "com/jvn/fx/particles/sakura/petal6.png",
      "com/jvn/fx/particles/sakura/petal7.png",
      "com/jvn/fx/particles/sakura/petal8.png",
      "com/jvn/fx/particles/sakura/petal9.png");

  private VnParticlePresetLibrary() {}

  /**
   * Sets up an emitter for a scene of the reference size. See
   * {@link #apply(ParticleEmitter2D, VnParticleCommand, double, double)}.
   *
   * @param emitter emitter to change
   * @param cmd effect with its settings
   * @throws IllegalArgumentException if either argument is {@code null}
   */
  public static void apply(ParticleEmitter2D emitter, VnParticleCommand cmd) {
    apply(emitter, cmd, REFERENCE_SCENE_WIDTH, REFERENCE_SCENE_WIDTH * 9.0 / 16.0);
  }

  /**
   * Sets up an emitter for a command. An emitter can be used for one command after another, because each preset
   * sets everything that another one may have changed.
   *
   * <p>A stop command, or one without a preset, only ends the emission. Particles that are already there live
   * on to the end of their time.
   *
   * @param emitter emitter to change
   * @param cmd effect with its settings
   * @param sceneWidth width of the scene in pixels; the reference width is used if it is 1 or less or not
   *     finite
   * @param sceneHeight height of the scene in pixels, with a corresponding fallback
   * @throws IllegalArgumentException if the emitter or command is {@code null}
   */
  public static void apply(ParticleEmitter2D emitter, VnParticleCommand cmd, double sceneWidth, double sceneHeight) {
    if (emitter == null) throw new IllegalArgumentException("emitter must not be null");
    if (cmd == null) throw new IllegalArgumentException("cmd must not be null");
    double width = sanitizeDimension(sceneWidth, REFERENCE_SCENE_WIDTH);
    double height = sanitizeDimension(sceneHeight, REFERENCE_SCENE_WIDTH * 9.0 / 16.0);

    // Stop sentinel — disable emission and let any in-flight particles fade.
    if (cmd.isStop() || cmd.getPreset() == VnParticleCommand.Preset.NONE) {
      emitter.setEmitting(false);
      emitter.setEmissionRate(0);
      return;
    }

    emitter.setRenderMode(ParticleEmitter2D.RenderMode.CIRCLE);
    emitter.setStreakLengthScale(0.05);

    switch (cmd.getPreset()) {
      case SNOW -> configureSnow(emitter, cmd, width, height);
      case RAIN -> configureRain(emitter, cmd, width, height);
      case SAKURA -> configureSakura(emitter, cmd, width, height);
      case FIREFLIES -> configureFireflies(emitter, cmd, width, height);
      case DUST -> configureDust(emitter, cmd, width, height);
      case LEAVES -> configureLeaves(emitter, cmd, width, height);
      default -> configureNeutral(emitter, cmd, width, height);
    }
    if (cmd.getSizeScale() != 1.0) {
      emitter.setSizeRange(
          emitter.getMinSize() * cmd.getSizeScale(),
          emitter.getMaxSize() * cmd.getSizeScale(),
          emitter.getEndSizeScale());
    }
    if (cmd.getTexturePath() != null) {
      emitter.setTexture(cmd.getTexturePath());
    }
  }

  // ──────────────────────────────────────────────────────────────────────────
  //  SNOW
  // ──────────────────────────────────────────────────────────────────────────

  /**
   * Slow, soft, drifting white particles. No additive blending so flakes read
   * as opaque against any background. Wide horizontal angle so flakes cover
   * the scene; gentle gravity for a floaty feel.
   *
   * <p>Intensity 0.0 → 0.1× density, 1.0 → blizzard. Default 0.5 ≈ steady
   * snowfall.</p>
   */
  private static void configureSnow(ParticleEmitter2D emitter, VnParticleCommand cmd, double width, double height) {
    double i = scaleIntensity(cmd.getIntensity());
    double speedScale = cmd.getSpeedScale();

    emitter.setEmitting(true);
    emitter.setZ(cmd.getLayer());
    emitter.setPosition(width * 0.5, -height * 0.06);
    emitter.setSpawnArea(-width * 0.58, width * 0.58, -height * 0.04, height * 0.08);
    emitter.setMaxParticles(clampMax((int) Math.round(140 * i)));
    emitter.setEmissionRate(40.0 * i);

    emitter.setLifeRange(4.0, 7.5);
    emitter.setSizeRange(2.5, 6.0, 1.0);

    // Mostly downward, with a wide enough cone that flakes cover the scene
    // when the emitter is positioned near the top of the visible area.
    emitter.setAngleRange(70.0, 110.0);
    emitter.setSpeedRange(20.0 * speedScale, 55.0 * speedScale);

    emitter.setGravity(35.0);
    emitter.setWindX(cmd.getWindX());
    emitter.setAdditive(false);
    emitter.setTexture(null);

    // Soft white → nearly-white, with alpha fading to zero as flakes age.
    setColors(emitter, cmd, /*r*/1.0, /*g*/1.0, /*b*/1.0,
        /*startA*/0.95, /*endR*/0.92, /*endG*/0.94, /*endB*/1.0, /*endA*/0.0);
  }

  // ──────────────────────────────────────────────────────────────────────────
  //  RAIN
  // ──────────────────────────────────────────────────────────────────────────

  /**
   * Fast, narrow, slightly slanted streaks. Rain uses the emitter's velocity
   * streak renderer instead of dot particles, so drops read as motion-blurred
   * lines with a small bright leading edge. No additive blending; alpha tapers
   * to zero so droplets don't leave hard cutoffs near their lifetime end.
   *
   * <p>Intensity 0.0 → drizzle, 1.0 → downpour. Default 0.5 ≈ steady rain.</p>
   */
  private static void configureRain(ParticleEmitter2D emitter, VnParticleCommand cmd, double width, double height) {
    double i = scaleIntensity(cmd.getIntensity());
    double speedScale = cmd.getSpeedScale();

    emitter.setEmitting(true);
    emitter.setZ(cmd.getLayer());
    // Spawn line straddles the top edge of the viewport. The vertical band
    // gives newly-spawned drops a small head-start so even the first frame
    // looks populated instead of an empty sky waiting for rain to arrive.
    emitter.setPosition(width * 0.5, -height * 0.18);
    emitter.setSpawnArea(-width * 0.72, width * 0.72, -height * 0.08, height * 0.05);
    emitter.setMaxParticles(clampMax((int) Math.round(440 * i)));
    emitter.setEmissionRate(380.0 * i);

    // Lifetime tuned so a drop traverses the full visible scene at default
    // speed — no more bottom band of empty space below the rain front.
    emitter.setLifeRange(0.95, 1.30);
    emitter.setSizeRange(1.2, 2.0, 0.95);

    // Mostly straight down. The previous 82–94° cone collapsed to dot-like
    // streaks because the rotation bug masked any orientation; with the bug
    // fixed, a slightly wider cone reads as natural variance.
    emitter.setAngleRange(84.0, 96.0);
    emitter.setSpeedRange(950.0 * speedScale, 1200.0 * speedScale);

    // Real rain hits terminal velocity quickly. A modest gravity gives a
    // subtle accel without the previous "second half is twice as fast as the
    // first half" inconsistency.
    emitter.setGravity(220.0);
    emitter.setWindX(cmd.getWindX());
    emitter.setAdditive(false);
    emitter.setTexture(null);
    emitter.setRenderMode(ParticleEmitter2D.RenderMode.STREAK);
    emitter.setStreakLengthScale(0.060);

    // Cool, slightly desaturated blue → fades transparent. Higher start alpha
    // makes the rain read as actual weather instead of a faint shimmer.
    setColors(emitter, cmd, /*r*/0.78, /*g*/0.86, /*b*/0.98,
        /*startA*/0.62, /*endR*/0.62, /*endG*/0.74, /*endB*/0.92, /*endA*/0.0);
  }

  // ──────────────────────────────────────────────────────────────────────────
  //  SAKURA
  // ──────────────────────────────────────────────────────────────────────────

  /**
   * Soft pink petals drifting across the scene. Particles are drawn using the
   * nine bundled {@link #SAKURA_PETAL_TEXTURES petal sprite variants} so the
   * effect reads as actual sakura instead of generic pink blobs. The preset
   * uses a broad top spawn strip, long lifetimes, and mostly downward angles
   * so petals linger without looking like snow. Use {@code wind=} to steer
   * the fall across the frame; tint is intentionally not multiplied onto the
   * sprites so the hand-drawn pinks come through cleanly.
   */
  private static void configureSakura(ParticleEmitter2D emitter, VnParticleCommand cmd, double width, double height) {
    double i = scaleIntensity(cmd.getIntensity());
    double speedScale = cmd.getSpeedScale();

    emitter.setEmitting(true);
    emitter.setZ(cmd.getLayer());
    emitter.setPosition(width * 0.5, -height * 0.08);
    emitter.setSpawnArea(-width * 0.58, width * 0.58, -height * 0.02, height * 0.16);
    emitter.setMaxParticles(clampMax((int) Math.round(110 * i)));
    emitter.setEmissionRate(20.0 * i);

    // Petals are detailed sprites — give them a long lifetime so they read as
    // a slow drift, and a chunkier on-screen size so the variation between
    // petal shapes is visible.
    emitter.setLifeRange(6.0, 10.0);
    emitter.setSizeRange(18.0, 34.0, 0.95);
    emitter.setAngleRange(68.0, 118.0);
    emitter.setSpeedRange(28.0 * speedScale, 72.0 * speedScale);
    emitter.setGravity(22.0);
    emitter.setWindX(cmd.getWindX());
    emitter.setAdditive(false);

    // Bind the petal texture pool. The emitter randomly picks one of the nine
    // sprites per particle and tumbles each one via its rotationSpeed.
    emitter.setTextures(SAKURA_PETAL_TEXTURES);

    // Colour is preserved for HUD/debug parity; only alpha actually affects
    // textured particles, so this primarily controls the per-particle fade
    // curve. Start fully visible and fade smoothly to zero.
    setColors(emitter, cmd, /*r*/1.0, /*g*/0.70, /*b*/0.82,
        /*startA*/1.0, /*endR*/1.0, /*endG*/0.62, /*endB*/0.78, /*endA*/0.0);
  }

  // ──────────────────────────────────────────────────────────────────────────
  //  FIREFLIES
  // ──────────────────────────────────────────────────────────────────────────

  /**
   * Sparse warm glows for night scenes. Fireflies spawn in the lower-middle of
   * the viewport and rise gently with additive blending, so even low intensity
   * values remain readable without flooding the scene.
   */
  private static void configureFireflies(ParticleEmitter2D emitter, VnParticleCommand cmd, double width, double height) {
    double i = scaleIntensity(cmd.getIntensity());
    double speedScale = cmd.getSpeedScale();

    emitter.setEmitting(true);
    emitter.setZ(cmd.getLayer());
    emitter.setPosition(width * 0.5, height * 0.62);
    emitter.setSpawnArea(-width * 0.46, width * 0.46, -height * 0.20, height * 0.24);
    emitter.setMaxParticles(clampMax((int) Math.round(48 * i)));
    emitter.setEmissionRate(8.0 * i);

    emitter.setLifeRange(3.2, 6.0);
    emitter.setSizeRange(3.5, 7.0, 0.45);
    emitter.setAngleRange(210.0, 330.0);
    emitter.setSpeedRange(8.0 * speedScale, 26.0 * speedScale);
    emitter.setGravity(-10.0);
    emitter.setWindX(cmd.getWindX());
    emitter.setAdditive(true);
    emitter.setTexture(null);

    setColors(emitter, cmd, /*r*/1.0, /*g*/0.92, /*b*/0.32,
        /*startA*/0.90, /*endR*/0.55, /*endG*/1.0, /*endB*/0.42, /*endA*/0.0);
  }

  // ──────────────────────────────────────────────────────────────────────────
  //  DUST
  // ──────────────────────────────────────────────────────────────────────────

  /**
   * Subtle floating motes for sunbeams, interiors, and old rooms. Dust fills
   * the whole scene, drifts slowly upward, and uses very low alpha so it adds
   * texture without becoming visual noise.
   */
  private static void configureDust(ParticleEmitter2D emitter, VnParticleCommand cmd, double width, double height) {
    double i = scaleIntensity(cmd.getIntensity());
    double speedScale = cmd.getSpeedScale();

    emitter.setEmitting(true);
    emitter.setZ(cmd.getLayer());
    emitter.setPosition(width * 0.5, height * 0.5);
    emitter.setSpawnArea(-width * 0.52, width * 0.52, -height * 0.52, height * 0.52);
    emitter.setMaxParticles(clampMax((int) Math.round(180 * i)));
    emitter.setEmissionRate(18.0 * i);

    emitter.setLifeRange(6.0, 11.0);
    emitter.setSizeRange(1.2, 3.2, 0.65);
    emitter.setAngleRange(235.0, 305.0);
    emitter.setSpeedRange(5.0 * speedScale, 18.0 * speedScale);
    emitter.setGravity(-4.0);
    emitter.setWindX(cmd.getWindX());
    emitter.setAdditive(true);
    emitter.setTexture(null);

    setColors(emitter, cmd, /*r*/1.0, /*g*/0.88, /*b*/0.64,
        /*startA*/0.22, /*endR*/1.0, /*endG*/0.92, /*endB*/0.74, /*endA*/0.0);
  }

  // ──────────────────────────────────────────────────────────────────────────
  //  LEAVES
  // ──────────────────────────────────────────────────────────────────────────

  /**
   * Autumn leaves and broad foreground debris. Larger particles, faster fall,
   * and a long lifetime make this read as sparse leaves instead of rain.
   */
  private static void configureLeaves(ParticleEmitter2D emitter, VnParticleCommand cmd, double width, double height) {
    double i = scaleIntensity(cmd.getIntensity());
    double speedScale = cmd.getSpeedScale();

    emitter.setEmitting(true);
    emitter.setZ(cmd.getLayer());
    emitter.setPosition(width * 0.5, -height * 0.12);
    emitter.setSpawnArea(-width * 0.64, width * 0.64, -height * 0.06, height * 0.08);
    emitter.setMaxParticles(clampMax((int) Math.round(90 * i)));
    emitter.setEmissionRate(18.0 * i);

    emitter.setLifeRange(4.5, 8.0);
    emitter.setSizeRange(7.0, 15.0, 0.80);
    emitter.setAngleRange(62.0, 118.0);
    emitter.setSpeedRange(42.0 * speedScale, 96.0 * speedScale);
    emitter.setGravity(54.0);
    emitter.setWindX(cmd.getWindX());
    emitter.setAdditive(false);
    emitter.setTexture(null);

    setColors(emitter, cmd, /*r*/0.95, /*g*/0.42, /*b*/0.14,
        /*startA*/0.90, /*endR*/0.62, /*endG*/0.24, /*endB*/0.08, /*endA*/0.0);
  }

  // ──────────────────────────────────────────────────────────────────────────
  //  Neutral fallback
  // ──────────────────────────────────────────────────────────────────────────

  /**
   * Mild settings for a preset without a method of its own, so that a new preset is visible at once. All
   * current presets have one.
   */
  private static void configureNeutral(ParticleEmitter2D emitter, VnParticleCommand cmd, double width, double height) {
    double i = scaleIntensity(cmd.getIntensity());
    double speedScale = cmd.getSpeedScale();

    emitter.setEmitting(true);
    emitter.setZ(cmd.getLayer());
    emitter.setPosition(width * 0.5, height * 0.5);
    emitter.clearSpawnArea();
    emitter.setMaxParticles(clampMax((int) Math.round(120 * i)));
    emitter.setEmissionRate(20.0 * i);
    emitter.setLifeRange(2.0, 4.0);
    emitter.setSizeRange(2.0, 5.0, 0.6);
    emitter.setAngleRange(0.0, 360.0);
    emitter.setSpeedRange(40.0 * speedScale, 90.0 * speedScale);
    emitter.setGravity(0.0);
    emitter.setWindX(cmd.getWindX());
    emitter.setAdditive(true);
    emitter.setTexture(null);
    setColors(emitter, cmd, 1.0, 1.0, 1.0, 0.8, 1.0, 1.0, 1.0, 0.0);
  }

  // ──────────────────────────────────────────────────────────────────────────
  //  Shared helpers
  // ──────────────────────────────────────────────────────────────────────────

  /**
   * Maps an intensity from 0 through 1 to a factor from 0.1 through 1, so that an effect with the lowest
   * intensity is still visible.
   */
  private static double scaleIntensity(float intensity) {
    double t = Math.max(0.0, Math.min(1.0, intensity));
    // Floor at 0.1 so requesting "on" with a tiny intensity still emits.
    return 0.10 + 0.90 * t;
  }

  /** Limits a number of particles to 1 through {@link #DEFAULT_MAX_PARTICLES}. */
  private static int clampMax(int n) {
    return Math.max(1, Math.min(DEFAULT_MAX_PARTICLES, n));
  }

  /** Returns a width or height, or the fallback if it is 1 or less or not finite. */
  private static double sanitizeDimension(double value, double fallback) {
    return Double.isFinite(value) && value > 1.0 ? value : fallback;
  }

  /**
   * Sets the colors at the beginning and end of a particle's life, all from 0 through 1.
   *
   * <p>A tint of the command replaces both colors. The particles keep the opacities of the preset, so tinted
   * snow still fades out. If the tint has an opacity of its own, it is multiplied; an opacity of 0 is ignored,
   * because a color without an alpha part shouldn't make the effect invisible.
   */
  private static void setColors(
      ParticleEmitter2D emitter,
      VnParticleCommand cmd,
      double startR, double startG, double startB, double startA,
      double endR,   double endG,   double endB,   double endA) {

    double opacity = cmd.getOpacityScale();
    Integer tint = cmd.getTintArgb();

    if (tint != null) {
      double tr = ((tint >> 16) & 0xFF) / 255.0;
      double tg = ((tint >> 8)  & 0xFF) / 255.0;
      double tb = ((tint)       & 0xFF) / 255.0;
      // Honour the alpha channel of the tint if non-zero; otherwise keep the
      // preset's start alpha (so users can specify tint=#ffaaff without
      // accidentally killing visibility).
      int tintA = (tint >>> 24) & 0xFF;
      double aMul = tintA == 0 ? 1.0 : (tintA / 255.0);
      startR = tr; startG = tg; startB = tb;
      endR   = tr; endG   = tg; endB   = tb;
      startA *= aMul;
      endA   *= aMul;
    }

    emitter.setStartColor(startR, startG, startB, startA * opacity);
    emitter.setEndColor(endR, endG, endB, endA * opacity);
  }
}
