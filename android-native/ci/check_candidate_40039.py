"""Smoke test: synthetic personnel record survives upgrade from 4.0037 to 4.0039."""
import re
from check_portrait_upgrade import adb, tap, find_text, install, launch, PACKAGE

NAME = "Prueba Candidata"

def personal():
    # Both versions use a workspace drawer. Avoid depending on the old
    # helper's fixed list of version codes.
    import xml.etree.ElementTree as ET
    import time
    for _ in range(8):
        adb("shell", "uiautomator", "dump", "/sdcard/las-flores-window.xml")
        nodes = list(ET.fromstring(adb("shell", "cat", "/sdcard/las-flores-window.xml")).iter("node"))
        menu = next((n for n in nodes if n.get("content-desc") == "Abrir menú de navegación"), None)
        if menu is not None:
            left, top, right, bottom = map(int, re.findall(r"\d+", menu.attrib["bounds"]))
            adb("shell", "input", "tap", str((left+right)//2), str((top+bottom)//2))
            tap("Equipo", last=True)
            tap("Personal", last=True)
            return
        time.sleep(1)
    raise RuntimeError("No se encontró el menú de navegación")

def verify_version(code):
    if not re.search(rf"\bversionCode={code}\b", adb("shell", "dumpsys", "package", PACKAGE)):
        raise RuntimeError(f"Versión instalada distinta de {code}")

def main():
    adb("shell", "wm", "size", "720x1600")
    adb("shell", "wm", "density", "320")
    install("android-native/dist/previous/las-flores-beta.apk")
    verify_version(40037)
    # Grant runtime notification permission only on the disposable emulator.
    adb("shell", "pm", "grant", PACKAGE, "android.permission.POST_NOTIFICATIONS")
    launch()
    personal()
    tap("+ Agregar trabajador")
    tap("Nombre completo")
    adb("shell", "input", "text", NAME.replace(" ", "%s"))
    adb("shell", "input", "keyevent", "4")
    tap("Guardar")
    find_text(NAME)
    print("Registro sintético guardado en 4.0037", flush=True)
    install("-r", "android-native/dist/candidates/las-flores-beta-4.0039.apk")
    verify_version(40039)
    launch()
    personal()
    find_text(NAME)
    adb("shell", "am", "force-stop", PACKAGE)
    launch()
    personal()
    find_text(NAME)
    print("PASS: registro de prueba conservado tras actualización y reinicio", flush=True)
    # Preview must install side by side and leave the Beta package installed.
    install("android-native/dist/candidates/las-flores-preview-4.0039.apk")
    verify_version(40039)
    preview = "pe.lasflores.controlinterno.preview"
    if not re.search(r"\bversionCode=40039\b", adb("shell", "dumpsys", "package", preview)):
        raise RuntimeError("Preview no instalada")
    print("PASS: Preview y Beta coexisten como paquetes separados", flush=True)

if __name__ == "__main__":
    main()
