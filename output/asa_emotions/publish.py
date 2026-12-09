"""All-or-nothing replacement of live asset files, shared by the install and rebuild scripts."""
import os
import shutil


def _remove(paths):
    """Best-effort removal; returns the paths that could not be removed."""
    stuck = []
    for path in paths:
        try:
            if os.path.exists(path):
                os.remove(path)
        except OSError:
            stuck.append(path)
    return stuck


def publish(files):
    """files: {path: bytes}.

    Refuses to start while a .new or .old file from an earlier run is still there (it may be the only copy of
    the old bytes). Before touching anything, writes each new file to <path>.new and copies each live file to
    <path>.old. Then swaps the new files in with os.replace. If a swap fails, every file already swapped is put
    back with os.replace from its .old copy; restores continue past a failure, and every backup that could not
    be restored is kept and named in the error, so the old bytes are never lost. Only files this call created
    are cleaned up.
    """
    # Each destination and its .new/.old siblings must be distinct paths (aliases and case folded, as on Windows),
    # or one file's staging could overwrite another's backup.
    seen = {}
    for p in files:
        for name in (p, p + ".new", p + ".old"):
            # On Windows abspath drops the trailing dots and spaces the file system ignores; elsewhere it would
            # collapse ".." before realpath resolves a symlink in front of it, so it is Windows-only.
            key = os.path.normcase(os.path.realpath(os.path.abspath(name) if os.name == "nt" else name))
            if key in seen:
                raise ValueError("publish paths collide: %s and %s" % (seen[key], name))
            seen[key] = name
    leftovers = [p + side for p in files for side in (".new", ".old") if os.path.exists(p + side)]
    if leftovers:
        raise RuntimeError("leftovers from an earlier publish, check and remove them first: " + ", ".join(leftovers))
    created, staged = [], []  # staged: (path, new copy, old copy or None)
    try:
        for path, data in files.items():
            created.append(path + ".new")
            with open(path + ".new", "wb") as f:
                f.write(data)
            old = None
            if os.path.exists(path):
                created.append(path + ".old")
                shutil.copyfile(path, path + ".old")
                old = path + ".old"
            staged.append((path, path + ".new", old))
    except BaseException:
        _remove(created)
        raise
    try:
        for path, new, old in staged:
            os.replace(new, path)
    except BaseException as error:
        # Derived from the files, not from a list appended after each rename: an interrupt landing between a
        # completed os.replace and the append would otherwise leave that file swapped and delete its backup.
        swapped = [(path, old) for path, new, old in staged if not os.path.exists(new)]
        lost = []
        for path, old in swapped:
            try:
                if old is None:
                    os.remove(path)
                else:
                    os.replace(old, path)
            except OSError:
                lost.append(old or path)
        done = {path for path, _ in swapped}
        stuck = _remove(side for path, new, old in staged if path not in done for side in (new, old) if side)
        if lost:
            raise RuntimeError("publish failed and could not restore %s; the old bytes are kept there%s"
                               % (", ".join(lost), "; also left behind: " + ", ".join(stuck) if stuck else "")) from error
        raise
    stuck = _remove(old for _, _, old in staged if old)
    if stuck:
        print("published; could not remove backups " + ", ".join(stuck))


if __name__ == "__main__":  # self-check of both rollback paths
    import tempfile
    from unittest import mock

    def fresh():
        d = tempfile.mkdtemp()
        paths = [os.path.join(d, n) for n in ("a", "b", "c")]
        for p in paths:
            open(p, "wb").write(b"old")
        return d, paths

    real = os.replace
    # A later swap fails: the earlier ones are restored and no side files remain.
    d, (a, b, c) = fresh()
    with mock.patch("os.replace", side_effect=lambda s, t: (_ for _ in ()).throw(OSError()) if t == c and s.endswith(".new") else real(s, t)):
        try:
            publish({a: b"new", b: b"new", c: b"new"})
        except OSError:
            pass
    assert [open(p, "rb").read() for p in (a, b, c)] == [b"old"] * 3
    assert sorted(os.listdir(d)) == ["a", "b", "c"], os.listdir(d)
    # A restore fails too: the other restore still runs, and the unrestored backup is kept and reported.
    d, (a, b, c) = fresh()
    def flaky(s, t):
        if (t == c and s.endswith(".new")) or (t == a and s.endswith(".old")):
            raise OSError()
        return real(s, t)
    with mock.patch("os.replace", side_effect=flaky):
        try:
            publish({a: b"new", b: b"new", c: b"new"})
            raise AssertionError("expected a failure")
        except RuntimeError as error:
            assert a + ".old" in str(error)
    assert open(b, "rb").read() == b"old" and open(c, "rb").read() == b"old"
    assert open(a + ".old", "rb").read() == b"old"
    # An interrupt right after a rename completes: that file is rolled back too, and its backup is not deleted.
    d2, (x, y, z) = fresh()
    def late(s, t):
        real(s, t)
        if t == y and s.endswith(".new"):
            raise KeyboardInterrupt()
    with mock.patch("os.replace", side_effect=late):
        try:
            publish({x: b"new", y: b"new", z: b"new"})
        except KeyboardInterrupt:
            pass
    assert [open(p, "rb").read() for p in (x, y, z)] == [b"old"] * 3
    assert sorted(os.listdir(d2)) == ["a", "b", "c"], os.listdir(d2)
    # A destination that is another destination's backup is refused before anything is written; on Windows also
    # when it differs only in case or by a trailing dot.
    d3, (x, y, z) = fresh()
    aliases = [x + ".old"] + ([x.upper() + ".OLD", x + ".old.", x + ".old "] if os.name == "nt" else [])
    for alias in aliases:
        try:
            publish({x: b"new", alias: b"preview"})
            raise AssertionError("expected a collision for " + alias)
        except ValueError as error:
            assert "collide" in str(error)
    assert sorted(os.listdir(d3)) == ["a", "b", "c"] and open(x, "rb").read() == b"old"
    # A rerun with the kept backup still there is refused before touching anything.
    try:
        publish({a: b"newer", b: b"newer"})
        raise AssertionError("expected a refusal")
    except RuntimeError as error:
        assert "leftovers" in str(error)
    assert open(a + ".old", "rb").read() == b"old" and open(b, "rb").read() == b"old"
    # Success: new bytes everywhere, no side files.
    d, (a, b, c) = fresh()
    publish({a: b"new", b: b"new"})
    assert open(a, "rb").read() == b"new" and sorted(os.listdir(d)) == ["a", "b", "c"]
    print("publish self-check ok")
