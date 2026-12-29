package com.jvn.android;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.jvn.core.assets.AssetCatalog;
import com.jvn.core.assets.AssetManager;
import com.jvn.core.assets.AssetPaths;
import com.jvn.core.assets.ClasspathAssetManager;
import com.jvn.core.assets.OverlayAssetManager;
import com.jvn.core.assets.PackFileAssetManager;
import com.jvn.core.config.ApplicationConfig;
import com.jvn.core.engine.Engine;
import com.jvn.render.RenderSurface;

/**
 * Sets up the engine, the assets and the drawing of a game on Android.
 *
 * <p>This is a scaffold and not a supported way to play a game: {@link AndroidRenderSurface} needs native
 * methods that don't exist yet, so {@link #initialize} can't succeed. An activity would create this object and
 * pass its own events on to {@link #pause()}, {@link #resume()} and {@link #destroy()}.
 *
 * <p>Assets come from the {@code assets.pack} of the game and, for whatever it doesn't contain, from the
 * classpath.
 */
@SuppressWarnings("NullAway")
public class AndroidLauncher {
  private static final Logger log = LoggerFactory.getLogger(AndroidLauncher.class);

  private Engine engine;
  private AndroidGameLoop gameLoop;
  private RenderSurface surface;

  /**
   * Creates the surface and the engine, makes the assets available to the whole program and starts the game
   * loop.
   *
   * @param appContext Android's {@code android.content.Context}, which isn't typed because the module doesn't
   *     depend on Android
   * @param config configuration of the game
   * @throws RuntimeException if one of the steps throws an exception
   */
  public void initialize(Object appContext, ApplicationConfig config) {
    try {
      log.info("Initializing Android launcher for game: {}", config.title());

      // Create render surface from Android SurfaceView
      surface = new AndroidRenderSurface(appContext);

      // Set up asset loading: packed assets with classpath fallback
      AssetManager assetManager = createAssetManager();

      // Initialize the engine
      engine = new Engine(config);
      engine.start();
      AssetCatalog.setDefaultManager(assetManager);

      // Create Android renderer with asset manager for image loading
      AndroidRenderer renderer = new AndroidRenderer(surface, assetManager);

      // Start the game loop
      gameLoop = new AndroidGameLoop(engine, renderer, surface);
      gameLoop.start();

      log.info("Android game loop started");
    } catch (Exception e) {
      log.error("Failed to initialize Android launcher", e);
      throw new RuntimeException("Android launcher initialization failed", e);
    }
  }

  /**
   * Pause the game (called from Activity.onPause).
   */
  public void pause() {
    if (gameLoop != null) {
      gameLoop.pause();
    }
  }

  /**
   * Resume the game (called from Activity.onResume).
   */
  public void resume() {
    if (gameLoop != null) {
      gameLoop.resume();
    }
  }

  /**
   * Destroy the game (called from Activity.onDestroy).
   */
  public void destroy() {
    if (gameLoop != null) {
      gameLoop.stop();
      gameLoop = null;
    }
    if (engine != null) {
      engine.stop();
      engine = null;
    }
    if (surface != null) {
      surface.dispose();
      surface = null;
    }
  }

  /**
   * Creates the assets from the packed file with the classpath as fallback. If the packed file can't be opened,
   * a warning is logged and only the classpath is used.
   */
  private AssetManager createAssetManager() {
    try {
      // Try to load packed assets first
      String packPath = AssetPaths.BASE + "assets.pack";
      PackFileAssetManager packAssets = new PackFileAssetManager(packPath);
      return new OverlayAssetManager(packAssets, new ClasspathAssetManager());
    } catch (Exception e) {
      log.warn("Failed to load packed assets, falling back to classpath", e);
      return new ClasspathAssetManager();
    }
  }
}
