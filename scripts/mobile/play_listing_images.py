# Builds the Play listing images (docs/play-store/) from the app's icon layers and the /app screenshots.
# Run with the system Python, which has Pillow: /usr/bin/python3 scripts/mobile/play_listing_images.py
import os
from PIL import Image, ImageDraw, ImageFont
R = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..'))
A = R + '/mobile/assets/'
OUT = R + '/docs/play-store/'
NAVY = (3, 21, 59)
bg = Image.open(A + 'android-icon-background.png').convert('RGBA')
fg = Image.open(A + 'android-icon-foreground.png').convert('RGBA')
full = Image.alpha_composite(bg, fg)

# 1. Hi-res icon: 512 x 512, full square (Play masks the corners itself)
full.convert('RGB').resize((512, 512), Image.LANCZOS).save(OUT + 'icon-512.png', optimize=True)

# 2. Feature graphic: 1024 x 500, no alpha
fgc = Image.new('RGB', (1024, 500), NAVY)
tree = fg.crop(fg.getbbox())                     # just the tree
h = 360; w = round(tree.width * h / tree.height)
tree = tree.resize((w, h), Image.LANCZOS)
fgc.paste(tree, (70, 70), tree)
d = ImageDraw.Draw(fgc)
title = ImageFont.truetype('/System/Library/Fonts/Supplemental/Georgia Bold.ttf', 64)
sub = ImageFont.truetype('/System/Library/Fonts/Supplemental/Georgia.ttf', 32)
x = 70 + w + 50
d.text((x, 160), 'Common Root?', font=title, fill=(255, 255, 255))
d.text((x, 256), 'The Bible, the Quran and', font=sub, fill=(150, 225, 190))
d.text((x, 300), 'the Hadith, side by side', font=sub, fill=(150, 225, 190))
right = d.textbbox((x, 160), 'Common Root?', font=title)[2]
assert right < 980, right
fgc.save(OUT + 'feature-graphic.png', optimize=True)

# 3. Phone screenshots: 738 x 1600 is 2.17:1, past Play's 2:1 limit, so pad each to
#    900 x 1600 (9:16) on the app's navy, the picture centred and unscaled.
SHOTS = ['011_reader', '024_verse_notes', '013_verse_comments', '014_verse_commentary',
         '015_verse_compare', '017_verse_strongs', '018_search', '019_topics']
src = R + '/app/src/main/resources/META-INF/resources/images/app/'
for i, s in enumerate(SHOTS, 1):
    im = Image.open(src + s + '.jpg').convert('RGB')
    c = Image.new('RGB', (900, 1600), NAVY)
    c.paste(im, ((900 - im.width) // 2, (1600 - im.height) // 2))
    c.save(OUT + 'screenshots/%02d-%s.png' % (i, s.split('_', 1)[1].replace('_', '-')), optimize=True)
print('ok')
