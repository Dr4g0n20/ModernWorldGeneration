# Modern plains village template conversion

The mod uses Minecraft 1.12.2, while modern Java Edition village templates use newer
block names and block-state properties. This tool converts the plains-village
structure templates from a modern client JAR into a local 1.12.2-oriented template
library.

## 1. Install the converter dependency

From the repository root:

\`\`\`bash
python -m pip install -r tools/requirements.txt
\`\`\`

## 2. Convert your own modern Minecraft client JAR

For example:

\`\`\`bash
python tools/convert_modern_village.py --jar "/path/to/your/modern-version.jar"
\`\`\`

By default, converted files are written under:

\`\`\`
config/modernworldgeneration/village_templates/
\`\`\`

You can choose another local output folder with \`--output\`.

## Notes

- Use a modern Java Edition client JAR that contains the plains village templates.
- The converter reads the JAR locally; it does not download game files.
- Newer blocks without a 1.12.2 equivalent are replaced with the closest available
  block where practical. Review the warning list printed after conversion.
- Newer entity data is removed; the town generator will handle villager spawning.
- Converted vanilla templates are local runtime assets. Do not commit or redistribute
  them with the source repository. The repository's \`.gitignore\` excludes the
  default output folder.
- This is the template-conversion stage only. The town planner and terrain-aware
  placement system are separate implementation stages.
