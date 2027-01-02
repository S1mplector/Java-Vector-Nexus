# JVN Documentation

> [!TIP]
> New to JVN? [Getting Started](guides/getting-started.md) gets it running, and the [Tutorial](guides/jvn-tutorial.md) then shows you around inside it. Looking up one thing? The [index](INDEX.md) lists every page. The [reading guide](guides/reading-the-docs.md) explains diagrams, notes and examples.

```mermaid
flowchart LR
  accTitle: Find the right JVN documentation
  accDescr: New authors follow the tutorial, project work uses editor and scripting guides, and reusable features use the plugin API. All paths lead to runtime testing and release.
  Start["What are you making?"] --> Learn["Learn: Tutorial"]
  Start --> Story["Story: VNS and presentation"]
  Start --> World["Interactive scene: JES"]
  Start --> Tool["Reusable feature: plugins"]
  Learn --> Test["Preview and test"]
  Story --> Test
  World --> Test
  Tool --> Test
  Test --> Ship["Package and release"]
```

The diagram is a route map, not a required sequence. Use the reference pages alongside the tool or script you are editing.

These Markdown files are the source of the documentation. [javavectornexus.com](https://javavectornexus.com) shows the
same pages with a search.

## Fast Routes

| Goal | Start Here |
|------|------------|
| Build and run JVN | [Getting Started](guides/getting-started.md) |
| Install the Engine Hub without building it | [Preview downloads](guides/getting-started.md#install-a-preview-build) |
| Launch and update JVN from one window | [JVN Engine Hub](editor/core/engine-hub.md) |
| Decide which layer to use | [Choose Your Path in JVN](guides/choose-your-path.md) |
| Identify project files | [Common JVN File Types](guides/common-file-types.md) |
| Work inside the editor | [JVN Editor Docs](editor/README.md) |
| Write a story | [VNS Overview](scripting/vns/overview/vns-scripting.md) |
| Write gameplay scenes | [JES Overview](scripting/jes/overview/jes-scripting.md) |
| Build menus and layouts | [Menu Profiles](scripting/ui/menus/menu-profiles.md) |
| Animate shots | [Puppeteer Editor Guide](editor/puppeteer/puppeteer-editor-guide.md) |
| Light a scene | [Scene Lighting Studio](editor/sidebars/right/sidebar-image-tint-tool.md) |
| Translate a game | [Localization Workflow](project-setup/content/localization.md) |
| Package a game | [Build And Release Docs](project-setup/release/README.md) |
| See where games can run | [Platform Runtimes](runtime/platforms/README.md) |
| Check what stays compatible in VNS and JES | [Scripting Language Contract](scripting/spec/README.md) |
| Build a JVN plugin | [Plugin Authoring](plugins/authoring.md) |

## Directory Map

| Directory | Coverage |
|-----------|----------|
| [`architecture/`](architecture/README.md) | How the engine is built, 2D rendering, performance and debugging |
| [`editor/`](editor/README.md) | Engine Hub, editor windows, settings, Puppeteer, sidebars, and editor-owned file formats |
| [`guides/`](guides/README.md) | Onboarding, by-example tutorials, cookbooks, integration recipes, and file-type orientation |
| [`project-setup/`](project-setup/README.md) | Project creation, content setup, collaboration, build, release, and deployment |
| [`plugins/`](plugins/README.md) | Plugin authoring, manifests, extension points, lifecycle, packaging, and compatibility |
| [`runtime/`](runtime/README.md) | Runtime behavior, interop, save/load, audio, asset resolution, and platform backends |
| [`scripting/`](scripting/README.md) | VNS, JES, contracts, timelines, menu profiles, layout DSL, and scripting internals |

## Maintenance Notes

- Pages named `generated-*.md` are written by the screenshot tasks. Don't edit them by hand.
- Follow the [Documentation Maintenance Guide](MAINTENANCE.md) when you add, move or review pages.
