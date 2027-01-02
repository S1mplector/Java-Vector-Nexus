# Play the tutorial

Open this folder as a project and press **Run**. Click **Start tutorial**, or move the blue maple leaf with the arrow keys and press Enter.

Choose a walkthrough for a direct explanation or a workshop to edit and run an example. Several story lessons let you make a prediction with Juniper. Use **Leave this for later** at the opening to return without marking the lesson complete.

## Choose a route

| What would you like to make? | Start here | Then try |
|---|---|---|
| A conversation with a choice | Writing and branching → Dialogue and timing → Dialogue | Choices and labels |
| Your first JES scene | JES scene construction → A postcard from scratch → Paper and ink → Draw the paper | Place the caption |
| A gesture with timing and easing | Animation workshop → Build a timed gesture → Position and timing → Set an arrival mark | Compare easing curves |
| A looping sprite | JES scene construction → Animated entities → Cells and playback → Cut a four-frame sheet | Play a named cycle |
| A production check | Production workshops → Rehearse a release → Packaging and attribution | Proof a custom Settings mark |
| A room you can walk through | Interactive worlds → Build a walkable world → Tilemaps and collision | Tile triggers |
| A Java extension | Java behind the dock → Read the dock painter → Call the dock from VNS | Paint inside the pencil lines |
| A build for a friend | Shipping a desktop game → Pick a format → Decide who supplies Java | Test what players receive |

Search by lesson, subtopic, group or branch with Ctrl+F or Command+F. Drag the map to pan. **Fit map** brings the whole tree back. **Back to topics** records the lesson once and returns to its lesson group. Choose **Progress and motion** to see your count or turn movement off.

Choose **Engine reference** on the map to search the complete engine manual. You can also open `assets/tutorial/engine-reference.html` in a browser. The text and code work offline. The course illustrations are included. Other illustrations and external links open on the web.

The code panel shows numbered lines from the project file named in its header. Save your edit and reopen the lesson to see the updated source. The panel reads the lines between the region comments, so you can add or remove lines without renumbering anything.

To edit an example, open its numbered file in `scripts/tutorial/`, change one value, save, and replay. Three starting points:

- **Writing and branching → Dialogue and timing → Dialogue** demonstrates speaker IDs, emphasis and inline effects. Move the bold tags and compare the rendered line.
- **Text and interfaces → Interactive screens → Reactive UI** opens the same panel at 25%, 50% and 75%. Check the bar and the Continue button in each case.
- **Game systems → Story and state → Saving and rollback** lets you save before a choice, set a value, then reload and test the other branch.

The editable map is in `config/ui/tutorial-topics.properties`. Its choice targets are authored in `scripts/story/tutorial_hub.vns`. Each branch lists its groups. Groups can list lessons directly or use a `.sections` list for a deeper level. Each section lists its lesson targets. Cards display the lesson title and a checkmark after completion. The same VNS category choices work on players that use the standard choice renderer. Sprite and backdrop declarations are in `scripts/definitions/characters.vns`. Their image files are in `assets/tutorial/`.

## Change Juniper’s expression

In **Characters and backgrounds → Cast and scenery → Expressions**, compare the same line with two different poses. Open `scripts/definitions/characters.vns` to find the four full-length drawings and their dialogue portraits. Try these lines in the same scene.

```text
[show juniper beside_code thoughtful_close]
juniper: Is that our boat?
[show juniper beside_code happy_close]
juniper: Over here!
```

Use `welcome`, `happy`, `thoughtful` or `surprised` to show her from head to toe. Add `_close` for the corresponding portrait. Keep the position and framing the same while comparing expressions.

Juniper’s outlines move in three held drawings at six frames per second. Choose **Progress and motion → Use reduced motion** to hold the original painting still. Open **Sprite effects** to compare the two versions. The shared settings for her portraits and full-length poses are in `scripts/definitions/juniper_motion.vns`. Adjust `fps` for speed or `amplitude` for how far the ink moves.

## Entering the tutorial

**Start tutorial** fades through white as the first lesson opens. Adjust `storyEntryFadeMs` in `config/menu/theme/menu.theme` or set it to `0` for an instant start.

The title piano fades in over 1.6 seconds. Change `bgmFadeInMs` in `menu.theme` to adjust it. The piano continues until the `bgm_crossfade` command at the start of `scripts/story/tutorial_hub.vns` blends in *Paper Boats at Dusk* over 2.4 seconds. The piano theme loops across topics and lessons. To change it, edit the track path in that command. The next two values set the crossfade time in milliseconds and whether the track loops.

## Menu sounds

Use **Settings → Sound Effects** to change their volume. In `config/menu/theme/menu.theme`, `menuMoveSfx` follows the selector, `menuConfirmSfx` plays on a choice, `menuBackSfx` accompanies a return and `menuAdjustSfx` marks a settings change. Point a key at another file in `assets/` to replace a sound, or clear its value to silence that cue.

## Artwork credits

The title pairs a lakeside cottage with *Light Between Leaves*. Juniper greets you with a view across the same lake. Both scenes were painted with scripted brush strokes in [Sudo Aquarelle](https://sudoaquarelle.com/) on cold-press paper. The watercolors, music and both lettering fonts are in `assets/tutorial/`. The subtitle records the JVN version that created the tutorial. Edit it and the menu labels in `config/menu/menus/main.menu`. In `config/menu/theme/menu.theme`, `accentColor` sets the blue of the leaf and `backgroundBlurRadius` softens the painting. Set the radius to `0` to see the original brushwork.

The optional dock (`mainMenuPresentation=dock`) uses four editable SVGs in `assets/tutorial/icons/`. The legacy pencil icons used in the painting example are by Lightning Draws (@LightningTheAn1). The watercolor overlays were generated for JVN. The project includes the artist attribution and upstream license in `assets/tutorial/icons/`. [Artist](https://x.com/LightningTheAn1)
