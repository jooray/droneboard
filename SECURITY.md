# Security

Please report a security problem privately, not in a public issue, so it can be fixed before it is
known:

- on GitHub, with **Report a vulnerability** on the repository's Security tab, when that button is
  there;
- otherwise through the contact form at <https://hackyourself.io/contact/>, or as a direct message on
  Nostr to the Droneboard account (`droneboard@cypherpunk.today`,
  `npub13twdjamspmt5gzm3kczydmntnw5mxp8dr788ucxnqy40gvl3gm2qxwypc9`).

Say which version you tested (Settings → About) and how to reproduce the problem. A description is
enough; please do not send a ready-made exploit file unless asked.

What happens next: the report is checked against the current code, a fix is written with a test, and
it ships in the next release. The reporter is credited in the release unless they prefer not to be.
Details are made public only after the fixed version is out.

Only the latest release is supported. Droneboard has no `INTERNET` permission, so the things most
worth reporting are files it reads (imported dictionaries, backups, personal dictionary lists) and
anything that would let data leave the phone.
