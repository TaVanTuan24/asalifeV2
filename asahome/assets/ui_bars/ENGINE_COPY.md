Integrated copy of /workspace/asa-iso/ui_bars (approved 2026-11-27 20:09 UTC+7).
One change from the source: the guest gauge tray's right edge had partial alpha that the 9-slice
stretched into a bright 8-18 px streak; in THIS copy those pixels are alpha 255:
  ui_guest_gauge_9s_1x.png (30,13)            231 -> 255   md5 a76b0d29b28580eab8b922e5b932c44b
  ui_guest_gauge_9s_2x.png (62,26) (62,27) (62,28)  -> 255   md5 b0eda2400fa55be80b20c4e81a449ef8
The source files are untouched. Replace both with the art revision when it lands.
Scale rule (engine): 2x when cpd * scale (ScreenLayout.dp(1)) > 1.5, else 1x.
