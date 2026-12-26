# Working on Create: Bulwark

Start with the [build instructions](README.md#build-and-verification), [architecture](docs/maintainer/architecture.md) and [data formats](DATA_FORMATS.md). Use a separate test profile and a disposable world. Keep local dependencies, caches, launch settings and test saves outside the source tree.

## Compile inputs

Point `BULWARK_INSTANCE_MODS` at a directory containing these nine files. The [Gradle build](build.gradle) declares their exact filenames. Some optional gameplay integrations need their APIs at compile time. `python -I tools/fetch_inputs.py <directory>` downloads all nine from Modrinth and compares each with a fixed checksum. They belong to their authors: do not commit or redistribute them.

| Input | Filename |
| --- | --- |
| Create | `create-1.21.1-6.0.10.jar` |
| Sable | `sable-neoforge-1.21.1-2.0.6.jar` |
| Create Radar | `create_radar-5.1.1-1.21.1.jar` |
| Vista | `vista-1.21.1-6.0.4-neoforge.jar` |
| Just Enough Items | `jei-1.21.1-neoforge-19.76.1.484.jar` |
| CC: Tweaked | `cc-tweaked-1.21.1-forge-1.119.0.jar` |
| Jade | `Jade-1.21.1-NeoForge-15.10.6.jar` |
| Xaero's Minimap | `xaerominimap-neoforge-1.21.1-26.6.0.jar` |
| Xaero's World Map | `xaeroworldmap-neoforge-1.21.1-1.47.0.jar` |

Gradle extracts Registrate, Flywheel and Ponder from Create and Companion from Sable. After building, run `python -I tools/bulwark_check.py deps --pack "<directory>" --hashes` to compare the extracted libraries with their parent JARs. The [tooling guide](docs/maintainer/tooling.md) covers the local build lock and asset workflow.

## Reviewing changes

- Keep edit permissions and field state authoritative on the server. Preserve registry IDs, save formats and network compatibility. Cover a behavior change with a regression test.
- Keep English and Spanish keys aligned. Follow the [asset generation guide](docs/maintainer/generators.md) and review generated differences. Include original assets and any necessary attribution. Contributions are published under the [MIT licence](LICENSE). Say in the pull request when AI made a substantial part of it.
- Run the offline build, asset checks and release check from the README. Use the [validation guide](docs/maintainer/validation.md) for profiling and server tests. Check rendering changes in the affected scenes.
- Describe what changed, how to reproduce it, the versions tested and any unverified cases. Share only relevant, redacted log excerpts.

## Automatic checks

[The workflow](.github/workflows/build.yml) runs on every push and pull request. It checks the resources, downloads the compile inputs, builds, runs the tests and inspects the JAR. It does not upload the JAR. Speed checks (`perfCheck`), the client lab and the server lab need a real machine and stay manual.

## Preparing a release

1. Complete the [acceptance checklist](docs/maintainer/manual-tests-0.12.md) with the intended pack, including two players, reload, restart, moving ships and shader views. Record any unresolved issues.
2. When the release is approved, update `mod_version` in [gradle.properties](gradle.properties), both readmes and the [changelog](CHANGELOG.md). Retain previous candidate evidence separately.
3. Build the final version from a fresh source tree. Check the version inside the JAR, verify its SHA-256 and repeat acceptance on those exact bytes. Keep logs, third-party mods and compiled artifacts out of commits.
4. Review the source diff against the destination branch and confirm the intended visibility and distribution terms before publishing. Preserve the existing repository history.
