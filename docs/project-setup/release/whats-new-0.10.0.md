# JVN 0.10.0

JVN 0.10.0 is a minor preview of the engine. It expands Ginger’s playable tutorial and improves the checks that run when you ship a desktop game.

## Learn with Ginger

Create a **Tutorial** project in the editor and choose **Start tutorial**. The map opens at **Dialogue and timing**. Its 76 lessons are arranged in 16 branches and 32 groups. Each lesson begins with a prediction. You can ask Ginger to explain, go straight to the demonstration, or return to the group and leave the lesson for later. Existing projects keep their own authored scripts. [Tutorial guide](https://javavectornexus.com/doc.html?page=docs/guides/jvn-tutorial.md)

The title uses Simjot’s Java2D dock with a soft orange highlight and watercolor that appears as an icon lifts. The Java lessons trace an action from keyboard focus through the painter to VNS. The project also includes a searchable offline engine reference.

## Ship a desktop game

**Build & Publish** shows the Gradle process result and refreshes the artifact list when a build finishes. The desktop checks extract each package and invoke its game launcher. The matrix covers Windows x64, Linux x64, Intel macOS and Apple Silicon. The reusable shipping workflow can include a portable ZIP alongside the self-contained formats. [Build system](https://javavectornexus.com/doc.html?page=docs/project-setup/release/build-system.md)

Runtime selection checks the modules the game needs. An inline Java game needs a compiler, so its portable package requires a full JDK 21 or newer. Windows signing runs on the staged launcher before verification and installer creation. [Deployment guide](https://javavectornexus.com/doc.html?page=docs/project-setup/release/deployment.md)

## License and credits

Settings shows the actual engine version used to build the game. For this preview the credit ends in **(0.10.0)**. The engine ships License v1.2 and Terms v1.1. Existing receipts for those documents remain valid. The editable tutorial includes the separate notices for its dock code, icon artist, font and Markdown renderer. [Licensing guide](https://javavectornexus.com/doc.html?page=docs/project-setup/release/licensing.md)

## Downloads

The preview includes the Engine Hub for Windows x64, Linux x64 and Apple Silicon, plus the editable Tutorial project. [Download JVN 0.10.0](https://github.com/S1mplector/Java-Vector-Nexus/releases/tag/engine-v0.10.0)
