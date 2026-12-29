"""Снимает скриншоты для README на выдуманных данных. НУЖЕН ТЕЛЕФОН, подключённый по adb (USB или Wi-Fi).

    python shoot.py [--serial <устройство>] [--out <папка для скриншотов>]

Собирает демо-версию (app/src/demo, пакет com.diemonic.discat.demo) и ставит её рядом с настоящим Discat: другой пакет, свои
данные, без разрешений и без значка в лаунчере. Она сама проходит по экранам и сохраняет снимки своего окна в своей
папке; скрипт забирает их и удаляет демо-версию вместе с её данными, даже если съёмка сорвалась или её прервали.
Установленный Discat, файлы и настройки телефона не затрагиваются.
"""
import argparse
import os
import re
import shutil
import subprocess
import sys
import time
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
PACKAGE = "com.diemonic.discat.demo"  # единственный пакет, который скрипт ставит и удаляет
SHOTS = [f"SK{i}" for i in range(1, 7)]
PNG = b"\x89PNG\r\n\x1a\n"


def find_adb():
    sdks = [os.environ.get("ANDROID_HOME"), os.environ.get("ANDROID_SDK_ROOT")]
    properties = ROOT / "local.properties"
    if properties.exists():
        found = re.search(r"^sdk\.dir=(.+)$", properties.read_text(encoding="utf-8"), re.M)
        if found:
            sdks.insert(0, re.sub(r"\\(.)", r"\1", found[1].strip()))
    for sdk in filter(None, sdks):
        for name in ("adb.exe", "adb"):
            if (Path(sdk) / "platform-tools" / name).exists():
                return str(Path(sdk) / "platform-tools" / name)
    return shutil.which("adb") or sys.exit("adb not found: install the Android SDK platform-tools")


def pick_device(adb, serial):
    lines = subprocess.run([adb, "devices"], capture_output=True, text=True, check=True).stdout.splitlines()[1:]
    devices = [line.split("\t") for line in lines if "\t" in line]
    ready = [name for name, state in devices if state == "device"]
    if serial:
        return serial if serial in ready else sys.exit(f"{serial} is not connected over adb")
    if not ready:
        waiting = ", ".join(f"{name} ({state})" for name, state in devices)
        sys.exit("A phone connected over adb is required. Turn on USB or wireless debugging and check \"adb devices\"."
                 + (f" Not ready: {waiting}" if waiting else ""))
    if len(ready) > 1:
        sys.exit(f"Several devices are connected, pick one with --serial: {', '.join(ready)}")
    return ready[0]


def build():
    gradlew = ROOT / ("gradlew.bat" if os.name == "nt" else "gradlew")
    subprocess.run([str(gradlew), "-q", "assembleDemo"], cwd=ROOT, check=True)
    folder = ROOT / "app/build/outputs/apk/demo"
    return max(folder.glob("*.apk"), key=lambda f: f.stat().st_mtime)


def main():
    a = argparse.ArgumentParser()
    a.add_argument("--serial")
    a.add_argument("--out", type=Path, default=ROOT / "screenshots")
    a = a.parse_args()
    adb = find_adb()
    base = [adb, "-s", pick_device(adb, a.serial)]

    def run(*args, check=True):
        r = subprocess.run([*base, *args], capture_output=True, timeout=180)
        if check and r.returncode:
            raise RuntimeError(f"adb {' '.join(args)}: {(r.stderr or r.stdout).decode(errors='replace').strip()}")
        return r.stdout

    def own_file(name):
        return run("exec-out", "run-as", PACKAGE, "cat", f"files/shots/{name}", check=False)

    apk = build()
    images = {}
    try:
        # --user 0: только основной профиль, а не рабочий и не защищённая папка.
        run("install", "-r", "-t", "--user", "0", str(apk))
        run("shell", "am", "start", "--user", "0", "-n", f"{PACKAGE}/com.lokal.discat.demo.DemoActivity")
        stop = time.time() + 60
        while True:
            names = run("exec-out", "run-as", PACKAGE, "ls", "files/shots", check=False).decode(errors="replace").split()
            if "done" in names:
                break
            if "error" in names:
                raise RuntimeError(own_file("error").decode(errors="replace"))
            if time.time() > stop:
                raise RuntimeError("the demo app did not finish in a minute; is the phone's screen on?")
            time.sleep(.5)
        for name in SHOTS:
            images[name] = own_file(f"{name}.png")
            if not images[name].startswith(PNG):
                raise RuntimeError(f"{name}.png was not received")
    finally:
        run("uninstall", PACKAGE, check=False)
        left = run("shell", "pm", "list", "packages", "--user", "0", PACKAGE, check=False).decode(errors="replace")
        if f"package:{PACKAGE}" in left.split():
            print(f"WARNING: the demo app is still on the phone, remove it: adb uninstall {PACKAGE}", file=sys.stderr)

    # Старые скриншоты заменяются, только когда получены все новые.
    a.out.mkdir(parents=True, exist_ok=True)
    for name, data in images.items():
        (a.out / f"{name}.png").write_bytes(data)
    print(f"Saved {len(images)} screenshots to {a.out}. The demo app is removed from the phone.")


if __name__ == "__main__":
    try:
        main()
    except (RuntimeError, subprocess.SubprocessError) as e:
        sys.exit(str(e))
