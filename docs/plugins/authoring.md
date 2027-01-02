# Authoring your first plugin

This guide creates a plugin with a VNS command and an editor action.

## 1. Create the project

Use JDK 21. First build the API from a JVN checkout. The following commands use
the checkout root as the working directory and a separate Gradle build in
`greeter/`. Keep the plugin out of the engine's module list.

```bash
./gradlew :plugin-api:jar
mkdir -p greeter/src/main/java/dev/example/greeter greeter/src/main/resources
```

In `greeter/settings.gradle.kts` name the build.

```kotlin
rootProject.name = "greeter"
```

In `greeter/build.gradle.kts` point at the API JAR that Gradle just created. The
JAR filename follows the engine release. The manifest below uses the independent
[Plugin API version](api-reference.md).

```kotlin
plugins { java }
version = "1.0.0"
repositories { mavenCentral() }
java { toolchain { languageVersion.set(JavaLanguageVersion.of(21)) } }
dependencies {
  compileOnly(files("../modules/plugin-api/build/libs/plugin-api-0.13.0.jar"))
  compileOnly("org.slf4j:slf4j-api:2.0.13")
}
```

JVN supplies both libraries at runtime. A plugin already included as an engine
subproject can instead use `compileOnly(project(":plugin-api"))` for both, as in
[the example plugin](../../modules/plugin-example/build.gradle.kts).

## 2. Add the manifest

Create `greeter/src/main/resources/jvn-plugin.json`.

```json
{
  "id": "dev.example.greeter",
  "name": "Greeter",
  "version": "1.0.0",
  "jvnApi": "1.x",
  "entrypoint": "dev.example.greeter.GreeterPlugin",
  "vendor": "Example Studio",
  "capabilities": ["script.command", "editor.tool"]
}
```

Capabilities are enforced. Accessing an undeclared registry fails initialization and removes registrations already created by that plugin.

## 3. Implement the entry point

Save this class in `greeter/src/main/java/dev/example/greeter/GreeterPlugin.java`.

```java
package dev.example.greeter;

import com.jvn.plugin.api.JvnPlugin;
import com.jvn.plugin.api.PluginContext;
import com.jvn.plugin.api.editor.EditorTool;
import com.jvn.plugin.api.editor.EditorToolContext;
import com.jvn.plugin.api.script.ScriptCommandResult;
import java.util.Map;

public final class GreeterPlugin implements JvnPlugin {
  @Override
  public void initialize(PluginContext context) {
    context.registries().scriptCommands().register("greeter.hello", invocation -> {
      String name = invocation.arguments().isEmpty() ? "world" : invocation.arguments().get(0);
      context.logger().info("Hello, {}", name);
      return new ScriptCommandResult(true, name, Map.of("greeter.name", name));
    });

    context.registries().editorTools().register("greeter.open", new EditorTool() {
      public String label() { return "Run Greeter"; }
      public void open(EditorToolContext editor) {
        context.logger().info("Greeter opened for {}", editor.projectDirectory());
      }
    });
  }
}
```

Registration IDs should be namespaced and stable. Changing one is a breaking change for scripts or settings that refer to it.

## 4. Build and install

```bash
./gradlew -p greeter jar
jar tf greeter/build/libs/greeter-1.0.0.jar
```

Check for `jvn-plugin.json` at the archive root and
`dev/example/greeter/GreeterPlugin.class`. Install the JAR once, either in
`<project>/plugins/` or in `~/.jvn/plugins/`. Reopen the project after installation.

The safer installation path is **Engine Hub → Engine → Plugins → Manage Plugins**. It verifies the
manifest, Plugin API range, and entrypoint class presence without starting plugin code, then stages
and atomically installs the verified JAR into the user or current-project plugin folder. The manager
also reports duplicate IDs and missing dependencies, shows a SHA-256 fingerprint, and can disable a
bundle without deleting it. The editor performs the full entrypoint-type and constructor preflight
when it reloads the project.

## 5. Use it

Editor tools appear under **Tools → Plugins**. Script commands use the plugin provider followed by the registered command and arguments:

```vns
[plugin greeter.hello "Ada Lovelace"]
narrator: Hello, ${greeter.name}!
```

Run the game and look for **Hello, Ada Lovelace!**. The runtime copies the
`variables` map into VNS. A return value alone would leave `greeter.name` unset.
Try `[plugin greeter.hello]` with no argument to check the fallback name.

## 6. Test it

Keep plugin business logic independent from JavaFX. Unit-test handlers directly, then test host behavior using `PluginHost` with a `BundledPluginProvider`. Verify manifests, capabilities, configuration defaults, lifecycle cleanup, malformed arguments, and resources released from `stop()`.

The repository tests in `modules/plugin-runtime/src/test` demonstrate dependency ordering, cleanup, capability enforcement, bundle verification, and failure isolation.

## Add an animation easing

Import `com.jvn.plugin.api.animation.AnimationEasingDefinition` and add this call inside `initialize`.

```java
context.contribute().animations().easing("greeter.friendly-pop",
    AnimationEasingDefinition.easing("Friendly Pop")
        .parameter("strength", 1.0, AnimationEasingDefinition.range(0.0, 2.0))
        .evaluate(frame -> frame.progress()
            + Math.sin(frame.progress() * Math.PI) * frame.parameter("strength") * 0.15));
```

Add `animation.easing` to the manifest capabilities and set `jvnApi` to `>=1.1.0 <2.0.0`. See [Animation Easing Extensions](animation-extensions.md) for metadata, parameter validation, timeline syntax, editor discovery, testing, and performance rules.
