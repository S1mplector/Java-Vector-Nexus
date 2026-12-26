# JVN Terms of Use and Electronic Acceptance

Version 2.0

## 1. Software license

The Mozilla Public License 2.0 governs covered JVN files. Separately licensed
materials retain their own terms. These Terms describe the optional local
receipt service and add no conditions to the software license. No receipt
or in-game credit is required to run JVN, build a game or distribute it.

## 2. Optional receipts

You may record your agreement to the displayed documents by entering your
name, selecting the agreement checkbox and choosing “Accept and save receipt”,
or by explicitly accepting through the CLI. Only act for an organization if
you have authority to do so. Opening or closing the page records nothing.

## 3. Record contents and local storage

On express acceptance, JVN stores a receipt on Your computer containing the
name and optional organization You supplied; a locally generated receipt
identifier; the computer-reported UTC time; the application version and
acceptance interface; the consent statement; copies of the displayed License
and Terms; their version identifiers and SHA-256 fingerprints; and a digital
signature made with a locally generated installation key.

The default location is `.jvn/legal` within Your operating-system user home.
The application displays the resolved location. The private signing key
remains in that local directory and is not included in receipt exports.
No email address, account password, hardware identifier, IP address, or machine
fingerprint is collected by this acceptance feature. No record is automatically
transmitted to S1mplector, the maintainers, or a remote service.

You may inspect, export, back up, or delete these local files. Exported receipts
contain the name and organization You supplied; share them only deliberately.
Deletion removes the application's local evidence and may cause a future
acceptance check to report no record. Deletion does not, by itself, rescind an
agreement validly made. Exported or independently retained copies are not
deleted when You delete the local files. Local records remain until You delete
them; JVN does not silently expire or remotely retain them.

## 4. Document changes

A receipt records only the document versions and contents actually presented
when it was created. Changing either document produces a different fingerprint
and makes an earlier receipt out of date for the current document set. No new
acceptance is inferred from an update. Historical receipts remain available.

## 5. Evidential limits

A locally generated signature supports integrity verification against its
public key. It is not identity verification, a certificate issued by a trusted
third party, a trusted timestamp, or conclusive proof that a particular person
accepted the documents. A person controlling the computer and signing key can
create or replace records. The computer-reported time can be inaccurate.

A maintainer seeking to rely on a receipt must assess its provenance and any
independent corroboration. This feature does not promise legal enforceability
in every jurisdiction. Any future account verification, remote retention, or
trusted timestamp service requires separate implementation and appropriate
notice; none is enabled by these Terms.
