densities = {
    'ldpi (120dpi)': 0.75,
    'mdpi (160dpi)': 1.0,
    'tvdpi (213dpi)': 1.33125,
    'hdpi (240dpi)': 1.5,
    'xhdpi (320dpi)': 2.0,
    'xxhdpi_400 (400dpi)': 2.5,
    'xxhdpi_420 (420dpi)': 2.625,
    'xxhdpi (480dpi)': 3.0,
    'xxxhdpi_560 (560dpi)': 3.5,
    'xxxhdpi (640dpi)': 4.0
}

nav_modes = {
    'Gesture (0dp)': 0,
    'Gesture (16dp)': 16,
    'Gesture (20dp)': 20,
    'Gesture (24dp)': 24,
    '2-button / 3-button (48dp)': 48,
    'Tablet Taskbar (56dp)': 56,
    'Large Taskbar (64dp)': 64
}

print(f"{'Density':<20} | {'Nav Mode':<25} | {'Dock Top px':<12} | {'FAB Btm px':<12} | {'Gap px':<8} | {'Gap dp':<8} | {'Status':<10}")
print("-" * 105)

collisions = 0
results = []
for d_name, density in densities.items():
    # Android getDimensionPixelSize for fab_margin_bottom (96dp)
    fab_margin_px = int(96.0 * density + 0.5)
    # Kotlin UIHelper.toPx: (14 * density).toInt() and (62 * density).toInt()
    dock_m14_px = int(14.0 * density)
    dock_h62_px = int(62.0 * density)
    dock_extent_from_navbar = dock_m14_px + dock_h62_px

    for mode_name, nav_dp in nav_modes.items():
        # System nav inset
        nav_px = int(nav_dp * density + 0.5)
        dock_top_px = nav_px + dock_extent_from_navbar
        fab_bottom_px = nav_px + fab_margin_px
        clearance_px = fab_bottom_px - dock_top_px
        clearance_dp = clearance_px / density
        collides = clearance_px <= 0
        if collides:
            collisions += 1
        status = "COLLISION" if collides else "CLEAN"
        results.append((d_name, mode_name, dock_top_px, fab_bottom_px, clearance_px, clearance_dp, status))
        print(f"{d_name:<20} | {mode_name:<25} | {dock_top_px:<12} | {fab_bottom_px:<12} | {clearance_px:<8} | {clearance_dp:<8.2f} | {status:<10}")

print("-" * 105)
print(f"Total combinations tested: {len(results)}")
print(f"Total collisions detected: {collisions}")
min_gap_px = min(r[4] for r in results)
max_gap_px = max(r[4] for r in results)
min_gap_dp = min(r[5] for r in results)
max_gap_dp = max(r[5] for r in results)
print(f"Clearance Range: {min_gap_px}px to {max_gap_px}px ({min_gap_dp:.2f}dp to {max_gap_dp:.2f}dp)")
