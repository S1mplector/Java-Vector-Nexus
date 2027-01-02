# Puppeteer tour · Workspace and scene

**Part 1 · Workspace** · [Part 2 · Motion](puppeteer-tour-motion.md) · [Part 3 · Clips, cues and export](puppeteer-tour-tools.md) · [Editor guide](puppeteer-editor-guide.md)

This is Juniper at the turn of a three-second sidestep. You'll set up the scene here, animate her in Part 2, then add expressions and sound in Part 3. The numbers in each picture match the steps below it.

## Find your way around

![Puppeteer with the pose bar, Scene Inspector, Preview, Keyframes, Timeline and status bar marked around Juniper at the lake.](../../assets/images/puppeteer/tour/workspace.png)

1. Use the top bar to try a pose and check which script will receive the animation.
2. In **Scene Inspector**, the highlighted row shows which character, background or prop is selected. Puppeteer calls these *entities*.
3. Look for the purple outline in **Preview**. It should enclose Juniper alone.
4. **Keyframes** shows the exact time and value of a selected diamond. A keyframe stores one value at one time, such as horizontal position at 1500 ms.
5. **Timeline** shows those diamonds in rows. Drag the ruler to move the pink playhead and see the pose at a particular time. A fresh scene has no diamonds yet.
6. Read the bottom bar before editing. It shows the current time, selection, snap interval and save state.

Open any screenshot at full size to read the smaller controls. For a shorter first animation, follow the [sidestep exercise](puppeteer-sidestep.md).

## Open the scene at the right line

In a **Tutorial** project, create and save `scripts/story/greeting.vns`. If you already made it for the sidestep exercise, use that copy.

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

Put the cursor on the `[show juniper center welcome]` line. Open the [Puppeteer Launcher](../sidebars/right/sidebar-puppeteer-launcher.md) in the editor sidebar.

![Launcher showing the show command on line 7, Juniper as the visible character and the results of the asset check.](../../assets/images/puppeteer/tour/launcher.png)

1. Check **Line 7**. If you stop one line earlier, the lake is there but Juniper hasn't entered yet.
2. Look for **juniper** under **Visible Characters** and **lakeside** in the scene snapshot.
3. Read **Snapshot Diagnostics**. If an asset is missing, compare its file name and folder with the declarations above.
4. Choose **Launch @ Cursor**. You can also right-click the line and choose **Animate from Here in Puppeteer**, or press **Ctrl/Cmd+Shift+A**.
5. Come back to **Registered Animations** to reopen a saved timeline. For an inline animation, right-click inside its timeline block and choose **Edit Animation in Puppeteer**.

**On a branching path**, play the route in the editor's story preview, then choose **File → Workflow → Use Running Story Preview** in Puppeteer. For a **JES scene**, open the `.jes` file and choose **Tools → Animation → Puppeteer (Window)**.

## Try a pose and put it back

Select **juniper** in **Entities**. Check that the outline surrounds her alone.

![Top bar with Play, Auto-Key and Set Pose, scene commands, the linked greeting script and both Apply buttons.](../../assets/images/puppeteer/tour/script.png)

1. **Play** or **Space** previews the shot. Press **Home** to return to the beginning.
2. Turn **Auto-Key** off. Drag Juniper a little to the right. Choose **Revert** to put her back, then switch Auto-Key on again. **Set Pose** would keep the pose by writing keys for position, pivot, rotation, scale and opacity.
3. Open **Scene details** to check the cast and location. **Assets…** opens the browser below. **Refresh Scene** rereads the script while keeping your animation.
4. Read the destination. For this example it should say **greeting.vns · start · after line 7**. **Locate Source** takes you there.
5. Leave **Apply** until you've made the movement. **Apply to Script** updates the open tab. **Apply & Return** also takes you to the new block. Save the script to write the changes to disk.

With Auto-Key on, releasing a drag writes keys for the properties you changed. If you accidentally move the character, undo the drag. For now the timeline should still be empty.

## Find and compare assets

Open **Assets…**. Juniper is already in the shot, so you can explore this window and close it without adding her twice.

![Asset browser with search, a character thumbnail, the comparison buttons, placement controls and Cue at Playhead.](../../assets/images/puppeteer/tour/assets.png)

1. Search for `juniper`. Clear the filters if the list is empty. **Import…** copies external images into the project. **Preset…** is for a layered character.
2. Select **juniper_welcome**. Check the path and the transparent edges around her hair and shoes.
3. Choose **Pin**, pick another image and hold **Hold to compare**. Switch between light and dark backdrops to spot halos.
4. To add something new, choose a position and **Make Background**, **Make Character** or **Make Prop**. Auto position spreads several selected images across the stage. Placing a picture alone doesn't declare a character in VNS.
5. To change an existing expression at a particular time, use **Cue at Playhead** with the matching asset. The movement keys stay in place.

## Choose what moves

### Entities and layers

![Entities tab with the filter, Juniper's row, track controls and Z order marked.](../../assets/images/puppeteer/tour/entities.png)

1. Type `jun` to narrow the list. Press **Esc** to clear the filter.
2. Select **juniper**. Check the outline again before dragging anything.
3. Try the eye icon, then show Juniper again. This hides her in the editor. To make her disappear during playback, key **Visible**. The lock protects keys from edits. Solo keeps the selection on one entity.
4. Check the **Z** badge when one object covers another. **Actions → Raise Layer (+10)** brings the selected object forward. **Lower Layer (-10)** sends it back.

### Groups

![A group named Cast with Juniper indented beneath it and the group controls highlighted.](../../assets/images/puppeteer/tour/group.png)

1. **+ Group** creates an empty container. For this exercise, start with Juniper selected instead.
2. Choose **Actions → Wrap in New Group**. Name the group **Cast**.
3. Look for Juniper indented beneath Cast. Animating Cast moves every member together. Each child can still move on its own.
4. A group lock protects the children too. The curved arrow keys neutral values for the group and its members. To remove just the container, choose **Ungroup Container**. Select Juniper again.

## Read the Selection tab

![Selection showing Juniper's welcome thumbnail, the expression key button and a Position X selection at 1500 ms.](../../assets/images/puppeteer/tour/selection.png)

1. Click **Selection**. Switch between inspector tabs with **Ctrl+Tab** when the panel has focus.
2. Find **welcome**. A character with more expressions will have more thumbnails.
3. **Key expression** sets the face at the playhead. Leave it unchanged here. [Part 3](puppeteer-tour-tools.md#change-expression-at-the-turn) shows how to add a second face.
4. Check the target, property, playhead time and number of selected keys. The picture shows the turn in the finished exercise. You'll start with zero selected keys.

### Change a transform or effect

Scroll down inside **Selection**. Try the following on a spare pose and undo the change afterward.

![Selection actions and Matrix / Effects showing the transform fields, Blur, Brightness and Key At Playhead.](../../assets/images/puppeteer/tour/matrix.png)

1. With keys in a row, **Prev Key** and **Next Key** take you directly to them. **Focus Timeline** brings the row into view.
2. Leave the diagonal at **1**, the other matrix entries and offsets at **0**. This is the identity transform. A small **MXY** value such as **0.1** would shear the picture sideways.
3. Try **Brightness** at **0.8** with **Blur** at **0**. Juniper should get darker while the lake stays the same.
4. Choose **Key At Playhead** to store the values. Undo once and check the timeline. **Fill Identity** resets the fields if you haven't keyed them yet.

### Mix color or key a custom value

![Color Matrix with the red, green, blue and alpha rows above the custom property name, value and key buttons.](../../assets/images/puppeteer/tour/color.png)

1. In **Color Matrix**, start from the diagonal of ones. Try **0.5** in the first box of the red row and key it. Juniper's warm tones should cool.
2. Undo that key. Choose **Fill Identity** to restore the neutral fields. The alpha row controls transparency.
3. Under **Custom Channels**, pick a numeric property your project uses and enter a value. A free-form name only produces a visible result when something in the project reads it.
4. **Key At Playhead** stores that value. **Remove Key** removes it at the current time. Skip this step in the stock Tutorial project.

## Check the whole scene

![Scene tab with track counts, duration, viewport resolution, camera values, preview and code controls and nested group export.](../../assets/images/puppeteer/tour/scene.png)

1. Select **Scene**. Check the duration, track count, groups, orbit anchors and lighting stage. This exercise lasts **3000 ms**.
2. Read **Viewport**. The screenshots use **1920 × 1080**, so the middle of the screen is at X = **960**.
3. Choose **Fit Preview** if you lose sight of the stage. **Focus Preview** frees up space. **Show Code Pane** reveals the generated text.
4. Leave **Export Nested Groups** on to keep the group structure when applying or registering an animation.

## Give a character a pivot

A pivot is the point that stays in place when a character turns. To make Juniper lean from her feet, put it between her shoes.

![Anchors tab with a named point between Juniper's shoes, Pick in Viewport and Set Pivot.](../../assets/images/puppeteer/tour/anchors.png)

1. Select Juniper and open **Anchors**.
2. Click between the shoes in the small picture, or choose **Pick in Viewport** and click the same spot on the stage.
3. Type `feet` and press **Enter**. The point here is halfway across and about 97% down the sprite.
4. Choose **Set Pivot**. The pivot is keyed at the playhead and Juniper stays in place. Hold **R** and drag to check that she leans around her shoes. Undo the test rotation and pivot key before the motion exercise.

## Set up a comfortable workspace

### Restore or resize a panel

![Layout menu with toolbar layout, UI scale, workspace presets and Dockers marked.](../../assets/images/puppeteer/tour/layout.png)

1. Choose **Layout → Toolbar Layout: Compact** if the top row feels crowded.
2. Change **UI Scale** to resize the controls. **Reset UI Scale** brings them back to their original size.
3. Under **Workspace Presets**, try **Animation Controls**. Use **Save Current Workspace…** to remember an arrangement for this project.
4. To reopen a closed panel, choose **Dockers → Main Dockers**, the panel name and **Restore**. Drag its header onto another panel to share a space as tabs, or onto a divider to split the space.

### Put playback and snapping within reach

Choose **Layout → Dockers → Floating Dockers**, a toolbar name and **Float**.

![Three floating toolbars showing the transport at 600 ms, a three-second timeline and 50 ms snapping.](../../assets/images/puppeteer/tour/floating.png)

1. **Transport** lets you rewind, play, pause and stop. Watch the time change while you drag the ruler.
2. **Timeline** sets duration and loop points. Enter **3000** for this shot.
3. Enable **Snap** and set it to **50**. Time edits now land on a 50 ms grid. This is separate from snapping objects together on the stage.

### Keep the stage clear

![Timeline controls in the toolbar row, Transport floating over the preview and Snap tucked into the right edge bar.](../../assets/images/puppeteer/tour/dock.png)

1. Right-click **Timeline** and choose **Return to Toolbar Row** to keep it above the stage.
2. Drag **Transport** by its header. Toolbars snap together when close. Right-click and choose **Unsnap This Docker** to move one on its own.
3. Right-click **Snap** and choose **Send to Edge Bar**. Move the pointer over the handle to find it again. **Pop Out From Edge Bar** brings it back onto the stage.

**Ready to animate?** Check that Juniper is visible, unlocked and centered. Return to **0 ms** and clear any test edits with Undo. **Help → Keyboard Shortcuts** lists the commands you can use while following along.

[Continue to Part 2 · Motion and timing](puppeteer-tour-motion.md) · [Jump to Part 3 · Clips, cues and export](puppeteer-tour-tools.md)
