#!/system/bin/sh
# Max refresh, zero animations, shorter touch timeouts.
fail=0
settings put system peak_refresh_rate 1000 || fail=1
settings put system min_refresh_rate 1000 || fail=1
settings put global window_animation_scale 0 || fail=1
settings put global transition_animation_scale 0 || fail=1
settings put global animator_duration_scale 0 || fail=1
settings put system pointer_speed 7 || fail=1
settings put secure long_press_timeout 150 || fail=1
settings put system high_touch_sensitivity_enabled 1 || fail=1
exit $fail
