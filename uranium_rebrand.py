#!/usr/bin/env python3
"""Turn a Zalith Launcher (1.x) checkout into Uranium Launcher. Usage: uranium_rebrand.py <checkout>"""
import re
import shutil
import sys
from pathlib import Path

import uranium_screens

APPLICATION_ID = "io.github.uraniummc.launcher"
APP_NAME = "Uranium Launcher"

# 108x108 adaptive-icon grid; everything stays inside the central safe circle.
HEXAGON = [(54, 22), (82, 38), (82, 70), (54, 86), (26, 70), (26, 38)]
LETTER_U = [(43, 39), (43, 63), (49, 69), (59, 69), (65, 63), (65, 39)]
CRIMSON, WHITE, DARK_RED = (220, 20, 60, 255), (255, 255, 255, 255), (22, 3, 10, 255)

MODULE = "ZalithLauncher/"
RES = MODULE + "src/main/res/"
JAVA = MODULE + "src/main/java/"

# Crimson themes.
LIGHT = {
    "background_app": "#FBEEF0",
    "background_app_error": "#F2DADA",
    "background_overlay": "#F3D9DE",
    "background_status_bar": "#A50E2D",
    "background_menu_top": "#FFF6F7",
    "background_menu_top_error": "#E8D2D2",
    "background_menu_element": "#A8606C",
    "button_background": "#F4DCE0",
    "button_background_selected": "#E9B9C1",
    "dialog_background": "#FFF6F7",
    "menu_bar": "#F1D5DA",
    "menu_bar_text": "#2A0712",
    "menu_progress": "#B80F34",
    "background_item_selected": "#D8EBC0C8",
    "background_item_disabled": "#D9DCDCDC",
    "background_sponsor_intermediate": "#CCEBD0D5",
    "background_sponsor_advanced": "#CCE3BCC3",
    "edit_box_fill": "#F6E2E5",
    "edit_box_fill_selected": "#EDC9CF",
    "settings_category": "#8A0C28",
}
DARK = {
    "background_app": "#16030A",
    "background_app_error": "#2A1D1D",
    "background_overlay": "#4A1022",
    "background_status_bar": "#2A0712",
    "background_menu_top": "#B32A0712",
    "background_menu_element": "#C9707F",
    "button_background": "#B34A0E1F",
    "button_background_selected": "#B80F34",
    "dialog_background": "#2A0712",
    "menu_bar": "#7A1028",
    "menu_bar_text": "#FFFFFF",
    "menu_overlay": "#802A0712",
    "menu_progress": "#FF4D6D",
    "background_item": "#73661428",
    "background_item_selected": "#D87A1830",
    "background_item_disabled": "#D83A2A2A",
    "background_sponsor_intermediate": "#805A1426",
    "background_sponsor_advanced": "#807A1830",
    "edit_box_fill": "#99500F21",
    "edit_box_fill_selected": "#5C1226",
    "settings_category": "#FF8FA0",
}


def sub_once(root: Path, rel: str, pattern: str, replacement: str) -> None:
    path = root / rel
    text = path.read_text(encoding="utf-8")
    new, count = re.subn(pattern, lambda _: replacement, text, flags=re.S)
    if count != 1:
        sys.exit(f"Patch failed: {rel}: expected 1 match for {pattern!r}, found {count}")
    path.write_text(new, encoding="utf-8")


def recolor(root: Path, rel: str, colors: dict) -> None:
    path = root / rel
    text = path.read_text(encoding="utf-8")
    for name, value in colors.items():
        pattern = rf'(<color name="{name}">)[^<]*(</color>)'
        if re.search(pattern, text):
            text = re.sub(pattern, lambda m: f"{m.group(1)}{value}{m.group(2)}", text)
        else:
            text = text.replace("</resources>", f'    <color name="{name}">{value}</color>\n</resources>')
    path.write_text(text, encoding="utf-8")


def draw_logo(size: int, mode: str):
    """mode: 'foreground' (transparent, 108 grid), 'square' or 'round' (legacy icon)."""
    from PIL import Image, ImageDraw
    ss = 4
    big = size * ss
    img = Image.new("RGBA", (big, big), (0, 0, 0, 0))
    draw = ImageDraw.Draw(img)
    if mode == "foreground":
        scale, offset = big / 108, 0
    else:
        scale, offset = big / 72, 18
        if mode == "round":
            draw.ellipse((0, 0, big - 1, big - 1), fill=DARK_RED)
        else:
            draw.rounded_rectangle((0, 0, big - 1, big - 1), radius=big * 12 // 72, fill=DARK_RED)

    def points(shape):
        return [((x - offset) * scale, (y - offset) * scale) for x, y in shape]

    draw.polygon(points(HEXAGON), fill=CRIMSON)
    draw.line(points(HEXAGON + HEXAGON[:2]), fill=WHITE, width=round(3 * scale), joint="curve")
    draw.line(points(LETTER_U), fill=WHITE, width=round(8 * scale), joint="curve")
    return img.resize((size, size), Image.LANCZOS)


def write_icons(root: Path) -> None:
    densities = {"mdpi": 1, "hdpi": 1.5, "xhdpi": 2, "xxhdpi": 3, "xxxhdpi": 4}
    for name, factor in densities.items():
        folder = root / RES / f"mipmap-{name}"
        draw_logo(round(108 * factor), "foreground").save(folder / "ic_launcher_foreground.png")
        draw_logo(round(48 * factor), "square").save(folder / "ic_launcher.png")
        draw_logo(round(48 * factor), "round").save(folder / "ic_launcher_round.png")
    (root / RES / "drawable/ic_launcher_background.xml").write_text(
        '<shape xmlns:android="http://schemas.android.com/apk/res/android">\n'
        '    <solid android:color="#16030A"/>\n</shape>\n', encoding="utf-8")


def add_fps_setting(root: Path) -> None:
    '''FPS limit (60 / 90 / 120) in video settings, written to options.txt at launch.'''
    sub_once(root, JAVA + "com/movtery/zalithlauncher/setting/AllSettings.kt",
             r"        // Video\n",
             '        // Video\n        @JvmStatic\n        val uraniumFps = StringSettingUnit("uraniumFps", "default")\n\n')

    row = '''<com.movtery.zalithlauncher.ui.layout.AnimRelativeLayout
                android:id="@+id/uranium_fps_layout"
                android:layout_width="match_parent"
                android:layout_height="wrap_content"
                android:background="?android:attr/selectableItemBackground"
                android:padding="@dimen/_12sdp">

                <TextView
                    android:id="@+id/uranium_fps_title"
                    android:layout_width="wrap_content"
                    android:layout_height="wrap_content"
                    android:text="FPS limit"
                    android:textColor="@color/black_or_white" />

                <TextView
                    android:id="@+id/uranium_fps_value"
                    android:layout_width="wrap_content"
                    android:layout_height="wrap_content"
                    android:layout_below="@+id/uranium_fps_title" />
            </com.movtery.zalithlauncher.ui.layout.AnimRelativeLayout>

            '''
    anchor = ('<com.movtery.zalithlauncher.ui.layout.AnimRelativeLayout\n'
              '                android:id="@+id/force_vsync_layout"')
    sub_once(root, RES + "layout/settings_fragment_video.xml", re.escape(anchor), row + anchor)

    anchor = "        val driverNames = DriverPluginManager"
    code = '''        ListSettingsWrapper(
            context,
            AllSettings.uraniumFps,
            binding.uraniumFpsLayout,
            binding.uraniumFpsTitle,
            binding.uraniumFpsValue,
            arrayOf("Game default", "60 FPS (low-end)", "90 FPS (medium)", "120 FPS (high-end)", "Unlimited"),
            arrayOf("default", "60", "90", "120", "260")
        )

'''
    sub_once(root, JAVA + "com/movtery/zalithlauncher/ui/fragment/settings/VideoSettingsFragment.kt",
             re.escape(anchor), code + anchor)

    launch = JAVA + "com/movtery/zalithlauncher/launch/LaunchGame.kt"
    anchor = "            launch(activity, account, minecraftVersion, javaRuntime, customArgs)\n"
    code = '''            val fps = AllSettings.uraniumFps.getValue()
            if (fps != "default") {
                com.movtery.zalithlauncher.feature.MCOptions.setup(activity) { minecraftVersion }
                com.movtery.zalithlauncher.feature.MCOptions.set("maxFps", fps)
                com.movtery.zalithlauncher.feature.MCOptions.set("enableVsync", "false")
                com.movtery.zalithlauncher.feature.MCOptions.save()
            }

'''
    sub_once(root, launch, re.escape(anchor), code + anchor)


def add_elyby(root: Path) -> None:
    '''List Ely.by as a login choice on a fresh install.'''
    anchor = "        Task.runTask {\n            mOtherServerList.clear()\n"
    code = '''        Task.runTask {
            if (!mOtherServerConfigFile.exists()) {
                runCatching {
                    mOtherServerConfigFile.parentFile?.mkdirs()
                    mOtherServerConfigFile.writeText(
                        \"\"\"{"info":"","server":[{"serverName":"Ely.by","baseUrl":"https://authserver.ely.by/api/authlib-injector","register":"https://account.ely.by/register"}]}\"\"\"
                    )
                }
            }
            mOtherServerList.clear()
'''
    sub_once(root, JAVA + "com/movtery/zalithlauncher/ui/fragment/AccountFragment.kt",
             re.escape(anchor), code)


def add_recorder_manifest(root: Path) -> None:
    manifest = MODULE + "src/main/AndroidManifest.xml"
    anchor = '<uses-permission android:name="android.permission.FOREGROUND_SERVICE" />'
    sub_once(root, manifest, re.escape(anchor),
             anchor + '\n    <uses-permission android:name="android.permission.FOREGROUND_SERVICE_MEDIA_PROJECTION" />'
             + '\n    <uses-permission android:name="android.permission.FOREGROUND_SERVICE_MICROPHONE" />')
    sub_once(root, manifest, r"</application>",
             '''    <activity android:name="io.github.uraniummc.recorder.RecordPermissionActivity"
            android:exported="false" android:process=":launcher" android:excludeFromRecents="true"
            android:theme="@android:style/Theme.Translucent.NoTitleBar" />
        <service android:name="io.github.uraniummc.recorder.RecorderService"
            android:exported="false" android:process=":recorder" android:foregroundServiceType="mediaProjection|microphone" />
    </application>''')


def add_effects(root: Path) -> None:
    '''Crimson glow behind every launcher screen, falling flakes in front of it.'''
    layout = RES + "layout/activity_launcher.xml"
    anchor = '<androidx.constraintlayout.widget.ConstraintLayout\n        android:id="@+id/top_layout"'
    glow = '''<View
        android:layout_width="match_parent"
        android:layout_height="match_parent"
        android:background="@drawable/uranium_glow"/>

    '''
    sub_once(root, layout, re.escape(anchor), glow + anchor)
    anchor = '<ImageView\n        android:id="@+id/hair"'
    flakes = '''<io.github.uraniummc.FlakesView
        android:layout_width="match_parent"
        android:layout_height="match_parent"
        android:elevation="12dp"
        android:outlineProvider="none"
        android:importantForAccessibility="no"/>

    '''
    sub_once(root, layout, re.escape(anchor), flakes + anchor)


def add_mod_icons(root: Path) -> None:
    path = JAVA + "com/movtery/zalithlauncher/ui/subassembly/filelist/FileRecyclerViewCreator.kt"
    plain = "ContextCompat.getDrawable(context, R.drawable.ic_java)"
    sub_once(root, path, re.escape(plain), "io.github.uraniummc.ModIcons.load(context, file) ?: " + plain)
    off = "ContextCompat.getDrawable(context, R.drawable.ic_disabled)"
    sub_once(root, path, re.escape(off),
             "io.github.uraniummc.ModIcons.load(context, file)?.apply { alpha = 90 } ?: " + off)


def add_default_servers(root: Path) -> None:
    '''Put the built-in servers in the multiplayer list before every launch.'''
    anchor = "            launch(activity, account, minecraftVersion, javaRuntime, customArgs)\n"
    code = "            io.github.uraniummc.DefaultServers.ensure(minecraftVersion.getGameDir())\n"
    sub_once(root, JAVA + "com/movtery/zalithlauncher/launch/LaunchGame.kt",
             re.escape(anchor), code + anchor)


def rebrand(root: Path) -> None:
    props = MODULE + "gradle.properties"
    sub_once(root, props, r"(?m)^launcher_name=[^\n]*$", "launcher_name=UraniumLauncher")
    sub_once(root, props, r"(?m)^launcher_app_name=[^\n]*$", f"launcher_app_name={APP_NAME}")

    gradle = MODULE + "build.gradle.kts"
    # Only the installed package id changes; the code namespace must stay as it is.
    sub_once(root, gradle, r"applicationId = nameId", f'applicationId = "{APPLICATION_ID}"')
    # Upstream's release keystore is private, so sign with the bundled debug key.
    sub_once(root, gradle, r'signingConfig = signingConfigs\.getByName\("releaseBuild"\)',
             'signingConfig = signingConfigs.getByName("customDebug")')

    # Two apps cannot share a provider authority, so Uranium needs its own or it
    # will not install next to the real Zalith Launcher.
    sub_once(root, gradle, r'val storageProviderId = "\$nameId\.storage_provider"',
             f'val storageProviderId = "{APPLICATION_ID}.storage_provider"')

    recolor(root, RES + "values/colors.xml", LIGHT)
    recolor(root, RES + "values-night/colors_night.xml", DARK)
    # Start in dark mode (the app still lets you switch to light or system).
    sub_once(root, JAVA + "com/movtery/zalithlauncher/setting/AllSettings.kt",
             r'StringSettingUnit\("launcherTheme", "system"\)',
             'StringSettingUnit("launcherTheme", "dark")')
    # The built-in updater would offer official Zalith APKs inside Uranium.
    sub_once(root, JAVA + "com/movtery/zalithlauncher/feature/update/UpdateUtils.kt",
             r"val isRelease = \(ZHTools\.isRelease\(\) \|\| ZHTools\.isPreRelease\(\)\) && !ZHTools\.isDebug\(\)",
             "val isRelease = false")
    add_fps_setting(root)
    add_elyby(root)
    add_recorder_manifest(root)
    add_effects(root)
    add_mod_icons(root)
    add_default_servers(root)
    uranium_screens.apply(root, JAVA, RES)
    # Uranium's own home screen and recorder.
    shutil.copytree(Path(__file__).resolve().parent / "uranium_overlay", root, dirs_exist_ok=True)
    write_icons(root)


if __name__ == "__main__":
    if len(sys.argv) != 2:
        sys.exit(__doc__)
    rebrand(Path(sys.argv[1]))
    print("Uranium rebrand applied.")
