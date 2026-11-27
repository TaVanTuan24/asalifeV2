## Round H TECH 3 (tool): how far ETC2 / ASTC VRAM compression moves the furniture atlases.
## godot --headless --path asahome/engine --script res://tests/tool_vram_diff.gd [-- --out=DIR]
extends SceneTree

func _initialize() -> void:
	var out := ""
	for a in OS.get_cmdline_user_args():
		if a.begins_with("--out="):
			out = a.substr(6)
	var rows: Array = []
	for f in DirAccess.get_files_at("res://assets/atlases/"):
		if not f.ends_with(".webp") or not f.contains("furniture"):
			continue
		var src := Image.load_from_file(ProjectSettings.globalize_path("res://assets/atlases/" + f))
		src.convert(Image.FORMAT_RGBA8)
		for mode in [["etc2", Image.COMPRESS_ETC2], ["astc", Image.COMPRESS_ASTC]]:
			var c: Image = src.duplicate()
			var err := c.compress(mode[1], Image.COMPRESS_SOURCE_SRGB, Image.ASTC_FORMAT_4x4)
			if err != OK:
				rows.append("%s %s: compress failed (%d)" % [f, mode[0], err])
				continue
			var bytes := c.get_data().size()
			c.decompress()
			c.convert(Image.FORMAT_RGBA8)
			var se := 0.0
			var n := 0
			var maxd := 0.0
			var bad := 0
			for y in range(0, src.get_height()):
				for x in range(0, src.get_width()):
					var a: Color = src.get_pixel(x, y)
					if a.a < 0.05:
						continue
					var b: Color = c.get_pixel(x, y)
					var d := maxf(maxf(absf(a.r - b.r), absf(a.g - b.g)), maxf(absf(a.b - b.b), absf(a.a - b.a)))
					se += (a.r - b.r) * (a.r - b.r) + (a.g - b.g) * (a.g - b.g) + (a.b - b.b) * (a.b - b.b)
					n += 3
					maxd = maxf(maxd, d)
					if d > 12.0 / 255.0:
						bad += 1
			var psnr := 99.0 if se == 0.0 else 10.0 * log(1.0 / (se / n)) / log(10.0)
			rows.append("%s %s: %d KB (RGBA8 %d KB), PSNR %.1f dB, max %.0f/255, %.2f%% px > 12/255" % [f, mode[0], bytes / 1024, src.get_width() * src.get_height() * 4 / 1024, psnr, maxd * 255.0, 100.0 * bad / maxf(1.0, n / 3.0)])
			if out != "":
				c.save_png(out.path_join(f.get_basename() + "_" + mode[0] + ".png"))
	for r in rows:
		print(r)
	quit(0)
