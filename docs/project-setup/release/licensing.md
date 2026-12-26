# Distributing JVN and games

The [Mozilla Public License 2.0](../../../LICENSE.md) covers JVN's own engine,
editor, tools and documentation unless a separate notice applies.
The [Open Source Initiative](https://opensource.org/license/MPL-2.0) lists
the license under the SPDX identifier `MPL-2.0`.

## Shipping a game

You can sell your game. Separate files containing no MPL-covered code can keep
their own terms, including proprietary terms. This normally includes original
scripts, artwork, audio and game logic. A new file that incorporates covered
code can itself be a covered modification. See the [Mozilla FAQ, questions
8–11](https://www.mozilla.org/en-US/MPL/2.0/FAQ/).

When you distribute a JVN runtime, make its MPL-covered source available under
MPL 2.0 to recipients and tell them how to get it. Keep source notices intact
and make sure your game license preserves recipients' rights in the covered
source. See sections 3.1–3.4 of the license.

1. For an unchanged official release, check the `engine.version` in
   `JVN-EXPORT-CONTRACT.properties` and confirm that the matching
   `engine-v<version>` tag is available in the
   [source repository](https://github.com/S1mplector/Java-Vector-Nexus/tags).
2. For a development build, provide the exact source revision. If you changed
   JVN, include the modified covered files in source form or provide a working
   link to them. A link to upstream alone will omit your changes. Include
   instructions with the download or in an accompanying source notice.
3. Keep the exported `JVN-LICENSE.md` and `JVN-ATTRIBUTION.txt` with the game.
   Include any other notices your dependencies and assets require. The game's
   installer license is a separate document.
4. Check the installed package and follow your source instructions on a clean
   machine. The package verifier checks file integrity. It cannot verify the
   availability of source at a remote location.

## Optional Settings credit

The project wizard offers **Show JVN credit in Settings**. For an existing
project, put this line in `jvn.project` and relaunch or rebuild the game.

```properties
feature.settingsCredit=false
```

Omit the key or set it to `true` for the default **Made with JVN** credit.
JavaFX keeps the Settings and Back actions available when the footer is hidden.
Swing omits the toolbar that opens its credit-only information dialog.
To customize the visible mark, supply `assets/branding/jvn.svg`. Check its
contrast and readability in the smallest window you support.

Neither the on-screen credit nor a [local receipt](license-acceptance.md)
is a condition of the MPL. Hiding the credit leaves source and notice
obligations unchanged.

## Earlier versions and separate licenses

Earlier copies remain available under the terms under which they were
released. The new license does not retroactively change earlier MIT or JVN
Source-Available Attribution License grants. See the
[earlier MIT notices](../../../JVN-ATTRIBUTION.txt). Contributors retain
copyright in their work.

The JDK, JavaFX, dependencies and separately licensed files retain their
own terms. Check the components included in your build, including the following.

- [Simp3](../../../modules/audio/simp3/LICENSE)
- [Bundled fonts](../../../modules/core/src/main/resources/com/jvn/core/fonts/LICENSE-OFL.txt)
- [Material icons](../../../modules/editor/src/main/resources/com/jvn/editor/icons/material/LICENSE-Material-Icon-Theme.txt)
- [Tutorial icons and dock](../../../modules/fx/src/main/resources/assets/tutorial/icons/NOTICE.txt)
- [Tutorial reference vendor files](../../../modules/editor/src/tutorial-reference/vendor/LICENSE)
