"""Arma los íconos de la app a partir de los PNG que genera com.acme.sica.tools.IconoApp (target/icono).

Uso (desde la raíz del repo, tras ejecutar IconoApp):  python scripts/iconos.py
Salida: packaging/sica.ico (Windows), packaging/sica.icns (macOS) y src/main/resources/images/sica-icon.png
(ventana e instalador Linux).
"""
from pathlib import Path
from PIL import Image

src = Path("target/icono")
png = {t: Image.open(src / f"sica-{t}.png").convert("RGBA") for t in (16, 24, 32, 48, 64, 128, 256, 512, 1024)}

# .ico: cada tamaño dibujado a su resolución (no reescalado), para que se vea nítido en la barra de tareas
png[256].save("packaging/sica.ico", format="ICO", sizes=[(t, t) for t in (16, 24, 32, 48, 64, 128, 256)],
              append_images=[png[t] for t in (16, 24, 32, 48, 64, 128)])
png[1024].save("packaging/sica.icns", format="ICNS")
png[256].save("src/main/resources/images/sica-icon.png")
print("ok: packaging/sica.ico, packaging/sica.icns, images/sica-icon.png")
