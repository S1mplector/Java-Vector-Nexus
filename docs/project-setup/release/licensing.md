# Game Licensing and JVN Attribution

The [JVN Source-Available Attribution License](../../../LICENSE.md) is the
controlling text. This page explains its application to game releases.

## Public source and proprietary licensing

JVN's engine and utilities are publicly available under a custom proprietary,
source-available license. This is not a claim of OSI approval. Commercial use,
modification, and redistribution are permitted subject to the license.
Distributed JVN versions must have corresponding source publicly available at
no cost, including engine modifications and necessary build instructions.
For an unmodified engine, provide a working link to its exact source revision.
Independent game code, scripts, stories, artwork, music, and plugins may retain
their own licenses and do not have to be publicly released merely for using JVN.

## Required credit in a playable game

For every distributed desktop or mobile build covered by the new license,
include the required acknowledgement:

> Made with [JVN wordmark] (actual engine version)

Use the bundled SVG or place your own self-contained SVG at
`assets/branding/jvn.svg` in your project (up to 256 KiB). JavaFX and Swing
load it for the Settings credit. They use the bundled mark if the file is
missing or cannot be rendered. You can change the shapes, lettering style,
colors, and decoration. At the size shown in Settings, players must be able to
read **JVN**, in order, against the credit background. Keep the lettering at
75% effective opacity or higher, including all parent layers. The SVG background
can be transparent and antialiased edges are fine. Check the artwork in the
exported game's Settings. The engine supplies the accessible name and version.

Keep Settings reachable and the credit visible without scrolling. These
requirements apply to each distributed platform variant and update.

## License versions and receipts

License v1.3 permits custom attribution artwork. The acceptance terms remain
at v1.1. The published 0.10.0 and 0.10.1 releases shipped License v1.2.
Developer tools built with v1.3 ask for a new receipt when updating from v1.2.

In a wizard-generated Tutorial project, the pencil icons are by Lightning Draws (@LightningTheAn1). Their attribution and separate license are in `assets/tutorial/icons/`, alongside the notice for the adapted Simjot Java2D dock. The Caveat Brush font includes its OFL notice in `assets/tutorial/`. The offline reference embeds the MIT notice for its Markdown renderer.

## Exported notices and release checks

Portable desktop archives, bundled-runtime archives, and native package app
content include `JVN-LICENSE.md`, `JVN-ATTRIBUTION.txt`, and `JVN-EXPORT-CONTRACT.properties`. Native installers retain the game's separately
configured license file; JVN's notice does not replace the game's EULA.
Archive verification checks that the JVN notice files are present.

Before distribution:

- Open the actual build and verify that its in-game JVN credit is readable.
- Retain the packaged JVN notices and all applicable third-party notices.
- Provide the exact engine source revision, or publish corresponding modified
  engine source and build instructions as required by the license.
- Check third-party dependency, JDK, JavaFX, font, icon, and media obligations.

The runtime supplies the Settings credit. Final package verification checks
current acceptance, exact runtime jar hashes, bundled fallback SVG identity, engine version, and
license notices before release. Developers remain responsible for actual visual
compliance after any modification; automated checks do not certify legal compliance.

## Noncompliance and ownership

Under the new license, distribution permission for a noncompliant build
terminates. The distributor must stop affected distribution and remove or
disable downloads and listings under its control until compliance is restored
or written permission is obtained. S1mplector and other relevant rights holders,
or their expressly authorized representatives, may demand withdrawal and seek
remedies available under applicable law. Compliance prospectively reinstates
permission without extinguishing claims for earlier breaches.

Missing attribution does not automatically transfer ownership of a game or its
independent content. Maintainers enforce only rights they hold or are authorized
to represent; platform removal and judicial remedies are not guaranteed.

## Concealment and enforcement procedures

License version 1.2 expressly addresses modified or concealed binaries.
Renaming, obfuscation, stripped metadata, repackaging, encryption, recompilation,
modified exporters, wrappers, and separately downloaded runtime components do
not waive applicable license obligations. Protected JVN code and resources
retain their copyright protection when included in a Playable. A changed hash
is not proof that JVN has been removed. This is a legal condition, not a claim
that technical checks cannot be bypassed or that every generated byte belongs
to JVN. Independently authored game content retains its own ownership.

Section 6.1 of the license sets out the enforcement process: evidence review,
written notice and requested correction or withdrawal, appropriate complaints
to distribution platforms, and proceedings before a competent court or
tribunal where warranted. Rights holders may seek urgent relief without first
exhausting informal steps. Remedies and recoverable costs depend on applicable
law; no takedown or court outcome is guaranteed.

There is no universal software governing body to which every breach is reported.
A platform complaint must meet that platform's requirements. For example,
[US copyright notice-and-takedown procedures](https://www.copyright.gov/512/)
require a supported copyright claim and provide counter-notice procedures;
a licensing complaint does not automatically qualify.
[WIPO dispute-resolution services](https://www.wipo.int/en/web/business/settle-ip-disputes)
can assist with suitable disputes but are not an automatic enforcement agency.
Referral to police, prosecutors, or another public authority is reserved for
facts within that authority's legal remit, not simply an allegation of missing
credit. See [WIPO's copyright guidance](https://www.wipo.int/en/web/copyright/faq-copyright).

Changing the license text changes its acceptance fingerprint. Developers must
accept the updated documents before gated startup or export can continue;
previous receipts remain records of the documents originally accepted.

## Transition from MIT

Earlier MIT grants remain valid. This change cannot retroactively require
in-game credit for games made solely under those grants, revoke earlier MIT
permissions, or transfer another contributor's copyright. Earlier versions
retain their original terms and notice obligations. Separately licensed
third-party components retain their licenses.

The new terms apply to releases expressly made under them and only to rights
the relevant licensors can grant. Before publishing a release represented as
exclusively covered by the new terms, maintainers must establish the provenance
and necessary authorization for contributed material. Obtain qualified legal
review of this custom license and the intended enforcement process before
relying on them in a dispute.

## Electronic acceptance

The **Help → License & Terms** page records express acceptance of
the displayed documents. See [License Acceptance and Receipts](license-acceptance.md)
for storage, export, verification, and evidential limits. Startup and export
gates are enabled in 0.7.0.

## Related documentation

- [Build And Release Docs](README.md)
- [Build System](build-system.md)
- [Deployment & Packaging](deployment.md)
