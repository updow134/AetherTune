#!/system/bin/sh
# Restore a conservative display and touch profile.
fail=0
settings put system peak_refresh_rate 120 || fail=1
settings put system min_refresh_rate 60 || fail=1
settings put global window_animation_scale 1 || fail=1
settings put global transition_animation_scale 1 || fail=1
settings put global animator_duration_scale 1 || fail=1
settings put system pointer_speed 0 || fail=1
settings put secure long_press_timeout 400 || fail=1
settings put system high_touch_sensitivity_enabled 0 || fail=1
settings put global zen_mode 0 || fail=1
exit $fail
