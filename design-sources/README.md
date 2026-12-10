# design-sources/ (developer kit only — never packaged)

Verbatim copies of the v7 vector scenes (`artwork/*.svg`) and the original catalogue JSON files, kept so the
Kotlin artwork can be regenerated deterministically:

    python3 tools/svg_to_kotlin.py design-sources/artwork \
        core/designsystem/src/main/kotlin/com/arpk/cwacg/core/designsystem/card/art/generated

This folder is outside every Android source set; `:app:verifyNoCardImages` checks that no SVG, HTML or card
raster ends up in the APK/AAB. Card scans (`assets/*.webp`), `archive.html` and `card_preview.html` remain in the
parent hand-off folder as reference material only.
