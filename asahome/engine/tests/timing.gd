## Round L tech P2 3: timing checks gate on the average / p95 over repeats (never on one sample)
## with a hard ceiling; the worst sample is printed, not failed on (a busy box can stall any one).
extends RefCounted

const HARD_CEILING_MS := 20.0

## samples (ms) -> {avg, p95, worst, n}
static func stats(samples: Array) -> Dictionary:
	var s := samples.duplicate()
	s.sort()
	var n := s.size()
	if n == 0:
		return {"avg": 0.0, "p95": 0.0, "worst": 0.0, "n": 0}
	var total := 0.0
	for v in s:
		total += float(v)
	var i := clampi(int(ceil(0.95 * n)) - 1, 0, n - 1)
	return {"avg": total / n, "p95": float(s[i]), "worst": float(s[n - 1]), "n": n}

## avg under [avg_ms] and p95 under the hard ceiling; prints the worst.
static func ok(label: String, samples: Array, avg_ms: float, ceiling_ms := HARD_CEILING_MS) -> bool:
	var st := stats(samples)
	print("  TIMING %s: avg %.3f ms, p95 %.3f ms, worst %.3f ms over %d (gate avg < %.1f, p95 < %.1f)" % [label, st.avg, st.p95, st.worst, st.n, avg_ms, ceiling_ms])
	return st.n > 0 and st.avg < avg_ms and st.p95 < ceiling_ms
