#!/usr/bin/env python3
"""Build a portable, standalone HTML file from the editable project."""
from pathlib import Path
import re, json, base64, sys
root = Path(__file__).resolve().parents[1]
html = (root / 'index.html').read_text(encoding='utf-8')
html = re.sub(r'<link rel="stylesheet" href="(css/[^"\n]+)">', lambda m: '<style>' + (root / m[1]).read_text(encoding='utf-8').replace('../assets/themes/', 'assets/themes/') + '</style>', html)
html = re.sub(r'<script src="(js/[^"\n]+)"></script>', lambda m: '<script>' + (root / m[1]).read_text(encoding='utf-8') + '</script>', html)
manifest = json.loads((root / 'assets/manifest.json').read_text(encoding='utf-8'))
for asset in manifest['assets']:
    path = asset['path']
    data = base64.b64encode((root / path).read_bytes()).decode('ascii')
    html = html.replace(path, 'data:' + asset['mime'] + ';base64,' + data)
out = Path(sys.argv[1]) if len(sys.argv) > 1 else root / 'dist' / 'Nostalgia.html'
out.parent.mkdir(parents=True, exist_ok=True)
out.write_text(html, encoding='utf-8')
print(out)
