"""Row of key verify poses for one outfit: py _tools/pose_sheet.py <id> -> <id>/qa/pose_sheet.png"""
import sys
from PIL import Image
name = sys.argv[1]
poses = ['neutral', 'AngleXp30', 'BodyAngleZm10', 'ArmLp75', 'PalmLp100', 'KneeFree']
ims = [Image.open('%s/qa/pose_%s.png' % (name, n)).convert('RGBA') for n in poses]
w, h = ims[0].size[0] // 2, ims[0].size[1] // 2
sheet = Image.new('RGB', (w * len(ims), h), (235, 235, 240))
for i, im in enumerate(ims):
    im = im.resize((w, h))
    sheet.paste(im, (i * w, 0), im)
sheet.save('%s/qa/pose_sheet.png' % name)
