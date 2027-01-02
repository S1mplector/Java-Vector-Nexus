# Core Animation API

Use `com.jvn.core.animation` to play a Puppeteer clip against your own entities, preview
a frame without sound, or build a track from Java. For a story, the shorter route is
an [inline timeline](timeline-hand-coding.md). A JES scene has its own
[action interpreter](../../jes/timeline/jes-timeline.md).

## Run a clip in Java

This example needs the `core` module. It moves a plain entity from x = 0 to x = 120 in
600 milliseconds. At 300 ms it also sends a marker to the scene.

```java
import com.jvn.core.animation.*;
import com.jvn.core.scene2d.Entity2D;
import java.util.Map;

public class ClipExample {
    public static void main(String[] args) {
        Entity2D card = new Entity2D();
        TimelineData clip = new TimelineData("slide", 600);
        TimelineData.Track track = new TimelineData.Track("card");
        track.addKeyframe(TimelineData.Property.X,
            new TimelineData.Keyframe(0, 0, Easing.Type.LINEAR));
        track.addKeyframe(TimelineData.Property.X,
            new TimelineData.Keyframe(600, 120, Easing.Type.LINEAR));
        clip.addTrack(track);
        clip.addEventCue(new TimelineData.EventCue(300, "halfway", Map.of()));

        SceneAccessor scene = new SceneAccessor() {
            public Entity2D findEntity(String name) {
                return "card".equals(name) ? card : null;
            }
            public void onEventCue(String type, Map<String, String> payload) {
                System.out.println(type);
            }
        };
        TimelineRunner runner = new TimelineRunner(clip, scene);
        runner.setOnFinished(() -> System.out.println("done"));
        runner.applyFrame(300);
        System.out.println(card.getX());
        runner.update(300);
        runner.update(300);
        System.out.println(card.getX());
    }
}
```

Expect `60.0`, `halfway`, `done` and `120.0`, each on its own line. The first preview
shows the midpoint without firing the event or advancing playback. The first update
crosses the marker. The second reaches the final pose.

## Core Classes

### TimelineRunner

Create one runner per playback. In a game, call `update(deltaMs)` once per frame
with elapsed milliseconds. The two calls above stand in for a game loop.

| Task | API |
|---|---|
| Read the playhead | `getElapsedMs()` |
| Preview or scrub without cues | `applyFrame(timeMs)` |
| Notify an observer of frame changes | `setOnFrame(DoubleConsumer)` |
| Chain another clip on completion | `setOnFinished(Runnable)` |
| Stop scheduling a finished runner | `isFinished()` |

To pause, stop calling `update`. To replay, create a new runner. The entity keeps
its final values, so include explicit starting keyframes for a repeatable entrance.
Set `clip.setLooping(true)` for continuous motion. Check the last and first poses
together to avoid a jump at the seam.

### TimelineData

A track addresses one named target. Add keys in milliseconds to each channel.
Use `track.getValueAt(property, timeMs)` to inspect a curve before playing it.
Choose a clip duration that includes the last key and cue.

| Channel | Values |
|---|---|
| `X`, `Y`, `Z` | Position and drawing depth |
| `PIVOT_X`, `PIVOT_Y` | Pivot coordinates |
| `ROTATION` | Degrees |
| `SCALE_X`, `SCALE_Y`, `ALPHA` | Factors, with 1 at normal scale or full opacity |
| `MIRROR_X`, `VISIBILITY` | Numeric switches |
| `CAMERA_X`, `CAMERA_Y`, `CAMERA_ZOOM` | Scene camera position and zoom |

For a registered numeric property, use `addCustomKeyframe(key, frame)`. Check the
target's registered properties when a custom channel appears to have no effect.

### SceneAccessor

A lambda suffices for an entity-only scene, for example
`SceneAccessor scene = name -> entities.get(name);` with a map of entities.
Override the methods below for effects that belong to the host.

| Hook | When to implement it |
|---|---|
| `setCameraX`, `setCameraY`, `setCameraZoom` | The clip moves a camera |
| `playAudioCue`, `stopAudio` | The host should play or stop sounds by channel |
| `onEventCue` | A marker or expression cue needs a discrete response |
| `applyCustomProperty` | A custom property must reach a target beyond the default entity lookup |

### Easing

Use `Easing.apply(Easing.Type.EASE_OUT_QUAD, 0.5)` to sample a normalized curve.
It returns 0.75. Compare that with 0.5 for linear motion. The
[animation reference](timeline-animation.md) covers curves, interpolation and loops.

## Load an exported clip

```java
TimelineData clip = TimelineDataParser.parse("slide", sourceText);
TimelineRegistry.register(clip);
```

Inspect `clip.getTracks()`, `getEventCues()` and `getAudioCues()` before registering
hand-written source. An empty result can mean the wrong kind of timeline was supplied.
Use `TimelineRegistry.get("slide")` to retrieve it in the same process. Registration
alone does not write a project file.

## Testing Examples

- Sample a linear track at the start, midpoint and end, then test the same entity in the scene.
- Advance across a marker in one large update and in several small ones. Count callbacks in both runs.
- Scrub backward and forward with `applyFrame`. Audio and event counts should stay unchanged.
- When combining clips, give one runner control of each property. Two writes to the same channel in one frame leave only the last visible.

## Related Documentation

- **Puppeteer Editor Guide:** [docs/editor/puppeteer/puppeteer-editor-guide.md](../../../editor/puppeteer/puppeteer-editor-guide.md) - how to create timelines visually
- **Puppeteer JES DSL:** [docs/editor/puppeteer/puppeteer-jes-dsl.md](../../../editor/puppeteer/puppeteer-jes-dsl.md) - exported timeline syntax
- **JES Actions:** [docs/scripting/jes/timeline/jes-timeline.md](../../jes/timeline/jes-timeline.md) - `move`, `rotate`, `fade` etc.
- **VNS Transitions:** [docs/scripting/vns/presentation/vns-transitions.md](../../vns/presentation/vns-transitions.md) - screen effects
- **2D Engine:** [docs/architecture/core/2d-engine.md](../../../architecture/core/2d-engine.md) - Scene2DBase render pipeline
