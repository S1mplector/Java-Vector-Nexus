# Animate a sidestep in Puppeteer

Make Juniper hesitate, slide to the right and glide back to her starting position. The shot lasts three seconds. You’ll place two keyframes, choose how far she gets in the first half of the move, then let Puppeteer build the return.

For a panel-by-panel walkthrough, start with the [annotated Puppeteer tour](puppeteer-tour.md).

## Set up the shot

In a **Tutorial** project, create `scripts/story/greeting.vns`. Paste these lines and save. This keeps the exercise separate from the existing lessons.

```vns
@scenario greeting
@character juniper "Juniper"
@charimg juniper welcome assets/tutorial/juniper_welcome.png
@background lakeside assets/tutorial/lakeside.png
@label start
[bg lakeside]
[show juniper center welcome]
juniper: There you are!
[end]
```

Right-click the `[show juniper center welcome]` line and choose **Animate from Here in Puppeteer**. In another project, start from a line that already shows one of your own characters. The numbers below use a 1920 × 1080 scene.

![Puppeteer with Juniper selected at the lake. The numbered arrows identify her entity, Frame and the script destination.](../../assets/images/puppeteer/sidestep/01-stage.png)

1. In **Entities**, select **juniper**. The outline should surround her alone.
2. Choose **Frame → Game Frame** above the preview to see what fits on screen.
3. Check the destination in the top bar. For the script above it should say **greeting.vns · start · after line 7**. If the stage is empty, check both image paths and open Puppeteer again from the show line.

## Mark the starting position

![The fit button, property picker and first Position X diamond at zero milliseconds.](../../assets/images/puppeteer/sidestep/02-position.png)

1. In **Timeline**, click the four-corner fit button to see the full three seconds. Choose **Timeline → Jump to Start**. Leave snapping at its default **50 ms**.
2. Choose **+ Property → Position X**. A single horizontal position is enough for this shot.
3. Press **K**. Look for a diamond at **0 ms**. In **Keyframes**, read its **Value**. This is the starting X coordinate, **960** in the example.

## Give her room to move

![Keyframes shows a time of 1500 ms, a value of 1200 and the Out shortcut below the easing field.](../../assets/images/puppeteer/sidestep/03-turn.png)

1. Click **1.5s** on the timeline ruler and press **K** again. Check that **Time (ms)** reads **1500** for the new key.
2. Set **Value** to **1200** and press **Enter**. Juniper should move right while the shoreline stays put. On another stage, add about one eighth of the screen width to your starting X.
3. Leave **Mode** at **TWEEN** and click **Out**. The easing field should read **Ease Out Quad**. Easing controls the approach to this key, so Juniper will slow down as she reaches the rightmost point.

## Delay the move with a breakdown

A breakdown is an extra pose between two others. The playhead sets **when** she reaches it. The percentage sets **how far** she goes.

![The ruler at 750 ms, Motion above it and a selected third key between two blue diamonds.](../../assets/images/puppeteer/sidestep/04-breakdown.png)

1. Drag the ruler’s playhead to **750 ms**, halfway between the first two keys. Watch the time beside the pink line.
2. Choose **Motion → Breakdown → 25% toward next**.
3. Check the new diamond’s **Value**. It should be **1020**. Half the time has passed, but Juniper has covered only 60 of the 240 pixels. She travels the remaining 180 pixels in the next 750 ms.

If **Breakdown** is unavailable, check that Juniper is selected and unlocked and that the playhead is in the gap between two keys. A key already at the chosen time stays in place.

## Bring her back

![After Ping-Pong the original three diamonds are blue and the two new return keys are selected in gold.](../../assets/images/puppeteer/sidestep/05-return.png)

1. Right-click a diamond on **Position X** and choose **Select All on Track**. All three keys should be selected.
2. Choose **Motion → Ping-Pong**. The key at 1500 ms serves as the end of the outward move and the start of the return.
3. Only the two new keys should now be selected. They land at **2250 ms** and **3000 ms**. If you see only one new key, undo and select all three original keys before trying again.

## Read the curve

![The graph of horizontal position rises to a rounded peak at 1500 ms and returns to the starting value by 3000 ms.](../../assets/images/puppeteer/sidestep/06-graph.png)

1. Click the graph button at the right of the timeline toolbar. Time runs left to right. The height of the line is Juniper’s **X** coordinate, so a rising line means she moves right.
2. Move the playhead to **1500 ms**. Look for a rounded peak. The flatter the curve, the slower she moves.
3. Follow the line down. The return starts slowly because Puppeteer reversed the easing. The last point should be level with the first. Click the graph button again to return to the rows.

| Time | Position X | Distance from the start |
| --- | --- | --- |
| 0 ms | 960 | 0 px |
| 750 ms | 1020 | 60 px |
| 1500 ms | 1200 | 240 px |
| 2250 ms | 1020 | 60 px |
| 3000 ms | 960 | 0 px |

## Play and apply

![The top bar shows Play on the left, the script destination in the middle and Apply & Return at the right.](../../assets/images/puppeteer/sidestep/07-apply.png)

1. Choose **Timeline → Jump to Start**, then **Play**. Watch the tree on the right. It should stay still as Juniper moves away from the center and returns.
2. Check the file and line in the top bar one last time.
3. Choose **Apply & Return** and save the VNS file. The editor should take you to a `timeline` block between the show line and Juniper’s dialogue. Keep the editor comments with the block so you can reopen it.

The exported `move` commands use offsets from the original position. Seeing `x: 240` at the turn and `x: 0` at the end matches the editor values of 1200 and 960. To revise the movement, right-click inside the block and choose **Edit Animation in Puppeteer**.

## Turn the glide into held poses

Reopen the animation and select all five keys on **Position X**. This time you’ll change the smooth motion into a series of still poses.

![After Bake Holds the graph has flat steps. One step lasts three frames and the original turnaround remains at 1500 ms.](../../assets/images/puppeteer/sidestep/08-holds.png)

1. Choose **Motion → Bake Holds → Every 3 frames at 15 fps**. The menu uses the rate in **Timeline → Preview Frame Rate**.
2. Open the graph again. The flat parts show where Juniper stays still. At 15 frames per second, three frames last 200 ms. Shorter holds occur where an original key falls between samples.
3. Check the peak. Juniper still reaches 1200 at 1500 ms. Play the result, then undo the bake to restore the smooth version.

## Try a second take

Try one change at a time. Undo it before trying the next.

- **Keep the pose you see.** Stop between keys and choose **Motion → Key Animated Pose**. This samples the current values of Juniper’s animated properties. A breakdown instead lets you choose the fraction of the distance.
- **Repeat the whole trip.** Select all five keys and choose **Motion → Repeat…**. Enter **1** for one extra copy. With snapping at 50 ms, the next trip starts at **3050 ms**. With snapping off, the gap is one preview frame. To watch the same keys again without adding any, choose **Loop selection** instead.
- **Preview a return before adding keys.** On a new one-way move, choose **Playback → Preview Direction → Ping-Pong**. This changes how the preview runs. Use **Motion → Ping-Pong** when you want return keys in the script.

For more controls, see the [Puppeteer Editor Guide](puppeteer-editor-guide.md). For playing a named animation from a story, see [Puppeteer Animation Timelines](../../scripting/timeline/animation/timeline-animation.md).
