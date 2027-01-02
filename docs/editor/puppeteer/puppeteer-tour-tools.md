# Puppeteer tour · Clips, cues and export

[Part 1 · Workspace](puppeteer-tour.md) · [Part 2 · Motion](puppeteer-tour-motion.md) · **Part 3 · Clips, cues and export** · [Editor guide](puppeteer-editor-guide.md)

Pick the task you need. Each example starts from a fresh copy of [Juniper’s three-second sidestep](puppeteer-sidestep.md), with **juniper** selected and the playhead at the turn, **1500 ms**. The clip exercises go together. Eye focus needs a character with separate pupil layers.

- [Try presets and slots](#try-presets-and-slots) · [Reuse a clip](#reuse-a-clip)
- [Add expressions, sound and events](#add-expressions-sound-and-events) · [Aim the eyes](#aim-the-eyes)
- [Refresh a linked scene](#refresh-a-linked-scene) · [Test an edit in code](#test-an-edit-in-code) · [Recover a draft](#recover-a-draft)
- [Record a preview](#record-a-preview) · [Verify and register a timeline](#verify-and-register-a-timeline)

## Try presets and slots

### Add a fade or a pulse

Open **Character → Apply Animation Preset…**. Choosing a preset adds its keys immediately.

![Animation Presets with the playhead reminder, Fade In and Pulse marked.](../../assets/images/puppeteer/tour-tools/tools-preset.png)

1. Check the target and time. To fade in at the beginning, move the playhead to **0 ms** before opening the menu.
2. Choose **Fade In**. Scrub through the first 500 ms. Opacity should climb from 0 to 1.
3. Move to **1500 ms**, reopen the menu and choose **Pulse**. Both scale values reach **1.15** at 1750 ms and return to **1** at 2000 ms.

Check the numbers after applying a preset to a resized character. Pulse uses fixed scale values.

### Move between two slots

Start on an empty track. Choose **Character → Place Entity in VN Slot…** at each time.

![VN Slots with LEFT and RIGHT marked in the list of five positions.](../../assets/images/puppeteer/tour-tools/tools-slot.png)

1. At **0 ms**, choose **LEFT**. Expect keys on **Position X** and **Position Y**.
2. At **1000 ms**, choose **RIGHT**. Scrub between the two poses. X should change from 25% to 75% of the preview width, while Y stays at 65% of its height.

Slots use the size of the preview panel. Check **Frame → Game Frame** and adjust the coordinates if the character’s feet miss the ground.

## Reuse a clip

### Save the movement

Select Juniper’s track and choose **Keyframes → Save Selection as Clip**. For just part of a movement, set a loop region first.

![Save Clip showing a folder and name, a three-second range with one animated channel, and Save.](../../assets/images/puppeteer/tour-tools/tools-save.png)

1. Enter `motion/greeting` in **Clip Path**. The slash creates a folder in the clip library.
2. Check the range and channel count. Without a loop region, Puppeteer takes the whole track. The original sidestep uses one channel, **Position X**, from 0 to 3000 ms.
3. Choose **Save**. Look for `greeting` in **Load Clip at Playhead**. The project stores clips in `config/puppeteer/clips/`.

### Play it twice as fast

Select a fresh target track, move to **0 ms** and choose **Keyframes → Load Clip at Playhead**. Use a spare track for this exercise. Loading a clip bypasses Undo.

![Load Clip with greeting selected, its five keys, duration scale and Apply.](../../assets/images/puppeteer/tour-tools/tools-load.png)

1. Filter for `greeting` and select it.
2. Read **Clip Preview**. Confirm the target, five keys and **Position X**. The clip stores the original coordinates, so check where a different character will start.
3. Set **Scale** to **0.50**. **Layer On Top** keeps keys between the incoming keys. At coincident times the clip supplies the value. **Replace Range** clears keys in the affected channels over the clip’s time span first. **Reverse motion** flips the order for this application.
4. Choose **Apply**. The turn now lands at **750 ms** and the last key at **1500 ms**.

## Add expressions, sound and events

### Change expression at the turn

In the Tutorial project, add this line beside Juniper’s welcome image declaration before opening the shot.

```vns
@charimg juniper happy assets/tutorial/juniper_happy.png
```

Choose **Cues → Add Expression Cue at Playhead…**. The same dialog opens from **Character → Add Expression Keyframe…**.

![Expression Keyframe with Juniper, happy, 1500 ms, the resolved image path and Add Keyframe.](../../assets/images/puppeteer/tour-tools/tools-expression.png)

1. Choose **juniper** and **happy**.
2. Set **Timeline position (ms)** to **1500**.
3. Check the resolved image path. If the expression is missing, check the `@charimg` name and refresh the scene. The path override applies to JES scenes. A VNS story looks up the expression by name.
4. Choose **Add Keyframe**. Scrub across the key on the **Expression** row. To restore the original face on the way back, key **welcome** at **2250 ms**.

### Add a sound once

At the turn choose **Cues → Add Audio Cue at Playhead**.

![Add Audio Cue with ui-confirm.wav selected, the sound channel and volume, Preview controls and Add Cue.](../../assets/images/puppeteer/tour-tools/tools-audio.png)

1. Filter **Project Audio** for `ui-confirm.wav` and select it. **Browse…** selects an existing file. **Import…** copies one into the project.
2. Select **sound** and set **Volume** to **0.50**. **voice** also plays once. **music** repeats.
3. Use **Preview** and **Stop** to check the file. Check its mix in the running story.
4. Choose **Add Cue**. Look for an orange dot at the bottom of the timeline at 1500 ms.

### Mark a line of dialogue

Choose **Cues → Manage Event Cues…**. A dialogue marker gives you a timing reference without showing another line to the player.

![Timeline Event Cues showing a dialogue marker at 1500 ms, its generated code and Save Cue.](../../assets/images/puppeteer/tour-tools/tools-event.png)

1. Choose **New Cue**, then set **Cue Type** to `dialogue_marker`.
2. Set **Time** to **1500** and **Marker Id** to `there_you_are`. Leave **Target** empty.
3. Check **DSL Preview** for the marker ID. Other cue types change the fields. For example, **hide** needs a target and **scene** takes a background ID.
4. Choose **Save Cue**. Select the new row in **Timeline Event Cues** to revise it, or use **Delete Cue** to remove that one marker.

## Aim the eyes

Choose **Character → Eye Focus / Look At…** for a layered character. Juniper’s single PNG has no separate pupils. The screenshot shows the dialog’s suggested names. Replace them with your own layer IDs.

![Eye Focus with character and expression, coordinates, nine pupil layer fields and Apply at Playhead.](../../assets/images/puppeteer/tour-tools/tools-eye.png)

1. Enter the character ID and expression that own the pupil layers.
2. For a glance to the right, try source **(0.5, 0.26)** and target **(1, 0.26)**. The coordinates are fractions of the picture. **Dead Zone** keeps small changes centered. **Max Nudge** caps the shift in pixels.
3. Match the fields to the directions on a number pad. **5** looks straight ahead, **6** right and **9** up and right.
4. Choose **Apply at Playhead**. Check that layer 6 is visible and the other mapped pupils are hidden. Apply again at a later time for a new gaze direction.

## Refresh a linked scene

If the script changes while Puppeteer is open, use **Scene details** to check the source line and cast. Choose **Refresh Scene**. This example shows the review after a character ID changed from `juniper` to `guide`.

![Review scene changes with the added and missing character IDs, the remap choice and Refresh Scene.](../../assets/images/puppeteer/tour-tools/tools-refresh.png)

1. Compare **Added** and **Missing**. Check that these two names refer to the same character.
2. Under **Remap juniper**, choose **guide** to carry the track over. Choose **Keep original track** if the missing character should keep its own keys.
3. Choose **Refresh Scene**, then scrub the result. Check that the right character moves. A refresh with no changes to IDs or resolution can go straight to the updated scene.

## Test an edit in code

For a shorter sidestep, select the **Position X** diamond at **1500 ms**. In **Keyframes**, set **Value** to **1140** and press **Enter**. Scrub from the start to check that Juniper moves 180 pixels from her original X of 960.

> **VNS position warning.** Staging the generated code can turn offsets into absolute coordinates. In this example that puts Juniper at X = 0 instead of 960 on the first frame. If that happens, use **Export → Discard Staged Preview** immediately. Do not commit or register the shifted animation.

To recognize this issue, open a spare copy of the original sidestep and choose **Code** above the preview.

![Timeline Code showing an edited X value, the stage button, the staged status and the red discard button.](../../assets/images/puppeteer/tour-tools/tools-code.png)

1. In the second `move` block, change `x: 240` to `x: 180`. The panel should say **Manually edited**.
2. Click the green preview button or choose **Export → Stage Code Preview**.
3. Check for **Preview staged**. Compare the starting position and the turn with the inspector values above. On this shot the staged keys can read **0** and **180**.
4. Choose the red **Discard Staged Preview** button. Check that the original five keys are back and the turn is at **1200** again. Use the inspector for the actual edit.

For other edits, **Restage Code Preview** reads revised text. **Commit Staged Preview** keeps a verified result in this window. The two buttons on the left copy the code and regenerate it. Regenerating replaces your manual text. To keep the information needed to reopen groups and anchors, use **File → Workflow → Copy Editable Timeline Block**.

## Recover a draft

When a newer draft exists, opening the timeline can bring up this dialog. The local paths in these screenshots are hidden.

![Draft recovery with the timeline name, age and three choices for the saved copy.](../../assets/images/puppeteer/tour-tools/tools-draft.png)

1. Check the animation name and how recently the draft was saved. Choose **one** of the following actions.
2. **Restore** opens the draft in the code preview. Check positions against the saved scene before deciding whether to commit it. If the character shifts as described above, discard the staged preview.
3. **Keep Draft** sets this copy aside while you work on the current version.
4. **Discard** deletes this recovery copy. Use it only when you’re sure you no longer need it.

## Record a preview

Choose **Preview → Record Preview as GIF…**. The recorder captures the preview canvas, so check framing and any visible guides first.

![Recording dialog with output location, start and end, format and resolution options and Start Recording.](../../assets/images/puppeteer/tour-tools/tools-record.png)

1. Choose a fresh base name such as `greeting` and use **Browse…** to pick the output directory.
2. For the whole shot set **Start** to **0** and **End** to **3000**. These values are milliseconds.
3. Try **24 FPS** and **Animated GIF**. Select **PNG sequence** if you also want individual frames. **Native** uses the preview canvas size. Keep **Lock aspect** on when resizing.
4. Choose **Start Recording**. After it finishes, use **Reveal in Folder**. Check `greeting.gif` or the numbered PNGs in the `greeting` folder. Play the story to check audio timing.

## Verify and register a timeline

### Check for problems

Give the animation a name such as `greeting` in the **Register** toolbar. Choose **Diagnostics → Verify Runtime Registration…**.

![Runtime Verification Passed with the result, information card and Register Now.](../../assets/images/puppeteer/tour-tools/tools-verify.png)

1. Read the heading. Errors block registration. Warnings let you review a potential problem before proceeding.
2. Check each affected track and suggested fix. For example, restore a missing image and run verification again.
3. On a pass, choose **Register Now** to open the final review. You can still cancel there.

### Save a reusable animation

**File → Save & Register** also opens the review. For a single shot in a linked script, **Apply & Return** is usually enough.

![Register Timeline review with the duration and affected entities, playback options and final Register button.](../../assets/images/puppeteer/tour-tools/tools-register.png)

1. Confirm the name, duration and affected entities. Check the output and backup paths before replacing an existing timeline.
2. Choose **Non-blocking** for dialogue during movement or **Blocking** to wait for the end.
3. Choose **Register**. Look for `scripts/timelines/greeting.jes`. An earlier version goes to `scripts/timelines/.backups/`.

Registration alone leaves the story unchanged. To call the saved animation and wait for it to finish, add this line where Juniper is already visible.

```vns
[call jes_timeline greeting wait]
```

Omit `wait` to let the dialogue continue. **File → Workflow → Save as Reusable Animation and Apply…** inserts the call for you in a linked script. Save the script and play the scene once to check the timing.

[Back to the workspace](puppeteer-tour.md) · [Motion tools](puppeteer-tour-motion.md) · [Puppeteer Editor Guide](puppeteer-editor-guide.md)
