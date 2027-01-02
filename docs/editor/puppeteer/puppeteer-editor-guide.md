# Puppeteer — Editor Guide

Puppeteer is JVN's visual animation editor. You pose characters, props and the camera at different times, and Puppeteer writes the
animation into your script. This guide shows how to use it, from the first pose to the finished animation.

Explore the editor through annotated screenshots in [Workspace and scene](puppeteer-tour.md), [Motion and timing](puppeteer-tour-motion.md) and [Clips, cues and export](puppeteer-tour-tools.md).

Follow [Animate a sidestep in Puppeteer](puppeteer-sidestep.md) to build a three-second shot with annotated screenshots.

Other pages:

- [Puppeteer Overview & Architecture](puppeteer.md): how animations get into the game, and troubleshooting
- [Puppeteer JES DSL Reference](puppeteer-jes-dsl.md): the timeline code
- [Puppeteer Motifs](puppeteer-motifs.md): reusable pieces of timeline code

## Contents

1. [Launching Puppeteer](#launching-puppeteer)
2. [Author a First Pose](#author-a-first-pose)
3. [Apply and Refresh](#apply-and-refresh)
4. [Recovering Unsaved Work](#recovering-unsaved-work)
5. [UI Layout](#ui-layout)
6. [Arrange the Workspace](#arrange-the-workspace): panels, floating toolbars, edge bar, saved layouts
7. [Adding Entities Manually](#adding-entities-manually)
8. [Scene Inspector](#scene-inspector): entities, selection, scene, anchors
9. [Stage and Preview](#stage-and-preview): mouse, views, onion skins, orbit tool, recording
10. [Timeline](#timeline): rows, mouse, selection, timing, snapping
11. [Keyframes Panel and Easing](#keyframes-panel-and-easing)
12. [Animatable Properties](#animatable-properties)
13. [Presets, Clips and Slots](#presets-clips-and-slots)
14. [Entity Groups](#entity-groups)
15. [Cues](#cues): expressions, audio, events
16. [Eye Focus and Look At](#eye-focus-and-look-at)
17. [Export and Registration](#export-and-registration)
18. [Edit the Timeline Code](#edit-the-timeline-code)
19. [Timeline Diagnostics](#timeline-diagnostics)
20. [Keyboard Shortcuts](#keyboard-shortcuts)
21. [Known Limitations](#known-limitations)

---

## Launching Puppeteer

### From a VNS File (Recommended)

Put the cursor on the line of the script where the animation belongs and press **Ctrl/Cmd+Shift+A**. You can also right-click the line:

- **Animate from Here in Puppeteer** starts a new animation after this line.
- **Edit Animation in Puppeteer** appears inside a `timeline` block and on a line that plays a named timeline. It opens that
  animation.

Puppeteer shows the stage as the story has it at this line. If the animation is already open, its window comes to the front.

Choices, conditions and jumps can lead to a different scene in the game. To get the scene of a certain route, play it in the editor's
story preview and choose **File → Workflow → Use Running Story Preview** in Puppeteer. This takes over the cast, expressions,
positions, background and lighting of that moment. It doesn't work with a game that runs in its own window.

### From the Launcher Panel

The [Puppeteer Launcher](../sidebars/right/sidebar-puppeteer-launcher.md) in the sidebar shows what is on stage at the cursor before you
open anything, and lists problems such as missing images. It also lists all registered animations of the project. It can start at the
cursor, at the current label or at the last change of the background.

### From a JES File

Open the `.jes` file and press **Ctrl/Cmd+Shift+A**, or choose **Tools → Animation → Puppeteer (Window)**. If the project has registered
timelines, you can choose one or start a new one. The entities of the scene are ready to be animated.

---

## Author a First Pose

1. Select a character on the stage or in **Entities**. If the stage is empty, choose **Use current scene** or **Add asset…**.
2. Choose **Set Pose**. This keys position, pivot, rotation, scale and opacity at the playhead.
3. Move the playhead and drag the character. **Auto-Key** is on at the start, so the changed properties are keyed when you release the
   mouse. If a property had no keyframe yet, its starting value is keyed at 0 ms as well.
4. Press **Space** to play the animation.
5. Check the destination beside **Apply to Script**, then choose **Apply & Return**.

To try something out first, turn **Auto-Key** off. Dragging then makes a pending pose. **Set Pose** keeps it and **Revert** drops it.

To key a single property, choose it with **+ Property** above the timeline and press **K**.

An animation needs a keyframe, a cue or a wait before it can be applied. **Add wait…** makes a pause of a certain length.

---

## Apply and Refresh

These buttons are at the top of a window that was opened from a script:

| Button | What it does |
|---|---|
| **Apply to Script** (`Ctrl/Cmd+Enter`) | Writes the animation into the script |
| **Apply & Return** (`Ctrl/Cmd+Shift+Enter`) | Does the same and puts the cursor on the animation in the script. Without changes, it only goes back |
| **Save Script** | Saves the whole script file. It appears while the script has unsaved changes |
| **Refresh Scene** | Loads the stage from the script again. Your animation is kept |
| **Scene changed · Refresh** | The same button, when the script now shows something else at this line. Puppeteer checks this each time you come back to its window |
| **Locate Source** | Shows the place in the script, and opens the file if necessary |
| **Scene details** | Shows the source, line, cast, background, lighting and the number of earlier animations |

Applying changes the text in the script editor, as one step that you can undo there. The file changes when you save the script.

### Where a new animation goes

A new animation goes below the line you started from, or onto it if it is blank. Lines that belong together are never split: the
animation goes below all choices of a question, a `[java]` block, another `timeline` block or a continued `@charpreset`. It is always
below `@scenario`.

Editing an existing animation replaces only that animation. Modifiers such as `wait` and chained animations are kept.

### When the script changes meanwhile

Puppeteer follows its place in the script. The first apply adds a `# @jvn-puppeteer-id` comment above the animation, so keep that
comment with it.

- If someone changed the animation in the script, you see both versions and choose whether to replace it.
- If the script has the same animation several times and Puppeteer can't tell them apart, it refuses to apply. Open the right one
  again.
- If you remove everything from an existing animation, Puppeteer asks before it clears it. An empty block stays and can be opened
  again.

### Reviewing a refreshed scene

If entities were added or are missing after a refresh, Puppeteer lists them. For a missing one, choose which entity takes over its track,
or keep the track. You can undo a refresh in Puppeteer.

**Review size…** appears if the project's resolution has changed since the animation was made. Keep the coordinates, or scale positions, camera
moves and anchors to the new size.

### More in File → Workflow

| Entry | What it does |
|---|---|
| **Open Timeline File…** | Opens a JES timeline in a new window |
| **Open Scene in New Puppeteer Window…** | Opens a JES scene in a new window |
| **Load Another Scene from Cursor** | Shows the scene at the cursor of the active script. The destination stays the same |
| **Copy Editable Timeline Block** | Copies the animation with everything Puppeteer needs to open it again |
| **Export Reusable Timeline File…** | Saves a JES file anywhere. Images and sounds aren't included |
| **Save as Reusable Animation and Apply…** | Registers the animation under its name and plays it from the script. See [Export and Registration](#export-and-registration) |

---

## Recovering Unsaved Work

Puppeteer keeps a draft of unsaved work if the window belongs to a project and the timeline has a valid name. It saves about 30 seconds
after a change, also while you keep editing. The state is shown next to the destination: **Draft pending**, **Draft saved** or
**Draft save failed**. In the last case, check the free disk space and the permissions of the project folder.

When you open a timeline with a newer draft, choose:

- **Restore** to open the code of the draft. Review and commit it as described in
  [Edit the Timeline Code](#edit-the-timeline-code).
- **Keep Draft** to leave it for later.
- **Discard** to delete this copy.

Drafts are in `config/puppeteer/.draft/<name>.jes`. If that file is taken, for example by another window, copies go to
`config/puppeteer/.draft/copies/<name>.drafts/`. Registering a timeline or closing with **Discard** deletes the drafts of that window only.

If you close the window with unsaved changes, **Apply and Close** writes them into the script. Save the script afterwards. A
window without a script offers **Save & Register** instead. If you typed code that wasn't checked yet, choose **Review Code** or
**Keep Draft and Close**.

---

## UI Layout

![Puppeteer workspace](../../assets/images/puppeteer/tour/workspace.png)

[Walk through the workspace](puppeteer-tour.md#find-your-way-around) to follow the numbers in this picture.

| Region | What is there |
|---|---|
| Top | Menus, and below them the bar with **Play**, **Auto-Key**, **Set Pose**, assets, scene and script |
| Upper left | [Scene Inspector](#scene-inspector) |
| Upper right | [Preview](#stage-and-preview). **Expressions** and **Code** above it open more |
| Lower left | [Keyframes](#keyframes-panel-and-easing) |
| Lower right | [Timeline](#timeline) |
| Right, hidden at first | [Timeline Code](#edit-the-timeline-code) |
| Bottom | Status bar. Click a field for related commands |

Everything is also in the menus:

| Menu | Use it to |
|---|---|
| **File** | Work with the script and files, save and register, close |
| **Edit** | Undo and redo |
| **Keyframes** | Add, delete, copy, space and reverse keyframes, edit easing, save and load clips |
| **Timeline** | Move the playhead, set the frame rate and snapping, fit the view or the duration |
| **Character** | Add expressions, presets, slots, eye focus and assets |
| **Preview** | Fit or focus the preview, show guides and onion skins, set how dragging and the wheel work |
| **Playback** | Play, set the speed and the loop |
| **Cues** | Add audio, expression and event cues |
| **Export** | Register, check code, copy it, record a GIF |
| **Layout** | Show panels and toolbars, change the scale, save a workspace |
| **Diagnostics** | Check whether the animation can be registered |
| **Help** | Show the shortcuts |

---

## Arrange the Workspace

Puppeteer remembers the arrangement for each project, in `config/puppeteer/workspace.properties`.

### Move and hide panels

Every panel has a header with its name.

- **Move:** drag the header onto another panel. Both then share the place and get tabs. Drop it on the divider between panels to give
  it a place of its own.
- **Hide:** click the cross in the header.
- **More:** right-click the header. **Move To** lists all places, including a new one at the top, side or bottom.

To bring a panel back, choose **Layout → Dockers → Main Dockers**, its name, and **Restore**. **Code** also has a button above the
preview.

### Use floating toolbars

The commands in the menus are also available as 14 small toolbars, which aren't shown at first. To show one, choose
**Layout → Dockers → Floating Dockers**, its name, and **Float**. **Layout → Workspace Presets** shows a useful set of them at once.

| Toolbar | Contents |
|---|---|
| **Transport** | Rewind, play, pause, stop and the current time |
| **History** | Undo and redo |
| **Timeline** | Duration, fit duration, loop, loop in, loop out, clear loop |
| **Presets** | Animation presets |
| **Track** | The property that `K` keys |
| **Keyframes** | Copy, paste, clipboard history, duplicate, key all entities, clips, slots, previous and next key, focus, fit, distribute, reverse, stretch, compress, ripple, compact code |
| **Snap** | Snapping and its step |
| **Preview** | Auto-key, snap to grid, snap to entities, runtime data preview, stabilized view, playback speed, mouse wheel |
| **Orbit** | Orbit tool, align rotation, clear anchor |
| **Cues** | Add and clear audio cues, add expressions, manage and clear event cues |
| **Register** | Load the scene from the cursor, timeline name, register |
| **Export** | Record a GIF, copy code |
| **Diagnostics** | Check the animation |
| **Help** | Show the shortcuts |

- Drag a toolbar by its header. Near another toolbar it snaps to it, and from then on both move together. To separate them, right-click
  one and choose **Unsnap This Docker** or **Unsnap Cluster**.
- Drag a toolbar to the edge of the window to put it away. A small tab at the edge brings it back.
- The cross hides it. **Layout → Dockers** shows it again.
- **Layout → Toolbar Layout: Compact** and **Dynamic** change the size of all toolbars.

### Keep toolbars in the edge bar

The edge bar is a panel that slides out of one side of the window when the mouse is over its handle. It keeps toolbars close without
covering the stage.

1. Right-click a floating toolbar and choose **Send to Edge Bar**. This also switches the bar on. While it is on, you can drag
   toolbars to its side of the window instead.
2. Use the plus button in the bar to add more.
3. Drag the handle to move the bar, also to another side.
4. To change its size, click the resize button in the bar and drag the highlighted corner.

To take a toolbar out, right-click it and choose **Pop Out From Edge Bar**. **Layout → Dockers → Floating Dockers → Edge Bar** switches the bar on
and off, sets its side, and empties it with **Pop Out All** or **Kill / Hide All**.

**Pop Out All** arranges the toolbars along the bar’s edge. In a small window they may overlap. Drag a header to adjust the spacing.

Choose **Return to Toolbar Row** to keep a tool above the stage. The row scrolls when it fills up and disappears when you take out its last tool.

### Save a workspace

**Layout → Workspace Presets** starts with four arrangements of toolbars: **Balanced Floating Tools**, **Animation Controls**,
**Clean Preview** and **Register & Export**. They show their toolbars, hide the other floating ones and leave the panels alone.

**Save Current Workspace...** stores your own arrangement under a name: panels, toolbars, edge bar, dividers and scale. Load it with
**Saved Workspaces** and remove it with **Delete Saved Workspace**. Saved workspaces belong to the project. Saving under the same name updates the layout, even if you change the capitalization. Names can use any writing system. Spaces and hyphens count as different characters, so **Close Up** and **Close-Up** can coexist.

### Start over

| Entry | What it does |
|---|---|
| **Layout → Dockers → Restore All Dockers** | Shows everything that is hidden |
| **Layout → Dockers → Reset Dock Arrangement** | Puts every panel back into its own place and shows it. Floating toolbars stay where they are |
| **Layout → Reset Resizable Bars** | Resets the dividers, shows the menu bar, and hides the code and the expression preview |
| **Layout → Reset UI Scale** | Sets the scale back to 100% |

---

## Adding Entities Manually

Choose **Add asset…** or **Assets…** in the top bar, or **Character → Import Assets...**. Filter by character, usage or folder, or type a part
of a name.

- Double-click an image or press Enter to place it in its suggested role. **Make Background**, **Make Character** and **Make Prop** choose
  the role yourself.
- Select several images with Shift or Ctrl/Cmd to place them together. **Auto position** spreads them across the stage, while
  a fixed position stacks them. One undo removes all of them. A background uses one image.
- **Pin** an image, select another and hold **Hold to compare** to see the difference. **Light** and **Dark** change what is behind transparent
  edges.
- **Import...** copies images into `assets/puppeteer/imported/`. **Preset...** imports the layers of a character and writes the declarations for
  them. With a linked script, **Import + Insert** puts these into the script. Save the script and refresh the scene afterwards.
- **Cue at Playhead** changes the expression of a visible character, a declared background, or the selected sprite of a JES
  scene at the playhead. Keyframes stay as they are.

Placing an image adds it to the animation only. It doesn't declare a new character in the script.

---

## Scene Inspector

The four tabs share one panel. Switch with the arrow keys while a tab has the focus, or with **Ctrl+Tab** and **Ctrl+Shift+Tab** from
anywhere in the panel.

![Entities tab with layer controls](../../assets/images/puppeteer/tour/entities.png)

[Follow the numbered steps in the tour](puppeteer-tour.md#entities-and-layers).

### Entities

Lists everything on stage with its groups. Type in the field to filter, and press Esc to clear it. The badge shows the layer order.

The icons in a row:

| Icon | What it does |
|---|---|
| Lock | Protects the track on stage, in the timeline and in the graph. A locked group also protects its members |
| Solo | Keeps the selection on this entity. Nothing is hidden |
| Visibility | Hides the entity in the preview. This isn't an animation; use the **Visible** property for that |
| Reset | For groups: keys neutral values for the group and its members at the playhead |

Right-click a row, or select it and choose **Actions**, to group, rename, reorder or delete it. See [Entity Groups](#entity-groups).

### Selection

Shows the target, property, playhead and number of selected keyframes, and has buttons for keyframes and expressions. Below
them are the advanced properties. They appear when an entity or the camera is selected:

| Card | For | Contents |
|---|---|---|
| **Matrix / Effects** | Entities | Shear and offset, **Blur** and **Brightness** |
| **Color Matrix** | Entities | How red, green, blue and alpha are mixed, as 4 × 5 numbers |
| **Camera DOF** | Camera | Focus, strength and maximum blur of the depth of field |
| **Custom Channels** | Both | Any other numeric property by its key |

Move the playhead, type the values and choose **Key At Playhead**. **Fill Identity** and **Fill Neutral** set the values that change
nothing. **Remove Key** deletes the key of a custom property at the playhead.

Stories draw these effects as the preview does. See
[Effects and Depth in VNS Stories](../../scripting/timeline/animation/timeline-animation.md#effects-and-depth-in-vns-stories).

### Scene

Shows the number of tracks and groups, the duration, the lighting stage of the script and the camera. **Export Nested Groups** writes the
structure of groups into the applied or registered code. It doesn't change how the animation plays.

### Anchors

An anchor is a named point on an entity or group, such as a shoulder. Click on the image to place one, or choose **Pick in Viewport** and
click on the stage. Type a name and press Enter.

**Set Pivot** uses an anchor as the point to turn around, and keys it at the playhead. The entity stays where it is.

---
## Stage and Preview

![Preview and framing controls](../../assets/images/puppeteer/tour/stage.png)

[Follow the numbered steps in the tour](puppeteer-tour-motion.md#frame-the-shot).

The red frame is what the player sees. Everything around it is off screen.

### Mouse on the stage

| Gesture | Result |
|---|---|
| Click | Select. A click on the empty stage clears the selection |
| Drag the selected entity or group | Move it |
| Drag a corner handle | Scale it. With Shift, the proportions are kept |
| Drag the rotation handle, or hold `R` and drag | Turn it |
| Drag the pivot handle | Move the point it turns around. With Shift, only horizontally or vertically |
| Drag an axis handle | Shear or stretch it with the matrix. With Alt, the middle handle moves the matrix offset |
| Drag the handle of the red frame, with the camera selected | Move the camera |
| Middle-drag or right-drag | Move the view |
| Wheel | Zoom the view |

**Preview → Mouse Wheel Mode** lets the wheel and the middle or right button control the camera instead of the view.

**Preview → Snap Dragging to Grid** and **Snap Dragging to Entities** line up what you drag.

### Viewport

The **Frame** button above the preview offers three views:

- **Game Frame** follows the camera, as in the game.
- **Entire Scene** shows the whole stage with everything off screen.
- **Selected Object** zooms in on the selection.

**Focus** in the corner of the preview hides everything but the preview and the timeline. Choose **Back to Editor** or press Esc to return.

**Preview → Stabilize Preview Viewport** keeps the view still while entities move. **Runtime Data Preview** plays the animation through the
same classes as the game, to compare it with the normal preview.

### Playback and Frames

Press **Space** to play or pause, and **Home** to go back to the start. **Playback → Playback Speed** has speeds from 0.25x to 4x.

**Alt+,** and **Alt+.** step to the previous and next frame. **Timeline → Preview Frame Rate** sets how long a frame is. It starts at 15
fps and doesn't change keyframes, the speed or recordings.

### Composition Guides

**Preview → Composition Guides** shows lines for composing a shot: rule of thirds, golden ratio, golden spiral, diagonals,
center, and action-safe and title-safe areas. The main editor has the same menu under **View → Viewport**, and both share
the choice. Guides never appear in the game.

### Onion Skinning

**Ctrl/Cmd+O** shows the poses before and after the playhead as outlines: red for earlier and green for later frames. Close outlines mean
slow movement. **Preview → Onion Frames per Side** sets how many there are, and the preview frame rate sets their distance.

**Preview → Interpolation Ghosts** shows blue outlines between the keyframes of the selected entity.

### Orbit Tool

Use it to swing something around a point, such as a pendulum.

1. Press **A** to switch the tool on.
2. Select the entity and **Shift+click** where the anchor should be.
3. Drag the entity. It now moves around the anchor. With **Align rotation**, a button of the **Orbit** toolbar that is on at the start, it also
   turns.

Drag the anchor to move it. **Alt+Shift+click** on another entity ties the anchor to that one, like a joint. **Shift+A** removes the
anchor of the selected entity.

### Orbit Pivot Risk Badge

An orange warning triangle in the timeline means that the game can't turn this entity around its anchor. Usually there is no anchor, or no
picture of the entity in the scene. The animation then exports as a plain movement. Click the triangle for the cause and the solution.

### Record a GIF or Pictures

Choose **Preview → Record Preview as GIF...**. Set the time range, frame rate, size and folder, and record an animated GIF, a sequence of PNG
files or both. The usual folder is `exports/puppeteer` in the project.

---

## Timeline

![Timeline and loop region](../../assets/images/puppeteer/tour/timeline.png)

[Follow the numbered steps in the tour](puppeteer-tour-motion.md#select-a-range).

The camera is at the top as **Runtime Camera / Frame**, followed by the selected group and all entities. Below each name are its animated
properties. **+ Property** adds the row of another property, and **Show all** shows every property of the selection. Cues are at the
bottom.

### Mouse in the timeline

| Gesture | Result |
|---|---|
| Click or drag in the ruler | Move the playhead |
| Click a keyframe | Select it |
| Shift+click a keyframe | Add it to the selection or remove it |
| Drag on an empty place | Select all keyframes in the rectangle |
| Drag a selected keyframe | Move all selected keyframes |
| Double-click an empty place in a row | Add a keyframe or an expression |
| Double-click a keyframe | Edit its easing curve |
| Double-click a cue | Edit it |
| Scroll, or drag with the middle button | Move the view |
| Ctrl+scroll | Zoom at the mouse |
| Right-click | More commands for the keyframe, row or empty place |

Point at a keyframe to see its time, value and easing.

### Graph view

The last button above the timeline shows the values as curves. Drag a point to change its time and value, or hold Shift to change only
one of them. Hold Alt while dragging to bypass the time grid. A dot cannot land on another key of the same property.
Click a property name on the left to fit its values to the graph. This is useful when switching between position in pixels and opacity
between 0 and 1. Ctrl+scroll zooms the time and Alt+scroll the values.

### Multi-Selection

Select several keyframes, on any rows, and change them together:

- **Drag** one of them to move all. The distances between them stay the same.
- **Alt+Left/Right** moves them by the snap step. **Alt+Shift+Left/Right** moves them by 1 ms, also with snapping.
- **Delete** removes them.
- **Easing** above the timeline sets their easing.
- **Loop selection** plays only this part again and again. Choose it again to stop.
- **Ripple** also moves all later keyframes when you drag or nudge. This affects every track that isn't locked.

If any selected track or its parent group is locked, you can still inspect or copy the keys. Unlock it or remove those keys from
the selection before editing.

### Motion

Open **Motion** above the timeline or right-click a key. For a worked example with the graph and the resulting script,
follow [Animate a sidestep](puppeteer-sidestep.md).

**To add a pose**, select an entity, group or camera and place the playhead where the pose belongs. These commands work at
the exact playhead time. They leave existing keys there alone.

- **Key Animated Pose** samples each animated property shown by the timeline. This lets you pin the pose you see before
  changing a neighboring key. Inserting a key divides an easing curve into two segments, so check the approach and departure.
- **Breakdown** lets you choose how far the pose has moved between the surrounding keys on each property. For a movement
  from X = 100 to X = 300, choosing **25% toward next** gives X = 150 wherever you place the playhead in the gap.
  **Custom…** accepts 0 to 100. Properties without a key on each side, **Visible** and **Mirror X** are skipped.

**To change a movement**, select the keys for the entire move. A box around several rows keeps their relative timing.

| Command | Result |
|---|---|
| **Ping-Pong** | Adds a return trip after the last selected pose. The turn uses one key. Ease-in becomes ease-out, and Hold becomes Step on the way back. Springs and plugin curves reuse the original easing. |
| **Repeat…** | Adds 1 to 100 copies. Each copy starts one snap interval after the preceding move ends, or one preview frame later with snapping off. |
| **Bake Holds** | Samples the original curves every one, two or three preview frames and holds each pose until the next. Both ends of a segment must be selected. The grid starts at the first selected key and preserves off-grid keys. |

Ping-Pong and Repeat select the new keys and extend the timeline if needed. They stop if a later key on a destination row
would get in the way. Each command takes one Undo. Set the frame rate under **Timeline → Preview Frame Rate** before baking.

### Timing

**Timing** above the timeline, or in the menu of a keyframe, changes when the selected keyframes happen. Keyframes at the same time are a pose and
stay together.

| Entry | Result |
|---|---|
| **Move to Playhead** | The first selected keyframe moves to the playhead and the others keep their distance |
| **Distribute Evenly** (`Alt+Shift+E`) | Equal time between the poses. The first and last one stay |
| **Reverse Motion** (`Alt+Shift+R`) | The movement plays backwards, including its easing curves |
| **Set Length…** | Stretches the selection to an exact number of milliseconds |
| **Stagger Targets…** | Each selected entity or group starts a fixed time after the one before. A negative delay begins with the last one. Use it again to replace the delay |

**Keyframes → Stretch Selected Keyframes 25%** and **Compress Selected Keyframes 20%** change the length in steps.

Rounding to the snap grid never merges two poses. If it would, the exact times are kept.

### Copy and paste

**Ctrl/Cmd+Alt+C** copies the selected keyframes, **Ctrl/Cmd+Alt+V** pastes them at the playhead, and **Ctrl/Cmd+Alt+D** duplicates
them one snap step later. Only the first keyframe is rounded to the grid, and the others keep their distance.
**Keyframes → Clipboard History...** has the last ten copies.

### Snapping

Snapping is on at the start, with a step of 50 ms. Change it under **Timeline → Snap Step**. **One Preview Frame** follows the preview
frame rate, which is useful for animations drawn frame by frame. In the **Snap** toolbar you can type any number of milliseconds,
or `1f` for a frame.

### Duration and loop

**Timeline → Fit Duration to Content** ends the timeline half a second after the last keyframe or cue. To set the length exactly, type it
in the **Timeline** toolbar.

**Playback → Loop Playback** repeats the animation, also in the game. **Set Loop In at Playhead** and **Set Loop Out at Playhead** limit the
part that is repeated.

**Playback → Preview Direction** lets you audition the shot **Forward**, in **Reverse**, or in **Ping-Pong**.
The last option bounces continuously between the loop markers, or across the whole timeline if there are no markers.
It works even when **Loop Playback** is off. The direction affects only this editor window. To put a return trip in the
game, select the original keys and use **Motion → Ping-Pong**.

---

## Keyframes Panel and Easing

Select a keyframe to change its **Time**, **Value**, **Mode** and **Easing**. If no keyframe is selected, **Key property** adds one at
the playhead.

In the fields for time and value, press Up and Down or use the wheel. Hold Shift for larger steps. With several keyframes selected,
type a difference and choose **Apply Offsets** to change all of them. **Reset Value** sets the default, and **Delete** removes the keyframe.
For the pivot there are nine quick positions.

### Mode

| Mode | The value |
|---|---|
| `TWEEN` | Follows the easing curve from the previous keyframe to this one |
| `HOLD` | Stays as it was and changes when this keyframe is reached |
| `STEP` | Changes at once, right after the previous keyframe |

Before the first keyframe and after the last one, a property keeps the value of that keyframe.

### Easing Types

Easing belongs to the keyframe at the end of a movement. Type in the list to find one, for example `bounce` or `camera`.

| Family | Choose it for |
|---|---|
| `LINEAR` | Constant speed |
| Quad, Cubic, Quart, Quint | Slower starts and ends, from light to strong |
| Sine, Circ, Expo | Soft, round or very sudden changes of speed |
| Back | Moving a little too far and back |
| Elastic, Bounce | Swinging or bouncing at the end |
| `SPRING`, `DAMPED_SPRING` | Springs with adjustable parameters |
| `HERO_POP`, `UI_SOFT_IN`, `CAMERA_GLIDE` | Ready-made curves for entrances, interface elements and the camera |
| `CUSTOM`, `CURVE` | Your own curve, with two handles or with any number of points |

Most families have three forms. **In** starts slowly, **Out** ends slowly, and **In-Out** does both. Entrances usually look best with **Out**.
Plugins can add more.

### Draw a curve

**Make Editable** turns an easing into a curve with handles. Drag them, or add points with **Add Point**. **Reverse** flips the curve in
time, and **Clamp Y** prevents it from going too far. You can also paste `cubic-bezier(...)` or `curve(...)` and choose **Apply Spec**.

**Keyframes → Edit Easing Curve...** opens the same in a window with a preview.

### Project Curve Presets

**Save Preset** stores a curve under a name for the whole project. **Show Library** lists them, to apply, rename, duplicate, delete, import or
export. They are in `config/puppeteer/easing-presets.properties`.

---

## Animatable Properties

| Property | Default | Meaning |
|---|---|---|
| **Position X**, **Position Y** | Place on stage | Position in pixels |
| **Depth** | 0 | Higher values are in front |
| **Pivot X**, **Pivot Y** | 0.5 | Point that the entity turns and scales around, from 0 (left or top) to 1 |
| **Rotation** | 0 | Degrees |
| **Scale X**, **Scale Y** | 1 | 2 is twice as large |
| **Mirror X** | 0 | 1 is mirrored. Between them, it turns like a card |
| **Opacity** | 1 | 0 is invisible |
| **Visible** | 1 | On or off. For fading, use **Opacity** |
| **Matrix …** | No change | Shear and offset |
| **Blur** | 0 | Radius of the blur |
| **Brightness** | 1 | 0 is black |
| **Camera X**, **Camera Y** | 0 | Position of the camera |
| **Camera Zoom** | 1 | Above 1 is closer |
| **DOF Focus** | 0 | Depth that is sharp |
| **DOF Strength** | 0 | How quickly other depths get blurred. 0 turns the effect off |
| **DOF Max Blur** | 0 | Limit of the blur |

Groups have the same properties except **Brightness**. Colors and properties from plugins are in the
[Selection](#selection) tab.

Keep all camera keyframes on **Runtime Camera / Frame**. Camera keyframes on entities give a warning when you register.

### Camera Animation

The desktop runtime applies camera tracks to a JES scene. A VNS story has no active camera.
Puppeteer can preview and export the keys, but they have no effect during ordinary story playback.
To bring a character closer in VNS, animate its scale.

1. In the timeline select **Runtime Camera / Frame**. At 0 ms key **Camera Zoom** at `1`.
2. Move to 600 ms and key **Camera Zoom** at `1.15`. To pan at the same time, key **Camera X** and **Camera Y** on the same row at both times.
3. Switch to **Game Frame** and press **Space**. Check the edges of the picture for gaps during the move.
4. To end on the original framing, add a later key for each changed property with its starting value.

The wheel can zoom the editor view without changing the shot. Check **Preview → Mouse Wheel Mode** if the picture moves in the editor but the camera keys stay unchanged. Puppeteer exports the pan as `cameraMove` and the zoom as `cameraZoom`. Depth of field uses the **Camera DOF** card under [Selection](#selection).

---

## Presets, Clips and Slots

### Animation Presets

**Character → Apply Animation Preset...** adds keyframes to the selected entity, starting at the playhead.

| Category | Presets |
|---|---|
| Entrance | **Fade In**, **Slide From Left**, **Slide From Right**, **Slide From Bottom**, **Bounce In** |
| Exit | **Fade Out**, **Zoom Out** |
| Emphasis | **Shake**, **Pulse**, **Spin**, **Mirror Flip** |
| Loop | **Float**, **Breathe** |

Presets have fixed values that aren't adjusted to the entity. **Slide From Left** ends at position 0, for example. Correct the values
afterwards if the entity stands somewhere else.

### Animation Clips

A clip is a piece of animation that you can use again on other entities and in other timelines.

**To save one:** select an entity and choose **Keyframes → Save Selection as Clip**. The clip contains all properties of its track, within
the loop region if there is one. Name it like `entrances/hero_slide` to put it into a folder.

**To use one:** select the entity, move the playhead and choose **Keyframes → Load Clip at Playhead**.

- **Layer On Top** keeps the existing keyframes. **Replace Range** removes those in the time of the clip first.
- **Scale** changes the speed. 2 takes twice as long.
- **Reverse motion** plays it backwards, for example to make an exit from an entrance. Springs and curves from plugins keep their shape.

Clips are `.properties` files in `config/puppeteer/clips/`, so you can share them with the project.

### VN Slot Positions

**Character → Place Entity in VN Slot...** keys X and Y at the playhead for one of the usual places: far left (10% of the width), left
(25%), center (50%), right (75%) and far right (90%). See [Known Limitations](#known-limitations) before you use it.

---

## Entity Groups

Groups move several entities as one, such as all layers of a character.

- **+ Group** above the list creates an empty group.
- Right-click an entity or group for **Wrap in New Group**, **Add to Existing Group**, **Move to Root**, **Rename Group** and more.
- **Ungroup Container** removes the group and keeps its members. **Delete Entity** removes an entity with its keyframes.
- **Raise Layer (+10)** and **Lower Layer (-10)** change what is in front.

Groups can contain groups. Each has its own row in the timeline. The movement of the group is added to that of its members, so you can move a
character as a whole and blink with an eye layer at the same time. The game gets the combined movement.

---

## Cues

A cue happens at one moment and has no duration. Cues are in the **Cues** menu.

### Expressions

Select a character. **Expressions** above the preview shows pictures of its expressions. Click one to try it on stage, and choose
**Key expression** to add it at the playhead. The character gets a row **Expression** in the timeline, where you can drag, copy and
delete the change.

### Audio Cues

**Add Audio Cue at Playhead** asks for:

- **Path**: choose a file from the list, or use **Browse...**. **Import...** copies a file into `assets/audio/puppeteer/`.
- **Channel**: `music` repeats, `sound` and `voice` play once.
- **Volume**: from 0 to 1.

**Preview** plays the sound. Cues are orange dots at the bottom of the timeline.

### Event Cues

**Manage Event Cues...** lists all other cues. Choose a type, fill in the fields and choose **Save Cue**. Scrubbing shows the result on stage.

| Type | What it does |
|---|---|
| `expression` | Shows another expression of a character |
| `show`, `hide` | Shows or hides an entity or character |
| `replace` | Replaces the picture |
| `scene` | Changes the background |
| `dialogue_marker` | A note for you, such as the line that is spoken here. The game ignores it. You can also add one with **Add Dialogue Cue at Playhead...** in the menu of an empty place in the timeline |
| `script_call` | Sends a named call to the game |
| `custom` | Sends any other event |

**Extra Payload** takes more values, one `key=value` on each line.

Paths only work in JES scenes, where they change the picture of the sprite named as the target. A story uses the name of the expression or
background and ignores the path, and so does the preview. To show another picture in a story, declare it as an expression or background.

---

## Eye Focus and Look At

**Character → Eye Focus / Look At...** lets a layered character look at a point. The character needs up to nine pupil layers, arranged like
the keys of a number pad:

```text
7 8 9
4 5 6
1 2 3
```

Puppeteer shows the layer that fits the direction, hides the others and moves it slightly towards the target.

| Field | Meaning |
|---|---|
| **Character**, **Expression** | Whose eyes |
| **Source X/Y** | Where the eyes are, as fractions of the character's picture |
| **Target X/Y** | Where to look, as fractions of the same picture |
| **Dead Zone** | Below this distance, the eyes look straight ahead (layer 5) |
| **Max Nudge**, **Strength** | How far the layer is moved, in pixels, and how strongly |
| **1** to **9** | Names of the layers. Puppeteer suggests them if they end in a number, such as `eyes_01` |

**Apply at Playhead** adds the keyframes. The setup is saved in `config/puppeteer/eye-focus.properties` when you register or close the
window. Stories can use it directly with `[lookat john target=lily]`.

---

## Export and Registration

Most animations only need [Apply to Script](#apply-and-refresh). Register an animation if several places should play it, or if
you want to keep it in a file of its own.

### Register a Timeline

1. Give the animation a name in the **Register** toolbar, which you can show as described in [Use floating toolbars](#use-floating-toolbars).
   Use letters, numbers, `_`, `-` and `.`.
2. Choose **File → Save & Register**. To play it from the linked script at once, choose
   **File → Workflow → Save as Reusable Animation and Apply…** instead.
3. Choose how the story plays it:
   - **Non-blocking** lets the dialogue continue during the animation.
   - **Blocking** waits for the end.
4. Read the summary and the warnings, and confirm.

Puppeteer writes `scripts/timelines/<name>.jes`. The earlier version is kept in `scripts/timelines/.backups/`. Errors prevent
registering.

To play it, write one of these in a script:

```vns
[call jes_timeline hero_entrance]
[call jes_timeline hero_entrance wait]
```

**Save & Register** never changes the script. **Save as Reusable Animation and Apply…** does, so save the script afterwards.

### Copy the code

**Ctrl/Cmd+Shift+C** copies only the timeline code. To paste an animation that Puppeteer can open again with its groups and anchors, use
**File → Workflow → Copy Editable Timeline Block**.

---

## Edit the Timeline Code

![Timeline Code and staged preview controls](../../assets/images/puppeteer/tour-tools/tools-code.png)

[Follow the numbered steps in the tour](puppeteer-tour-tools.md#test-an-edit-in-code).

**Code** above the preview shows the code of the animation. You can change it there or paste other code:

1. Edit the code. The panel now says **Manually edited**.
2. Click the button for staging. Puppeteer reads the code and shows the result on stage.
3. Commit it to keep the result, or discard it to return to the animation before.

In VNS, the code shows offsets and the stage shows scene coordinates. If Juniper starts at X = 960, staging
`x: 180` puts her at X = 1140. Restaging uses the same starting point, even if the playhead is at the turn.

The button for regenerating drops your text and writes the code of the animation again. The same commands are in the **Export** menu.
Apply and register work only after you commit or discard.

You can also edit the code in the script or in a `.jes` file. When you open it again, your changes win over the information that
Puppeteer stored in its comments. An entity that you edited by hand leaves the influence of groups, constraints and anchors, because the code
already includes their movement.

[Motifs](puppeteer-motifs.md) are expanded when the code is read. Keep the original text if you want to reuse them.

---

## Timeline Diagnostics

Puppeteer checks an animation when it writes code, when you apply it and when you register it. **Diagnostics → Verify Runtime Registration...**
checks it at any time. Errors prevent applying and registering, and warnings don't.

| Problem | Kind |
|---|---|
| The name of the timeline is empty, too long or has forbidden characters | Error |
| A sound or image file doesn't exist | Error |
| A path is absolute, so that it won't work in the finished game | Warning |
| A cue has no type, sound or channel, or a volume outside 0 to 1 | Error |
| A time or value isn't a number, or an easing is unknown | Error |
| An entity isn't in the scene | Warning |
| Opacity or pivot is outside 0 to 1, or the camera zoom is too small or very large | Warning |
| Camera keyframes are on entities or on several tracks | Warning |
| An animated group has no members | Warning |
| A keyframe or cue is after the end of the timeline | Warning |
| An entity can't turn around its anchor, see [Orbit Pivot Risk Badge](#orbit-pivot-risk-badge) | Warning |
| A layer has no counterpart in the game, see [below](#unresolved-layer-proxy-warnings) | Warning |

If you register or copy code with warnings of the last two kinds, a checkbox for each kind treats them as errors for this time.

### Unresolved Layer Proxy Warnings

The game finds the layers of a character by names such as `hero_arm_l`. This warning means that no entity on stage has the name that
belongs to an animated layer or group, so the animation may have no effect. Check that:

- the layer is part of the expression that is shown,
- the name matches the `@charlayer` or `@chargroup` in the script.

Puppeteer can only check this if it was opened from a script and knows which character is meant. It compares with the scene in the window, which
can differ from the game. Play the story if you are unsure.

---

## Keyboard Shortcuts

**Help → Keyboard Shortcuts** shows the most important ones in Puppeteer.

### Script

| Key | Action |
|---|---|
| `Ctrl/Cmd+Shift+A` (in the script editor) | Edit the animation at the cursor, or add one after this line |
| `Ctrl/Cmd+Enter` | Apply to the script |
| `Ctrl/Cmd+Shift+Enter` | Apply and return to the script |
| `Ctrl/Cmd+Shift+C` | Copy the code |

### Playback

| Key | Action |
|---|---|
| `Space` | Play or pause |
| `Home` / `End` | Go to the start / end |
| `Page Up` / `Page Down`, or `Ctrl/Cmd+Left` / `Ctrl/Cmd+Right` | Go to the previous / next keyframe |
| `Alt+,` / `Alt+.` | Go to the previous / next frame |

### Keyframes

| Key | Action |
|---|---|
| `K` | Add a keyframe at the playhead for the chosen property |
| `Delete` | Delete the selected keyframes |
| `Alt+Left` / `Alt+Right` | Move them by the snap step |
| `Alt+Shift+Left` / `Alt+Shift+Right` | Move them by 1 ms |
| `Alt+Shift+E` | Distribute them evenly |
| `Alt+Shift+R` | Reverse them |
| `Ctrl/Cmd+Alt+C` | Copy them |
| `Ctrl/Cmd+Alt+V` | Paste at the playhead |
| `Ctrl/Cmd+Alt+D` | Duplicate them one snap step later |
| `Ctrl/Cmd+Alt+F` | Zoom the timeline to the selection |

### Editing and Preview

| Key | Action |
|---|---|
| `Ctrl/Cmd+Z` | Undo |
| `Ctrl/Cmd+Shift+Z` or `Ctrl/Cmd+Y` | Redo |
| `Ctrl/Cmd+O` | Switch onion skins on or off |
| `A` | Switch the orbit tool on or off |
| `Shift+A` | Remove the orbit anchor of the selected entity |
| `R` (hold) | Turn the selection by dragging anywhere on the stage |
| `Esc` | Leave the focused preview |
| `Ctrl+Tab` / `Ctrl+Shift+Tab` | Next / previous tab of the Scene Inspector |

---

## Known Limitations

- **One scene at a time.** A `scene` cue can change the background, but moving to another scene is done by the script.
- **Slots depend on the size of the preview.** **Place Entity in VN Slot...** calculates the position from the size of the
  preview panel and not of the game. Check the position afterwards, or type it.
- **Presets have fixed positions.** See [Animation Presets](#animation-presets).
- **Clearing all audio or event cues can't be undone.** Puppeteer asks before it does this.
- **Long curved movements of groups make long code.** The game gets the movement of each member.
- **Chained animations** such as `then exit` can only be changed in the script.

---

## Related Docs

- [Puppeteer Overview & Architecture](puppeteer.md)
- [Puppeteer JES DSL Reference](puppeteer-jes-dsl.md)
- [Puppeteer Motifs](puppeteer-motifs.md)
- [Puppeteer Animation Timelines](../../scripting/timeline/animation/timeline-animation.md): the timeline runtime
- [Hand-Coding Timelines](../../scripting/timeline/animation/timeline-hand-coding.md)
- [Puppeteer Launcher Panel](../sidebars/right/sidebar-puppeteer-launcher.md)
- [VNS Interop](../../scripting/vns/integration/vns-interop.md): playing timelines from a story
- [VNS Characters](../../scripting/vns/presentation/vns-characters.md): positions, layers and expressions
- [Generated Puppeteer Screenshots](generated-puppeteer-screenshots.md)
