"""Evaluate motion3.json curves (linear / bezier / stepped / inverse-stepped) at arbitrary times."""
import json


def _bezier(p0, p1, p2, p3, t):
    # Cubism default (unrestricted) bezier: solve x(t)=time by bisection on the curve parameter.
    lo, hi = 0.0, 1.0
    for _ in range(40):
        mid = (lo + hi) / 2
        x = (1 - mid) ** 3 * p0[0] + 3 * (1 - mid) ** 2 * mid * p1[0] + 3 * (1 - mid) * mid ** 2 * p2[0] + mid ** 3 * p3[0]
        if x < t:
            lo = mid
        else:
            hi = mid
    u = (lo + hi) / 2
    return (1 - u) ** 3 * p0[1] + 3 * (1 - u) ** 2 * u * p1[1] + 3 * (1 - u) * u ** 2 * p2[1] + u ** 3 * p3[1]


def parse_segments(seg):
    """Returns list of (kind, points) with points as (t, v) tuples, starting at seg[0:2]."""
    out = []
    last = (seg[0], seg[1])
    i = 2
    while i < len(seg):
        kind = int(seg[i])
        if kind == 0:
            p = (seg[i + 1], seg[i + 2]); out.append(("linear", [last, p])); last = p; i += 3
        elif kind == 1:
            p1 = (seg[i + 1], seg[i + 2]); p2 = (seg[i + 3], seg[i + 4]); p3 = (seg[i + 5], seg[i + 6])
            out.append(("bezier", [last, p1, p2, p3])); last = p3; i += 7
        elif kind == 2:
            p = (seg[i + 1], seg[i + 2]); out.append(("stepped", [last, p])); last = p; i += 3
        elif kind == 3:
            p = (seg[i + 1], seg[i + 2]); out.append(("inverse", [last, p])); last = p; i += 3
        else:
            raise ValueError("unknown segment type %r" % kind)
    return (seg[0], seg[1]), out


def evaluate(seg, t):
    first, parts = parse_segments(seg)
    if not parts or t <= first[0]:
        return first[1]
    for kind, pts in parts:
        a, b = pts[0], pts[-1]
        if t <= b[0]:
            if kind == "linear":
                return a[1] + (b[1] - a[1]) * (t - a[0]) / max(1e-9, b[0] - a[0])
            if kind == "bezier":
                return _bezier(*pts, t)
            if kind == "stepped":
                return a[1]
            return b[1]
    return parts[-1][1][-1][1]


def load(path):
    with open(path, encoding="utf-8") as f:
        return json.load(f)


def curves(motion):
    return {c["Id"]: c["Segments"] for c in motion["Curves"]}
