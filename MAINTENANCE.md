# Maintenance

## Release

1. Ensure that the `[Unreleased]` section of [CHANGELOG.md](./CHANGELOG.md) is up to date with all relevant changes.
   See https://github.com/JetBrains/gradle-changelog-plugin for the changelog format.
2. Update `pluginVersion` in [gradle.properties](./gradle.properties), and merge both changes to `main`.
3. Wait for [build.yml](./.github/workflows/build.yml) to finish on the latest commit of `main`. When its tests and
   plugin verification pass, it creates a draft release with the unreleased changelog and the signed plugin zip.
4. Check the draft on the [releases page](https://github.com/oxc-project/oxc-intellij-plugin/releases). Every build of
   `main` replaces the draft, so any edits made to it are lost when something else is merged.
5. When ready to release, publish the draft. This runs [release.yml](./.github/workflows/release.yml), which uploads the
   signed zip to JetBrains Marketplace and creates a PR that moves the release notes to the new version's section of the
   changelog.
6. Merge the changelog PR.

### Secrets

The workflows need these repository secrets:

- `CERTIFICATE_CHAIN`, `PRIVATE_KEY` and `PRIVATE_KEY_PASSWORD` to
  [sign the plugin](https://plugins.jetbrains.com/docs/intellij/plugin-signing.html) in the build.
- `PUBLISH_TOKEN` to upload the plugin to JetBrains Marketplace.
- `APP_ID` and `APP_PRIVATE_KEY` for the GitHub App that creates the changelog PR.
