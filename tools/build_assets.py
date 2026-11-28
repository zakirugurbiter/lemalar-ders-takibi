"""Copy the shared web page into the Android app, with fonts bundled for offline use."""
import re, sys, pathlib
src, out = pathlib.Path(sys.argv[1]), pathlib.Path(sys.argv[2])
html = src.read_text()
faces = []
def face(fam, file, w, rng): faces.append(f"@font-face{{font-family:'{fam}';font-weight:{w};font-display:swap;src:url(fonts/{file}) format('woff2');unicode-range:{rng}}}")
LAT="U+0000-00FF,U+0131,U+0152-0153,U+02BB-02BC,U+02C6,U+02DA,U+02DC,U+2000-206F,U+20AC,U+2122,U+2191,U+2193,U+2212,U+2215,U+FEFF,U+FFFD"
EXT="U+0100-02AF,U+0304,U+0308,U+0329,U+1E00-1E9F,U+1EF2-1EFF,U+2020,U+20A0-20AB,U+20AD-20C0,U+2113,U+2C60-2C7F,U+A720-A7FF"
for w in (400,600,700):
    face("Figtree", f"figtree-latin-{w}-normal.woff2", w, LAT); face("Figtree", f"figtree-latin-ext-{w}-normal.woff2", w, EXT)
for w in (500,700):
    face("Literata", f"literata-latin-{w}-normal.woff2", w, LAT); face("Literata", f"literata-latin-ext-{w}-normal.woff2", w, EXT)
for w in (400,700):
    face("Aref Ruqaa", f"aref-ruqaa-arabic-{w}-normal.woff2", w, "U+0600-06FF,U+0750-077F,U+200C-200E,U+FB50-FDFF,U+FE70-FEFF,U+0020-0040")
faces.append("@font-face{font-family:'e-Kalem';font-display:swap;src:url(fonts/eKalemDuz.ttf) format('truetype')}")
html = re.sub(r'<link rel="preconnect"[^>]*>\s*', '', html)
html = re.sub(r'<link href="https://fonts.googleapis.com[^>]*>', '<style>'+''.join(faces)+'</style>', html)
html = html.replace('html{--rkf:"Aref Ruqaa"}', 'html{--rkf:"e-Kalem","Aref Ruqaa"}')
assert 'fonts.googleapis' not in html and '"e-Kalem","Aref Ruqaa"' in html
out.write_text(html)
print("ok", len(html))
