"""Point the page images at where you uploaded them.

Two ways:
  python tools/apply_image_base.py https://cdn.example.com/folder
      every image is <base>/<name>.png (one folder holds all of them)
  python tools/apply_image_base.py urls.txt
      a text file with one line per image: "<file name> <address>", e.g.
          hero.png https://cdn.modrinth.com/data/XXXX/images/abc123.png
      (Modrinth gives every gallery image its own address, so use this form there.)

Reads publish/DESCRIPTION.md and publish/ACIKLAMA_TR.md (they use "images/<name>.png") and writes
publish/ready/DESCRIPTION.md and publish/ready/ACIKLAMA_TR.md.
"""
import os
import sys

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "publish")
NAMES = ("hero.png", "h_pocket.png", "h_world.png", "h_keys.png", "h_compat.png", "h_faq.png")


def load_map(arg: str) -> dict[str, str]:
    if os.path.isfile(arg):
        mapping: dict[str, str] = {}
        with open(arg, encoding="utf-8") as src:
            for line in src:
                parts = line.split()
                if len(parts) == 2 and parts[0] in NAMES:
                    mapping[parts[0]] = parts[1]
        missing = [n for n in NAMES if n not in mapping]
        if missing:
            raise SystemExit("missing addresses for: " + ", ".join(missing))
        return mapping
    base = arg.rstrip("/")
    return {name: base + "/" + name for name in NAMES}


def main() -> None:
    if len(sys.argv) != 2:
        raise SystemExit(__doc__)
    mapping = load_map(sys.argv[1])
    out = os.path.join(ROOT, "ready")
    os.makedirs(out, exist_ok=True)
    for name in ("DESCRIPTION.md", "ACIKLAMA_TR.md"):
        with open(os.path.join(ROOT, name), encoding="utf-8") as src:
            text = src.read()
        for image, address in mapping.items():
            text = text.replace('src="images/' + image + '"', 'src="' + address + '"')
        with open(os.path.join(out, name), "w", encoding="utf-8") as dst:
            dst.write(text)
    print("written to", out)


if __name__ == "__main__":
    main()
