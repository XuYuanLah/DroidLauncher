"""
Builds app/src/main/assets/google_fonts.tsv, the Google Fonts catalog the font browser lists.

The catalog comes from the google-font-metadata npm package (Fontsource), which mirrors the
Google Fonts API. To refresh it:

    npm pack google-font-metadata && tar xzf google-font-metadata-*.tgz
    python3 scripts/google_fonts_catalog.py package/data/google-fonts-v2.json app/src/main/assets/google_fonts.tsv

One family per line: family, category, and the upright weights it comes in, tab separated.
Fonts are downloaded at runtime from fonts.googleapis.com, so nothing here is a font file.
"""
import json
import sys


def main(source, target):
    with open(source, encoding="utf-8") as f:
        data = json.load(f)
    rows = []
    for font in data.values():
        weights = sorted(int(w) for w, styles in font["variants"].items() if "normal" in styles and w.isdigit())
        if not weights:
            continue  # italic-only families
        family = font["family"]
        if "\t" in family or "\n" in family:
            continue
        rows.append((family, font["category"], ",".join(str(w) for w in weights)))
    rows.sort(key=lambda r: r[0].lower())
    with open(target, "w", encoding="utf-8", newline="\n") as f:
        for row in rows:
            f.write("\t".join(row) + "\n")
    print(f"{len(rows)} families")


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2])
