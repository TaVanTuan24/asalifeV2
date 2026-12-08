"""Similarity transform src -> v10 neutral render, from ORB matches in a region (default: face).

  python align.py SRC.png OUT.npy [x0 y0 x1 y1]
"""
import sys, numpy as np, cv2
from PIL import Image
def load(p):
    im = Image.open(p).convert('RGBA'); bg = Image.new('RGBA', im.size, (255, 255, 255, 255)); bg.alpha_composite(im)
    return cv2.cvtColor(np.array(bg.convert('RGB')), cv2.COLOR_RGB2GRAY)
src, out = sys.argv[1], sys.argv[2]
box = tuple(map(int, sys.argv[3:7])) if len(sys.argv) > 3 else (360, 90, 510, 190)
a = load(src); b = load('../../asa_hair_v10/qa/v10/editor_renders/v10_neutral.png')
m = np.zeros_like(a); m[box[1]:box[3], box[0]:box[2]] = 255
orb = cv2.ORB_create(4000)
ka, da = orb.detectAndCompute(a, m); kb, db = orb.detectAndCompute(b, m)
ms = sorted(cv2.BFMatcher(cv2.NORM_HAMMING, crossCheck=True).match(da, db), key=lambda x: x.distance)[:300]
pa = np.float32([ka[x.queryIdx].pt for x in ms]); pb = np.float32([kb[x.trainIdx].pt for x in ms])
M, inl = cv2.estimateAffinePartial2D(pa, pb, method=cv2.RANSAC, ransacReprojThreshold=2.0)
print('inliers', int(inl.sum()), 'of', len(ms), 'scale %.4f rot %.3f tx %.2f ty %.2f' % (np.hypot(M[0, 0], M[1, 0]), np.degrees(np.arctan2(M[1, 0], M[0, 0])), M[0, 2], M[1, 2]))
np.save(out, M)
