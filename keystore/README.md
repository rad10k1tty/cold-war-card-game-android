# keystore/
`cwacg-dev-release.jks` + `keystore.properties` sign the release APK/AAB of the private prototype.
They are a development key generated for this hand-off: keep them private, never commit them to a public
repository and generate your own upload key before publishing (Play App Signing).
If `keystore.properties` is absent, release builds are produced unsigned.

GitHub Actions does not see these files (they are gitignored). To sign release builds in CI, add the repository
secrets `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD` — see "CI/CD" in the root README.md.
