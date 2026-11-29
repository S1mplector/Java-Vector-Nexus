# Play the tutorial

Open this folder as a project and press **Run**. On the title screen, point at the dock to spread the pencil icons. Choose **Start tutorial**, or use the arrow keys and Enter.

Each lesson opens with a question. Take a moment to predict the answer. Choose **Work it through with Ginger** for a worked explanation. You can read the question again or continue to the demonstration when you’re ready. **Leave this for later** takes you back to the same group and leaves the lesson open for another day. On a return visit, **Go to the demonstration** takes you straight to the example.

## Choose a route

| What would you like to make? | Start here | Then try |
|---|---|---|
| A conversation with a choice | Writing and branching → Dialogue and timing → Dialogue | Choices and labels |
| A room you can walk through | Interactive worlds → Build a walkable world → Tilemaps and collision | Tile triggers |
| A Java extension | Java behind the dock → Read the dock painter → Call the dock from VNS | Paint inside the pencil lines |
| A build for a friend | Shipping a desktop game → Pick a format → Decide who supplies Java | Test what players receive |

Search by lesson, group or branch with Ctrl+F or Command+F. Drag the map to pan. **Fit map** brings the whole tree back. **Back to topics** records the lesson once and returns to its lesson group. Choose **Progress and motion** to see your count or turn movement off.

Choose **Engine reference** on the map to search the complete engine manual. You can also open `assets/tutorial/engine-reference.html` in a browser. The text and code work offline. Illustrations and external links use the public documentation site.

The code panel shows numbered lines from the project file named in its header. Save your edit and reopen the lesson to see the updated source. The panel reads the lines between the region comments, so you can add or remove lines without renumbering anything.

To edit an example, open its numbered file in `scripts/tutorial/`, change one value, save, and replay. Three starting points:

- **Writing and branching → Dialogue and timing → Dialogue** demonstrates speaker IDs, emphasis and inline effects. Move the bold tags and compare the rendered line.
- **Text and interfaces → Interactive screens → Reactive UI** opens the same panel at 25% and 75%. Check the bar and the Continue button in each case.
- **Game systems → Story and state → Saving and rollback** lets you save before a choice, set a value, then reload and test the other branch.

The editable map is in `config/ui/tutorial-topics.properties`. Its choice targets are authored in `scripts/story/tutorial_hub.vns`. Each branch lists its groups, and each group lists lesson targets. Cards display the lesson title and a checkmark after completion. The same VNS category choices work on players that use the standard choice renderer. Sprite and backdrop declarations are in `scripts/definitions/characters.vns`. Their image files are in `assets/tutorial/`.

## Artwork credits

The pencil icons on the title dock are by Lightning Draws (@LightningTheAn1). The watercolor overlays were generated for JVN. The project includes the artist attribution and upstream license in `assets/tutorial/icons/`. [Artist](https://x.com/LightningTheAn1)
