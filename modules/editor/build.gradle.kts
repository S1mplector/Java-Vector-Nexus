import java.util.Base64
import java.awt.image.BufferedImage
import java.awt.Color
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Properties
import org.gradle.api.artifacts.component.ProjectComponentIdentifier
import org.gradle.api.artifacts.transform.CacheableTransform
import org.gradle.api.artifacts.transform.InputArtifact
import org.gradle.api.artifacts.transform.TransformAction
import org.gradle.api.artifacts.transform.TransformOutputs
import org.gradle.api.artifacts.transform.TransformParameters
import org.gradle.api.artifacts.type.ArtifactTypeDefinition.ARTIFACT_TYPE_ATTRIBUTE
import org.gradle.api.file.FileSystemLocation
import org.gradle.api.provider.Provider
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.model.ObjectFactory
import org.gradle.api.tasks.Classpath
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.JavaExec
import org.gradle.process.CommandLineArgumentProvider
import javax.inject.Inject

plugins {
  application
  id("net.ltgt.errorprone") version "4.0.1"
}

sourceSets.named("main") {
  java.srcDir(rootProject.file("modules/performance/src/main/java"))
  java.srcDir(rootProject.file("modules/artwork/src/main/java"))
  resources.srcDir(rootProject.file("modules/artwork/src/main/resources"))
}

dependencies {
  implementation(project(":licensing"))
  implementation(project(":core"))
  implementation(project(":plugin-runtime"))
  implementation(project(":plugin-pikupiku"))
  implementation(project(":fx"))
  implementation(project(":branding"))
  implementation(project(":audio"))
  implementation(project(":scripting"))
  implementation("org.fxmisc.richtext:richtextfx:0.11.2")
  implementation("org.eclipse.jgit:org.eclipse.jgit:7.3.0.202506031305-r")
  implementation("org.eclipse.jgit:org.eclipse.jgit.ssh.apache:7.3.0.202506031305-r")
  implementation("net.i2p.crypto:eddsa:0.3.0")
  implementation("net.java.dev.jna:jna:5.19.1")
  implementation("net.java.dev.jna:jna-platform:5.19.1")
  runtimeOnly("ch.qos.logback:logback-classic:1.5.6")

  testImplementation(testFixtures(project(":fx")))
  testImplementation(project(":runtime"))

  errorprone("com.google.errorprone:error_prone_core:2.28.0")
  errorprone("com.uber.nullaway:nullaway:0.11.0")
}

tasks.withType<JavaCompile>().configureEach {
  (options as org.gradle.api.plugins.ExtensionAware).extensions
    .findByType(net.ltgt.gradle.errorprone.ErrorProneOptions::class.java)
    ?.also { ep ->
      ep.disableAllChecks.set(true)
      ep.check("NullAway", net.ltgt.gradle.errorprone.CheckSeverity.WARN)
      ep.option("NullAway:AnnotatedPackages", "com.jvn.editor")
    }
}

application {
  mainClass.set("com.jvn.editor.EditorLauncher")
}

tasks.named<Test>("test") {
  // All window tests share one process. With Gradle's default of 512 MB they came within a megabyte of the limit, and
  // some runs failed with an OutOfMemoryError.
  maxHeapSize = "1g"
}

tasks.register("printRuntimeCp") {
  doLast {
    println(sourceSets.main.get().runtimeClasspath.files.joinToString(File.pathSeparator) { it.absolutePath })
  }
}

val whiteTutorialBackgrounds = tasks.register("generateWhiteTutorialBackgrounds") {
  val output = layout.buildDirectory.dir("generated/tutorial-backgrounds")
  outputs.dir(output)
  doLast {
    val folder = output.get().asFile.resolve("com/jvn/editor/templates/new-project/demo-assets/demo_bg")
    folder.mkdirs()
    val image = BufferedImage(1920, 1080, BufferedImage.TYPE_INT_RGB)
    val graphics = image.createGraphics()
    graphics.color = Color.WHITE
    graphics.fillRect(0, 0, image.width, image.height)
    graphics.dispose()
    listOf("game.png", "menu.png").forEach { javax.imageio.ImageIO.write(image, "png", folder.resolve(it)) }
  }
}

val tutorialReference = tasks.register("generateTutorialReference") {
  val docs = rootProject.file("docs")
  val pages = fileTree(docs) { include("**/*.md") }
  val courseImages = fileTree(docs) { include("assets/images/tutorial/*.png") }
  val reader = layout.projectDirectory.dir("src/tutorial-reference")
  val output = layout.buildDirectory.file("generated/tutorial-reference/engine-reference.html")
  inputs.files(pages, courseImages).withPathSensitivity(PathSensitivity.RELATIVE)
  inputs.dir(reader)
  outputs.file(output)
  doLast {
    val texts = pages.files.sorted().associate { "docs/" + it.relativeTo(docs).invariantSeparatorsPath to it.readText() }
    val json = groovy.json.JsonOutput.toJson(texts).replace("<", "\\u003c")
    val images = courseImages.files.sorted().associate {
      "docs/" + it.relativeTo(docs).invariantSeparatorsPath to
          "data:image/png;base64," + Base64.getEncoder().encodeToString(it.readBytes())
    }
    val license = reader.file("vendor/LICENSE").asFile.readText()
    val markdown = reader.file("vendor/markdown-it.min.js").asFile.readText()
    val html = reader.file("index.html").asFile.readText()
      .replace("/* MARKDOWN_LIBRARY */", "/* $license */\n$markdown")
      .replace("/* ENGINE_PAGES */", json)
      .replace("/* COURSE_IMAGES */", groovy.json.JsonOutput.toJson(images))
    output.get().asFile.apply { parentFile.mkdirs(); writeText(html) }
  }
}

tasks.named<ProcessResources>("processResources") {
  from(tutorialReference) {
    into("com/jvn/editor/templates/new-project/guided-tutorial")
  }
  from(project(":fx").file("src/main/java/com/jvn/fx/menu/GlassDockBar.java")) {
    into("com/jvn/editor/templates/new-project/guided-tutorial/scripts/tutorial/examples")
  }
  from(whiteTutorialBackgrounds)
  from(rootProject.file("misc/demo-assets")) {
    exclude("demo_bg/**")
    into("com/jvn/editor/templates/new-project/demo-assets")
  }
}

abstract class JavaFxModuleArgumentProvider @Inject constructor(objects: ObjectFactory) : CommandLineArgumentProvider {
  @get:Classpath
  val javafxClasspath: ConfigurableFileCollection = objects.fileCollection()

  @get:Input
  val modules = objects.listProperty(String::class.java)

  override fun asArguments(): Iterable<String> {
    val javafxFiles = javafxClasspath.files.sortedBy { it.name }
    if (javafxFiles.isEmpty()) {
      throw GradleException("No JavaFX runtime jars found on the editor runtime classpath.")
    }
    return listOf(
      "--module-path",
      javafxFiles.joinToString(File.pathSeparator) { it.absolutePath },
      "--add-modules",
      modules.get().joinToString(",")
    )
  }
}

fun JavaExec.configureJavaFxRuntime() {
  val fxModules = listOf(
    "javafx.controls",
    "javafx.graphics",
    "javafx.base",
    "javafx.media",
    "javafx.swing",
    "javafx.fxml"
  )
  val runtimeClasspath = classpath
  val javafxFiles = runtimeClasspath.filter { file ->
    file.name.startsWith("javafx-") && file.name.endsWith(".jar")
  }
  val nonJavafxFiles = runtimeClasspath.filter { file ->
    !(file.name.startsWith("javafx-") && file.name.endsWith(".jar"))
  }

  // Keep non-JavaFX dependencies on the classpath to avoid JPMS split-package
  // issues (e.g. vorbisspi/mp3spi both exporting javazoom.spi).
  classpath = nonJavafxFiles

  jvmArgumentProviders.add(objects.newInstance(JavaFxModuleArgumentProvider::class.java).apply {
    javafxClasspath.from(javafxFiles)
    modules.set(fxModules)
  })
  configureGraphicsPipelineAtProcessStart()
}

fun requestedGraphicsModeForLaunch(): String {
  val explicitProperty = System.getProperty("jvn.graphics.mode")?.trim().orEmpty()
  if (explicitProperty.isNotEmpty()) return explicitProperty
  val explicitEnvironment = System.getenv("JVN_GRAPHICS_MODE")?.trim().orEmpty()
  if (explicitEnvironment.isNotEmpty()) return explicitEnvironment

  val preferencesFile = File(
    System.getProperty("user.home", "."),
    ".jvn-editor/editor-preferences.properties")
  if (!preferencesFile.isFile) return "auto"
  return try {
    val properties = Properties()
    preferencesFile.inputStream().use(properties::load)
    properties.getProperty("graphics.mode", "auto").trim().ifEmpty { "auto" }
  } catch (_: Exception) {
    "auto"
  }
}

fun JavaExec.configureGraphicsPipelineAtProcessStart() {
  when (requestedGraphicsModeForLaunch().lowercase()) {
    "gpu", "hardware", "accelerated", "prefer-gpu" -> {
      systemProperty("jvn.graphics.mode", "hardware")
      val os = System.getProperty("os.name", "").lowercase()
      val prismOrder = when {
        os.contains("win") -> "d3d,sw"
        os.contains("mac") -> "es2,sw"
        else -> "es2,sw"
      }
      systemProperty("prism.order", prismOrder)
    }
    "sw", "software", "compatibility" -> {
      systemProperty("jvn.graphics.mode", "software")
      systemProperty("prism.order", "sw")
    }
    else -> systemProperty("jvn.graphics.mode", "auto")
  }
}

fun JavaExec.configureFlightRecordingForLaunch() {
  val requested = System.getenv("JVN_PROFILE_JFR")?.trim()?.lowercase()
  if (requested !in setOf("1", "true", "yes", "on")) return
  val os = System.getProperty("os.name", "").lowercase()
  val userHome = File(System.getProperty("user.home", "."))
  val configuredProfileDir = System.getenv("JVN_PROFILE_DIR")?.trim().orEmpty()
  val profileDir = if (configuredProfileDir.isNotEmpty()) File(configuredProfileDir) else when {
    os.contains("win") -> File(System.getenv("LOCALAPPDATA") ?: userHome.path, "JVN Engine Hub/profiles")
    os.contains("mac") -> File(userHome, "Library/Application Support/JVN Engine Hub/profiles")
    else -> File(System.getenv("XDG_STATE_HOME") ?: File(userHome, ".local/state").path,
      "jvn-engine-hub/profiles")
  }
  profileDir.mkdirs()
  val timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"))
  val recording = File(profileDir, "editor-$timestamp.jfr")
  jvmArgs("-XX:StartFlightRecording=filename=${recording.absolutePath},settings=profile,dumponexit=true")
  systemProperty("prism.verbose", "true")
  logger.lifecycle("JVN Java Flight Recorder: ${recording.absolutePath}")
}

fun JavaExec.configureManagedJvmLaunchSettings() {
  val defaultFile = File(System.getProperty("user.home", "."), ".jvn/jvm-launch.args")
  val argumentsFile = providers.environmentVariable("JVN_APP_JAVA_OPTS_FILE")
    .map(::File)
    .orElse(defaultFile)
  inputs.file(argumentsFile)
    .withPropertyName("jvnManagedJvmArguments")
    .optional()
  jvmArgumentProviders.add(CommandLineArgumentProvider {
    val file = argumentsFile.get()
    if (!file.isFile) emptyList()
    else file.readLines().map(String::trim).filter(String::isNotEmpty)
  })
}

fun JavaExec.forwardHubLaunchSystemProps() {
  listOf(
    "jvn.hub.safeMode",
    "jvn.editor.safeMode",
    "jvn.launcher.safeMode",
    "jvn.help.safeMode",
    "jvn.hub.developerMode",
    "jvn.editor.developerMode",
    "jvn.launcher.developerMode",
    "jvn.help.developerMode"
  ).forEach { key ->
    val value = System.getProperty(key)
    if (!value.isNullOrBlank()) {
      systemProperty(key, value)
    }
  }
}

// A running JVM reads jar entries lazily. Gradle may rewrite a project jar in place
// when building a game while the editor is open. Pin the editor and its project
// dependencies in Gradle's immutable transform cache for the lifetime of the JVM.
@CacheableTransform
abstract class EditorLaunchJar : TransformAction<TransformParameters.None> {
  @get:InputArtifact
  @get:PathSensitive(PathSensitivity.NAME_ONLY)
  abstract val archive: Provider<FileSystemLocation>

  override fun transform(outputs: TransformOutputs) {
    val source = archive.get().asFile
    source.copyTo(outputs.file(source.name))
  }
}

dependencies.registerTransform(EditorLaunchJar::class) {
  from.attribute(ARTIFACT_TYPE_ATTRIBUTE, "jar")
  to.attribute(ARTIFACT_TYPE_ATTRIBUTE, "jvn-editor-launch-jar")
}

val editorDependencies = configurations.runtimeClasspath.get().incoming
val projectJars = editorDependencies.artifactView {
  componentFilter { it is ProjectComponentIdentifier }
}.files
val externalLibraries = editorDependencies.artifactView {
  componentFilter { it !is ProjectComponentIdentifier }
}.files
val editorJars = files(tasks.named("jar"), projectJars)
val pinnedEditorJars = configurations.detachedConfiguration(dependencies.create(editorJars))
  .incoming.artifactView {
    attributes.attribute(ARTIFACT_TYPE_ATTRIBUTE, "jvn-editor-launch-jar")
  }.files
val editorLaunchClasspath = pinnedEditorJars + externalLibraries

// Ensure JavaFX modules are available at runtime when launching via :editor:run
// This avoids the "JavaFX runtime components are missing" error.
tasks.named<JavaExec>("run") {
  classpath = editorLaunchClasspath
  if (System.getProperty("os.name").startsWith("Mac")) {
    val icon = layout.projectDirectory.file("src/main/resources/com/jvn/editor/images/jvn_editor_icon.png").asFile
    jvmArgs("-Xdock:name=JVN Editor", "-Xdock:icon=${icon.absolutePath}")
  }
  configureJavaFxRuntime()
  configureFlightRecordingForLaunch()
  configureManagedJvmLaunchSettings()
  systemProperty("jvn.version", rootProject.version.toString())
  forwardHubLaunchSystemProps()
}

tasks.register<JavaExec>("runLauncher") {
  group = "application"
  description = "Runs the standalone JVN launcher application."
  classpath = editorLaunchClasspath
  mainClass.set("com.jvn.editor.JvnLauncherApp")
  workingDir = rootProject.projectDir
  systemProperty("jvn.version", rootProject.version.toString())
  configureFlightRecordingForLaunch()
  configureManagedJvmLaunchSettings()
  forwardHubLaunchSystemProps()
  configureJavaFxRuntime()
}

val fastLaunchDirectory = rootProject.layout.buildDirectory.dir("fast-launch/editor")

tasks.register("prepareFastLaunch") {
  group = "application"
  description = "Compiles the editor and writes reusable direct-launch classpath metadata."
  dependsOn(tasks.named("classes"))
  val runtimeClasspath = editorLaunchClasspath
  inputs.property("engineVersion", rootProject.version.toString())
  inputs.property("workspacePath", rootProject.projectDir.absolutePath)
  inputs.files(runtimeClasspath)
  outputs.dir(fastLaunchDirectory)
  doLast {
    val outputDir = fastLaunchDirectory.get().asFile
    val javafxFiles = runtimeClasspath.files
      .filter { it.name.startsWith("javafx-") && it.name.endsWith(".jar") }
      .sortedBy { it.absolutePath }
    val classpathFiles = runtimeClasspath.files
      .filterNot { it in javafxFiles }
      .sortedBy { it.absolutePath }
    if (javafxFiles.isEmpty()) {
      throw GradleException("No JavaFX runtime jars found for fast editor launch.")
    }
    outputDir.mkdirs()
    outputDir.resolve("classpath.txt").writeText(
      classpathFiles.joinToString("\n", postfix = "\n") { it.absolutePath })
    outputDir.resolve("module-path.txt").writeText(
      javafxFiles.joinToString("\n", postfix = "\n") { it.absolutePath })
    outputDir.resolve("version.txt").writeText(rootProject.version.toString() + "\n")
  }
}

fun JavaExec.forwardDocsScreenshotSystemProps() {
  listOf(
    "jvn.docs.profile",
    "jvn.docs.screenshots.shots",
    "jvn.docs.screenshots.annotate",
    "jvn.docs.screenshots.includeRaw",
    "jvn.docs.screenshots.updateDocs",
    "jvn.docs.screenshots.contactSheet",
    "jvn.repoRoot"
  ).forEach { key ->
    val value = System.getProperty(key)
    if (!value.isNullOrBlank()) {
      systemProperty(key, value)
    }
  }
}

tasks.register<JavaExec>("generatePuppeteerDocsScreenshots") {
  group = "documentation"
  description = "Captures and annotates Puppeteer UI screenshots, then updates Puppeteer docs."
  classpath = sourceSets["main"].runtimeClasspath
  mainClass.set("com.jvn.editor.ui.actioneditor.docs.DocsScreenshotTool")
  workingDir = rootProject.projectDir
  jvmArgs("-Djvn.docs.profile=puppeteer")
  forwardDocsScreenshotSystemProps()
  configureJavaFxRuntime()
}

tasks.register<JavaExec>("generateImageTintDocsScreenshots") {
  group = "documentation"
  description = "Captures and annotates Scene Lighting Studio screenshots, then updates its docs."
  classpath = sourceSets["main"].runtimeClasspath
  mainClass.set("com.jvn.editor.ui.actioneditor.docs.DocsScreenshotTool")
  workingDir = rootProject.projectDir
  jvmArgs("-Djvn.docs.profile=image-tint")
  forwardDocsScreenshotSystemProps()
  configureJavaFxRuntime()
}

tasks.register<JavaExec>("generateSidebarDocsScreenshots") {
  group = "documentation"
  description = "Captures and annotates screenshots for sidebar utility docs."
  classpath = sourceSets["main"].runtimeClasspath
  mainClass.set("com.jvn.editor.ui.actioneditor.docs.DocsScreenshotTool")
  workingDir = rootProject.projectDir
  jvmArgs("-Djvn.docs.profile=asset-browser,project-explorer,image-attributes,image-tint,inspector,label-flow-map,layered-image-visualizer,layout-launcher,puppeteer-launcher,text-editor,version-control,vns-diagnostics,story-timeline")
  forwardDocsScreenshotSystemProps()
  configureJavaFxRuntime()
}

tasks.register<JavaExec>("generateCoreDocsScreenshots") {
  group = "documentation"
  description = "Captures and annotates screenshots for core editor docs."
  classpath = sourceSets["main"].runtimeClasspath
  mainClass.set("com.jvn.editor.ui.actioneditor.docs.DocsScreenshotTool")
  workingDir = rootProject.projectDir
  jvmArgs("-Djvn.docs.profile=welcome-center,run-console")
  forwardDocsScreenshotSystemProps()
  configureJavaFxRuntime()
}

tasks.register<JavaExec>("generateDocsScreenshots") {
  group = "documentation"
  description = "Captures and annotates docs screenshots for all configured editor profiles."
  classpath = sourceSets["main"].runtimeClasspath
  mainClass.set("com.jvn.editor.ui.actioneditor.docs.DocsScreenshotTool")
  workingDir = rootProject.projectDir
  forwardDocsScreenshotSystemProps()
  configureJavaFxRuntime()
}

// Probe uses the same JavaFX modules and early graphics configuration as the editor.
tasks.register<JavaExec>("probeGraphics") {
  group = "verification"
  description = "Starts JavaFX briefly and reports the initialized renderer and hardware capabilities."
  dependsOn(tasks.named("classes"))
  classpath = sourceSets["main"].runtimeClasspath
  mainClass.set("com.jvn.editor.GraphicsProbe")
  configureJavaFxRuntime()
}

tasks.register<JavaExec>("benchmarkGraphics") {
  group = "verification"
  description = "Measures JVN scene rendering under the selected preview pipeline."
  dependsOn(tasks.named("classes"))
  classpath = sourceSets["main"].runtimeClasspath
  mainClass.set("com.jvn.editor.RenderBenchmark")
  configureJavaFxRuntime()
}
