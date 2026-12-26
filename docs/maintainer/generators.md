# Updating generated resources

The checked-in resources are the inputs to the build. A normal build needs no asset generation. Some generated files contain later hand edits, including the standalone recipes, tooltips and manual pages.

## Safe workflow

1. Make a scratch copy of the complete source tree. Include `tools/`, `art/` and the existing resources. Work from the root of that copy. Several scripts write relative to their own location.
2. Edit the owning input and run only the relevant generator in the copy. The four scripts marked below require an explicit `--force`. This flag enables writes and does not redirect output.
3. Compare the entire copy with your working tree. Transfer the intended changes, preserving the standalone recipes, English and Spanish text, custom model overrides and disabled shapes. Review any changes to the generator inputs under `tools/lang/` as well.
4. Run `python -I tools/bulwark_check.py assets` and the [offline build](../../README.md#build-and-verification). Check the affected models, recipes and translations in a disposable profile.

| Area | Source and generator |
| --- | --- |
| Base models, recipes, loot and translations | `tools/gen_assets.py --force` uses Blockbench export manifests to skip owned models. |
| Generator classes | `tools/gen_generator_classes.py --force` writes resources and class text relative to the script. |
| Shape text | `tools/gen_lang_shapes.py --force` writes `tools/lang/shapes.json` for the base resource generator. Check both locales. |
| Patchouli manual | `tools/gen_manual.py --force` regenerates pages. Run `python -B tools/standalone_manual.py` separately to preview the standalone corrections, then review the remaining edits by hand. |
| Machine models and textures | Edit the [Blockbench sources](../../art/blockbench/). Check both export manifests. Run `tools/bb_export.py` before `tools/bb_machines.py`. |
| Sounds | [Sound credits](../../SOUND_CREDITS.md) list each event and its source. |

Use the [data format guide](../../DATA_FORMATS.md) and [example resource pack](../../examples/resourcepack/) for look overrides.
