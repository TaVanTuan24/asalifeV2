## Round L tech P2 3: timing checks gate on the average / p95 over repeats (never on one sample)
## with a hard ceiling; the worst sample is printed, not failed on (a busy box can stall any one).
extends RefCounted

const HARD_CEILING_MS := 20.0

const P95_MIN_N := 20   # round M tech P2 2: a p95 means something only over >= 20 samples

## samples (ms) -> {avg, p95, worst, n, gate, gate_kind}. [gate] is what the ceiling applies to:
## the p95 when n >= P95_MIN_N, else the second-worst sample (n >= 3; one stall is forgiven) or the
## median (n < 3).
static func stats(samples: Array) -> Dictionary:
	var s := samples.duplicate()
	s.sort()
	var n := s.size()
	if n == 0:
		return {"avg": 0.0, "p95": 0.0, "worst": 0.0, "n": 0, "gate": 0.0, "gate_kind": "none"}
	var total := 0.0
	for v in s:
		total += float(v)
	var i := clampi(int(ceil(0.95 * n)) - 1, 0, n - 1)
	var med := float(s[n / 2]) if n % 2 == 1 else (float(s[n / 2 - 1]) + float(s[n / 2])) * 0.5
	var gate := float(s[i])
	var kind := "p95"
	if n < P95_MIN_N:
		if n >= 3:
			gate = float(s[n - 2])
			kind = "second-worst"
		else:
			gate = med
			kind = "median"
	return {"avg": total / n, "p95": float(s[i]), "worst": float(s[n - 1]), "n": n, "median": med, "gate": gate, "gate_kind": kind}

## avg under [avg_ms] and the gate sample (p95 / second-worst / median) under the hard ceiling;
## prints the worst.
static func ok(label: String, samples: Array, avg_ms: float, ceiling_ms := HARD_CEILING_MS) -> bool:
	var st := stats(samples)
	print("  TIMING %s: avg %.3f ms, %s %.3f ms, worst %.3f ms over %d (gate avg < %.2f, %s < %.1f)" % [label, st.avg, st.gate_kind, st.gate, st.worst, st.n, avg_ms, st.gate_kind, ceiling_ms])
	return st.n > 0 and st.avg < avg_ms and st.gate < ceiling_ms

## Times [fn] [n] times (ms each).
static func sample(fn: Callable, n: int) -> Array:
	var out: Array = []
	for i in n:
		var a := Time.get_ticks_usec()
		fn.call()
		out.append((Time.get_ticks_usec() - a) / 1000.0)
	return out

## Review round N tech P2 4: the median under [med_ms] (one stall cannot move it) and the gate sample
## under the ceiling; for short, stall-prone checks (the villa plan()).
static func ok_median(label: String, samples: Array, med_ms: float, ceiling_ms := HARD_CEILING_MS) -> bool:
	var st := stats(samples)
	print("  TIMING %s: median %.3f ms, avg %.3f ms, %s %.3f ms, worst %.3f ms over %d (gate median < %.2f, %s < %.1f)" % [label, st.median, st.avg, st.gate_kind, st.gate, st.worst, st.n, med_ms, st.gate_kind, ceiling_ms])
	return st.n >= P95_MIN_N and st.median < med_ms and st.gate < ceiling_ms
