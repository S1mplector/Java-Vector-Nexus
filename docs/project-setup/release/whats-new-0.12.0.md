# JVN 0.12.0 — Recovery, live editing and game distribution

## Ship a game

Set your game's own version in `jvn.project`. Choose **Ship Portable**, **Ship Desktop** or **Ship Native** to build the selected release, then check the package and its matching `.sha256` file. Select one package under **Artifacts** and choose **Export verified package…** to copy both files into an empty folder.

- Verification now compares each package to the checksum written during the build. If either file is missing or changed, rebuild from the project before sharing.
- Desktop exports exclude local release configuration, signing material, recovery drafts and earlier builds. Use `.jvnignore` for additional private files and inspect the finished package.
- Store and update bundles stage the selected packages separately from previous exports.

## Keep work in progress

- If another program edits or deletes your open file, the editor asks before replacing it. Save As keeps the original tab open if the write fails.
- Puppeteer keeps competing drafts separate and can preserve unfinished manual JES edits.
- Click a script line number or press F9 to toggle a breakpoint. Breakpoints follow edits, and hot reload tries to keep the current dialogue and nested returns.

## Recover a game save

Overwriting a valid slot keeps its previous generation in a sibling `.json.bak` file. If a save becomes unreadable, the desktop Load menu can offer recovery for game-specific slots. Confirm to keep the damaged file separately and restore the backup. Saves from newer schemas stay protected.
