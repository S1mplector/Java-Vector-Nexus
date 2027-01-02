# Puppeteer tour · Motion and timing

[Part 1 · Workspace](puppeteer-tour.md) · **Part 2 · Motion** · [Part 3 · Clips, cues and export](puppeteer-tour-tools.md) · [Editor guide](puppeteer-editor-guide.md)

You'll move Juniper 240 pixels to the right and bring her back. The first half of the outward move covers just 60 pixels. That short hesitation gives the turn a different rhythm from a constant slide.

Start from [the lakeside scene](puppeteer-tour.md#open-the-scene-at-the-right-line) with **juniper** selected. Use a three-second timeline, **50 ms** snapping and no keys. If you've already made the [sidestep](puppeteer-sidestep.md), skip to [reading the graph](#read-the-graph).

## Frame the shot

![Preview with the Frame menu, red game boundary, scale handle, Expressions, Code and focus button marked.](../../assets/images/puppeteer/tour/stage.png)

1. Choose **Frame → Game Frame**. **Entire Scene** also shows objects waiting off screen. **Selected Object** gives a close view of Juniper.
2. Follow the red edge. Anything outside it will be cropped in this view. Middle-drag to pan the editor view and use the wheel to zoom.
3. Drag inside the outline to move. Shift-drag a corner to scale evenly. Hold **R** and drag to turn. Undo any test drags so the character starts centered.
4. **Expressions** and **Code** open the face picker and timeline text. You'll use both in [Part 3](puppeteer-tour-tools.md).
5. Choose **Focus** to leave just Preview and Timeline. Press **Esc** to bring the other panels back.

### Use a guide to judge spacing

![Preview menu showing composition guides, onion skins, interpolation ghosts, preview options, snapping and wheel controls.](../../assets/images/puppeteer/tour/preview.png)

1. Choose **Preview → Composition Guides** and turn on the center guide. Use it to check that Juniper starts at the center. Guides stay out of the game.
2. Once there are keys, press **Ctrl/Cmd+O**. Earlier poses appear in red and later ones in green. **Onion Frames per Side** controls the count. **Interpolation Ghosts** adds blue outlines between keys. Closely packed outlines mean slow movement.
3. **Auto-Key on Drag** writes changed values when you release. **Runtime Data Preview** lets you compare playback with the game's animation classes. **Stabilize Preview Viewport** keeps the view still while the character moves.
4. Snap a drag to the grid or to nearby entities. Leave **Mouse Wheel Mode** on view zoom while composing the shot to avoid adjusting the camera.

### Try an orbit

This optional exercise is easiest against an empty background. Use **Undo** after the drag so the orbit stays out of the sidestep.

![A green orbit point connected to Juniper's pivot by a dashed radius, with the background hidden.](../../assets/images/puppeteer/tour/orbit.png)

1. Select Juniper, press **A** and **Shift+click** to her left. A green cross marks the point she'll swing around. Drag the cross to change its position.
2. Drag Juniper. The dashed line shows the radius of the arc. **Align rotation** in the Orbit toolbar makes her turn as she travels.
3. Watch the pivot at her shoes follow the arc. To attach the orbit point to another entity, use **Alt+Shift+click** on that entity. Undo the trial movement, press **Shift+A** to clear the orbit point and **A** to leave the tool.

## Set two positions

### Start at the center

![Empty timeline with the fit button, property picker, Position X row and playhead at zero.](../../assets/images/puppeteer/tour/start.png)

1. Click the four-corner **Fit** button to see the whole duration. The right end should be **3.0s**.
2. Open **+ Property** with Juniper selected.
3. Choose **Position X**. This row controls horizontal movement. Leave Y alone so her feet stay level.
4. Press **Home**, then **K**. A diamond should appear at **0 ms**. Click it and check **Value** in Keyframes. The example starts at **960**.

### Slow down at the turn

Click the ruler at **1.5s** and press **K**. Select this second diamond.

![Single Keyframe controls with 1500 ms, Position X of 1200, TWEEN, Ease Out Quad and curve editing tools.](../../assets/images/puppeteer/tour/keys.png)

1. Set **Time (ms)** to **1500** and **Value** to **1200**. Press **Enter** after each edit. For a different starting position, add **240** to the first value.
2. Choose **TWEEN** for continuous movement. **HOLD** keeps the old value until this key. **STEP** jumps to the new value just after the previous key.
3. Click **Out**. The field should read **Ease Out Quad**. This curve controls the approach to the selected key. Drag the ruler slowly and watch Juniper ease to a stop.
4. The **Curve Workspace** lets you preview and edit the easing. Double-click the diamond for a larger editor.

### Shape an easing curve

Try this on the turn key. Keep **Ease Out Quad** for the exercise.

![Easing Curve window showing presets, two Bézier handles, a curve formula, preview duration and Apply to Selection.](../../assets/images/puppeteer/tour/curve.png)

1. Find **Quad** under **Ease Out** and choose **Make Editable** to try a custom curve.
2. Drag the first handle up. A steeper start makes Juniper cover more ground early.
3. Bring the second handle level with the endpoint. The flatter the line at the end, the more gently she arrives.
4. The formula above the graph changes as you drag. Copy it if you want to reuse it. Use **Add Point** for an extra bend or **Clamp Y** to keep the curve within its range.
5. Pick **1s** and click **Preview**. This changes the length of the test in the window. The timeline key stays at 1500 ms.
6. **Apply to Selection** writes the curve. Close the window and click **Out** again if you changed it. Use **Save Preset** in the Keyframes panel to keep a curve for other shots.

## Build the return

### Find the timeline tools

![Timeline toolbar with Easing, Timing, Motion, Loop selection, Ripple, zoom controls and Graph.](../../assets/images/puppeteer/tour/motion.png)

1. **Easing** changes how the movement approaches a key. **Timing** changes when selected poses happen.
2. **Motion** creates poses or extends a selection. You'll use it twice below.
3. Leave **Ripple** off. With it on, moving a key also shifts later keys on unlocked tracks. **Loop selection** repeats the selected interval while you inspect it.
4. Use the slider or **Ctrl+scroll** to zoom in on the ruler. **Ctrl/Cmd+Alt+F** fits the selected keys.
5. The last button switches between diamonds and a graph of their values.

### Add a breakdown and mirror the trip

![Motion menu with Key Animated Pose, Breakdown, Ping-Pong, Repeat and Bake Holds. The first two commands are dimmed at an existing key.](../../assets/images/puppeteer/tour/motion-menu.png)

1. Click the ruler at **750 ms**, between the diamonds. Choose **Motion → Breakdown → 25% toward next**. The new key should read **1020**. **Key Animated Pose** would sample the current curve instead. Both commands can be dimmed when a key already occupies the time, as pictured.
2. Right-click a diamond and choose **Select All on Track**. With three keys selected, choose **Motion → Ping-Pong**. Two more diamonds should appear at **2250** and **3000 ms**. The turn is shared. **Repeat…** would copy the movement in its original direction.
3. Leave **Bake Holds** for a second take. It samples the selected motion every one, two or three preview frames. See [what held poses look like](puppeteer-sidestep.md#turn-the-glide-into-held-poses).

If the return won't fit, look for an existing key in its path. Check for a locked parent group if none of the selected keys can move.

## Read the graph

Select all five keys on the track and click the graph button. This graph shows position over time. The easing editor above showed the progress of just one segment.

![Position X graph rising through the first breakdown to a rounded peak at 1500 ms and returning to 960.](../../assets/images/puppeteer/tour/graph.png)

1. Click **Position X** on the left to fit the vertical scale. A rising line means Juniper is moving right.
2. Find the first change in slope. At **750 ms**, half the outward time has passed and she's moved a quarter of the distance.
3. At **1500 ms** the line flattens at **1200**. The return starts slowly because Ping-Pong reversed the easing.
4. The last point should be level with the first. Play from the beginning and watch the shoreline. It should stay still throughout.

| Time in ms | 0 | 750 | 1500 | 2250 | 3000 |
| --- | --- | --- | --- | --- | --- |
| Position X | 960 | 1020 | 1200 | 1020 | 960 |
| Distance from center in pixels | 0 | 60 | 240 | 60 | 0 |

To adjust a point, drag it. **Shift** constrains the drag to one axis and **Alt** bypasses time snapping. **Alt+scroll** zooms the value scale. Two points on this row can't occupy the same time. Undo any experiments and switch back to diamonds.

## Adjust several keys together

### Select a range

![Timeline with five selected diamonds, a playhead at 1.5s and a shaded loop from 750 to 2250 ms.](../../assets/images/puppeteer/tour/timeline.png)

1. Use **Show all** if a row has disappeared.
2. Find **Position X** under **juniper**. Drag a rectangle around the five diamonds, or **Shift+click** to add or remove individual keys.
3. Drag the ruler to **750 ms** and choose **Playback → Set Loop In at Playhead**. At **2250 ms**, choose **Set Loop Out at Playhead**.
4. Hover over a diamond to check its time, value and easing. The middle diamond marks the turn.
5. Enable **Loop Playback** to inspect just the shaded part. After checking the turn, switch looping off and choose **Clear Loop Region**.

### Edit two values at once

Click the **750 ms** key and **Shift+click** the **2250 ms** key. They should both be at **1020**.

![Multi-Select in Keyframes showing two keys, Time Offset, Value Offset and Apply Offsets.](../../assets/images/puppeteer/tour/batch.png)

1. Look for **Multi-Select** and **2 keyframes selected**.
2. Leave **Time Offset** at **0** and enter **30** in **Value Offset**.
3. Click **Apply Offsets**. Both values should become **1050** and the peak should stay at **1200**. Undo once to return to **1020**.

**Alt+Left/Right** nudges the selection by one grid step. Add **Shift** for 1 ms. Use **Ctrl/Cmd+Alt+C** to copy and **Ctrl/Cmd+Alt+V** to paste at the playhead. **Ctrl/Cmd+Alt+D** duplicates one snap step later.

### Retime a movement

Select all five keys. Try one command at a time and undo each edit before continuing.

![Timing menu showing Move to Playhead, Distribute Evenly, Reverse Motion, Set Length and Stagger Targets.](../../assets/images/puppeteer/tour/timing.png)

1. **Move to Playhead** places the first selected key at the cursor and preserves the gaps.
2. **Distribute Evenly** keeps the endpoints and evens out the intervals. This shot is already evenly spaced. To see **Reverse Motion** clearly, select just the outward three keys and compare the direction.
3. With all five selected, choose **Set Length…** and enter **2000**. The turn should now be at **1000 ms**. Undo and confirm it's back at **1500**.
4. **Stagger Targets…** needs more than one target. On two characters, a **100 ms** delay starts the second one a tenth of a second later.

## Check playback and save the shot

![Playback menu with preview speed and direction, viewport stabilization and loop boundaries.](../../assets/images/puppeteer/tour/playback.png)

1. Choose **Playback Speed → 0.5x** to inspect the turn. **Preview Direction** can run forward, in reverse or back and forth. Only **Motion → Ping-Pong** creates return keys. Restore forward playback at normal speed.
2. Turn on **Stabilize Preview Viewport** if the picture shifts while you're judging spacing.
3. Leave **Loop Playback** off for a single sidestep in the game. Clear any loop markers. Press **Home**, then **Space**. Use **Alt+,** and **Alt+.** to step one preview frame at a time.

Check **greeting.vns · start · after line 7**, choose **Apply & Return** and save the script. A timeline should sit between the show line and the dialogue. Its X values are offsets from the starting position. At the turn, `x: 240` corresponds to **960 + 240 = 1200** on the stage. Play the scene and check that Juniper finishes in the center.

## Try the camera in a JES scene

Ordinary VNS story playback has no active camera. For a close-up in the story, animate the character's scale. To try a camera move that plays in the game, open a **JES** scene for this separate exercise.

![Runtime Camera / Frame track with Camera Zoom keys at zero and 600 ms.](../../assets/images/puppeteer/tour/camera.png)

1. Select **Runtime Camera / Frame** and choose **+ Property → Camera Zoom**.
2. At **0 ms**, press **K** and set the value to **1**.
3. At **600 ms**, press **K** and set **1.15**. Choose **Game Frame** and play. Watch the corners for gaps. Add **Camera X** and **Camera Y** at both times to pan during the zoom.

### Control depth of field

![Camera selection with the active track, key navigation, Focus, Strength, Max Blur and Key At Playhead.](../../assets/images/puppeteer/tour/dof.png)

1. Open **Selection** and check the target. It should say **Runtime Camera / Frame**.
2. Use **Prev Key** and **Next Key** on Camera Zoom to compare the start and end.
3. In **Camera DOF**, start with **Fill Neutral** at zero time. **Focus** sets the depth that stays sharp, **Strength** controls the effect and **Max Blur** caps it. Use a scene with objects at different depths.
4. Click **Key At Playhead** to store all three settings. At **600 ms**, raise Strength and Max Blur, set Focus to your subject's depth and key again. Compare the subject and background as you scrub.

[Continue to Part 3 · Clips, cues and export](puppeteer-tour-tools.md) · [Back to Part 1 · Workspace](puppeteer-tour.md)
