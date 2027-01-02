# Sidebar — Story Map

Multi-arc story planning tool for VNS projects. Manages narrative arcs, links between them, and visualizes the story graph.

Source: `modules/editor/src/main/java/com/jvn/editor/ui/StoryTimelineView.java`

---

## Overview

The Story Map lets authors plan and visualize the high-level narrative structure of a VNS project. Each story beat is an **arc** that points to a `.vns` script file, and arcs are connected by **links** that represent narrative transitions.

- **Open it:** **View → Panels → Workspace → Story Map**
- **Tab name:** Story Map
- **Project file:** `config/story/story.storymap` (legacy fallback files are still loadable)

---

## Follow a preview

Open the Story Map while playing a VNS preview. Turn **Focus** off to see the canvas. The **Preview** button locates the current arc in amber. Green outlines mark visited arcs and green arrows show connections identified from consecutive visits. Hover over the button for recent script names and labels.

Give each arc a unique name. If several arcs use the same script, give them distinct entry labels. An unmapped script interrupts the trail. When more than one link fits, the map leaves those arrows unmarked. The overlay keeps up to 512 recent entries. Restarting the preview, reloading or restoring a saved position starts a fresh trail.

[Record a route or test choices](../../../scripting/vns/guides/vns-debugging.md#test-story-routes) to compare the path you played with the links you planned.

## Concepts

### Arc

A named story segment. Each arc has:

| Field | Description |
|-------|-------------|
| **Name** | Unique arc identifier (e.g., "Prologue", "Chapter 1") |
| **Script** | Relative path to the `.vns` script file |
| **Entry Label** | Optional label within the script to start at |
| **Cluster** | Optional grouping tag for visual organization |
| **X / Y** | Position on the story graph canvas |

### Link

A directed connection between arcs:

| Field | Description |
|-------|-------------|
| **From Arc** | Source arc name |
| **From Label** | Optional label within the source arc |
| **To Arc** | Target arc name |
| **To Label** | Optional label within the target arc (defaults to arc's entry label) |

### Cluster

An optional grouping tag assigned to arcs. The cluster filter ComboBox lets you show only arcs in a specific cluster, useful for large projects with many story branches.

---

## UI Layout

Maps with more than 12 arcs open in **Focus**. The selected arc appears above a list of connections. Follow **→** to see a destination or **←** to return to a source. Each row shows the transition labels. Select **Show canvas** to edit the graph, or **Focus** to return to the list.

Search by name, script, label, cluster or tag. Press Enter to advance through matches. Drag the divider to give the graph or the lower tabs more room.

## Routes

Select the **From** arc and a destination on the map. **Shortest path** shows one shortest sequence of directed links, including transition labels. Click a step to select it. The default start is the first arc tagged `entry`, falling back to the first arc in the file.

| Check | What the list shows |
|---|---|
| Branches | Arcs with multiple outgoing links |
| Merges | Arcs with multiple incoming links |
| Map ends | Arcs with no outgoing link to another valid map node or themselves |
| Unreachable | Arcs that cannot be reached from **From** |
| No path to an end | Reachable arcs from which every mapped route stays inside a loop or leads into one |

Analysis follows links between known arcs across the whole map, including hidden clusters. Script conditions, variable values and unmapped jumps can change what happens during play. For example, each tutorial lesson is a map end because the map records the outgoing hub links only.

## Live

Choose **Run entry** to play the selected arc. Open **Live** to inspect the most recent game launched from this project. The launch script stays visible when you select a different arc. The runtime samples the displayed scene, frame rate, game heap and VN image caches about once a second.

Each cache lists estimated memory, entry count, hits, misses and the most recent resident key. Shared images and generated composites can overlap in memory. Adding the cache estimates to the heap value would double count some allocations.

**Capture assets** asks the running game for a snapshot of resident image keys and project images outside its source caches. **Inspector** opens the full Render inspector in the Run Workspace. Both actions need a live game sample.

## Toolbar

| Action | Result |
|---|---|
| Run entry | Start the selected script at its configured entry label |
| Open | Edit the selected script |
| Add Arc / Add Link | Create an arc or connect two arcs |
| Connections | Jump to a linked arc |
| Map tools | Edit, copy a goto, arrange, fit, validate, refresh or delete |

Refresh preserves references to missing scripts. Use **Map tools → Validate** to find them and repair or remove them explicitly.

---

## Story Graph Canvas

The graph area renders arcs as rectangular nodes and links as directed edges with arrowheads.

### Interactions

| Action | Result |
|--------|--------|
| **Drag a node** | Repositions the arc on the canvas (position is persisted) |
| **Click a node** | Selects the arc in the Arcs list |
| **Double-click a node** | Opens the arc's `.vns` script file |
| **Right-click a node** | Delete arc context action |
| **Ctrl/Cmd + Scroll** | Zoom the graph (0.025× – 2.0×) |
| **Pan** | Scroll bars or drag the canvas background |
| **Drag a `.vns` file onto the graph** | Creates an arc from the dropped file automatically |

### Graph Hints

When the graph is empty, a hint label is displayed: *"Add an arc or drag a .vns script here to start your timeline."*

### Find / Highlight

Typing in the Find text field highlights matching arc nodes on the canvas. Selecting an arc or link in the list views also highlights the corresponding node.

![Graph Canvas](../../../assets/images/sidebars/story-timeline/story_timeline_graph.png)

---

## Arc & Link Lists

### Arcs Tab

Each row shows the name and cluster. Hover for the script, entry label and tags.

| Action | Shortcut |
|--------|----------|
| Open arc script | Double-click or Enter |
| Delete arc | Delete / Backspace key |

**Context menu:** Open Script, Edit Arc..., Delete Arc

### Links Tab

Each row displays: `FromArc:fromLabel  ->  ToArc:toLabel`

| Action | Shortcut |
|--------|----------|
| Open target arc | Double-click or Enter |
| Delete link | Delete / Backspace key |

**Context menu:** Open Target Arc, Edit Link..., Copy Goto, Delete Link

![Arcs and Links Lists](../../../assets/images/sidebars/story-timeline/story_timeline_lists.png)

---

## Edit Dialogs

### Edit Arc

| Field | Description |
|-------|-------------|
| **Name** | Arc display name (must be unique) |
| **Script** | Relative path to `.vns` file (with Browse... button) |
| **Entry Label** | Optional starting label within the script |
| **Cluster** | Optional grouping tag |

Renaming an arc automatically updates all links that reference it.

### Edit Link

| Field | Description |
|-------|-------------|
| **From Arc** | ComboBox of all arcs |
| **From Label** | Optional source label |
| **To Arc** | ComboBox of all arcs |
| **To Label** | Optional target label |

---

## Validation

The **Validate** button runs comprehensive checks:

1. **Script file existence** — verifies each arc's `.vns` file exists on disk
2. **Entry label resolution** — parses the script and confirms the entry label exists using `VnScriptParser`
3. **Link target resolution** — verifies each link's target arc exists and its target label resolves

Results are shown in a dialog:
- **"Story map OK"** if no issues found
- A scrollable text area listing all issues if problems are detected

Example validation output:
```text
Missing script for arc 'Chapter 3': scripts/ch3.vns
Arc 'Prologue' missing entry label 'start_battle'
Link target label missing: Chapter 2:ending_b
```

---

## Drag-and-Drop

You can drag `.vns` files directly from the OS file manager or the Project Explorer onto the story graph canvas:
- The arc is created automatically with the filename as the arc name
- The script path is set to the project-relative path of the dropped file
- Only `.vns` files are accepted (other file types are ignored)

---

## File Format

The default project map lives in `config/story/story.storymap`. The editor also reads older pipe-delimited maps.

```text
arc "Prologue" script "scripts/prologue.vns" entry "start" tags "entry" at 40,40
arc "Chapter 1" script "scripts/ch1.vns" entry "begin" at 270,40
link Prologue:end_choice_a -> "Chapter 1":begin
```

The fields of an arc must be in this order: `script`, `entry`, `cluster`, `priority`, `color`, `tags`, `at`. Lines that start with `#` are comments. When the map is saved, comments and lines that can't be read are kept and moved to the top of the file.

---

## State Persistence

- Node positions are saved as part of the timeline file
- The timeline is loaded automatically when a project is opened
- Changes trigger auto-save
- Cluster filter state and zoom level are session-only (not persisted)

---

## Related Docs

- [Sidebar Utilities Overview](../overview/sidebar-utilities.md) — all sidebar panels
- [VNS Scripting](../../../scripting/vns/overview/vns-scripting.md) — VNS script format and commands
- [Label Flow Map](../right/sidebar-label-flow-map.md) — per-script label flow visualization
