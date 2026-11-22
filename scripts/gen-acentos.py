"""Genera css/acentos.css: una variante por modo (oscuro/claro) con contraste AA verificado."""
import colorsys
import sys

ACENTOS = [
    ("naranja", "Naranja", "#E95420"),
    ("rojo", "Rojo", "#DA3450"),
    ("magenta", "Magenta", "#B34CB3"),
    ("violeta", "Violeta", "#7764D8"),
    ("azul", "Azul", "#0073E5"),
    ("senal", "Azul señal", "#4F7CFF"),
    ("petroleo", "Petróleo", "#308280"),
    ("viridiana", "Viridiana", "#03875B"),
    ("oliva", "Oliva", "#4B8501"),
    ("salvia", "Salvia", "#657B69"),
    ("corteza", "Corteza", "#787859"),
    ("ambar", "Ámbar", "#F5B301"),
]
PANEL_OSCURO = "#1a1d24"   # el panel oscuro más claro de los temas (peor caso)
PANEL_CLARO = "#ffffff"
OSCURO_TEXTO = "#141414"


def rgb(h):
    h = h.lstrip('#')
    return tuple(int(h[i:i + 2], 16) / 255 for i in (0, 2, 4))


def hexa(c):
    return '#%02x%02x%02x' % tuple(round(max(0, min(1, x)) * 255) for x in c)


def lum(c):
    f = lambda x: x / 12.92 if x <= 0.03928 else ((x + 0.055) / 1.055) ** 2.4
    r, g, b = map(f, c)
    return 0.2126 * r + 0.7152 * g + 0.0722 * b


def contraste(a, b):
    la, lb = lum(a), lum(b)
    return (max(la, lb) + 0.05) / (min(la, lb) + 0.05)


def con_luz(c, l):
    h, _, s = colorsys.rgb_to_hls(*c)
    return colorsys.hls_to_rgb(h, l, s)


def luz(c):
    return colorsys.rgb_to_hls(*c)[1]


def rgba(c, a):
    return 'rgba(%d, %d, %d, %.2f)' % (round(c[0] * 255), round(c[1] * 255), round(c[2] * 255), a)


def ajustar(c, fondo, minimo, paso):
    l = luz(c)
    while contraste(c, rgb(fondo)) < minimo and 0 < l < 1:
        l += paso
        c = con_luz(c, l)
    return c


def sobre(c):
    """Texto sobre el relleno de acento: blanco o casi negro, el de mayor contraste."""
    blanco = contraste(c, (1, 1, 1))
    negro = contraste(c, rgb(OSCURO_TEXTO))
    return ("#ffffff", blanco) if blanco >= negro else (OSCURO_TEXTO, negro)


def relleno(c):
    """Relleno de botón: si ni blanco ni negro llegan a 4.5:1, se oscurece hasta lograrlo con blanco."""
    texto, k = sobre(c)
    l = luz(c)
    while k < 4.5 and l > 0.05:
        l -= 0.01
        c = con_luz(c, l)
        texto, k = sobre(c)
    return c, texto


out = ["/*",
       " * Colores de acento (como en la configuración de Ubuntu). Cada acento tiene una variante para temas",
       " * oscuros y otra para claros; el texto de acento cumple AA (4,5:1) sobre las tarjetas y el texto sobre",
       " * el botón principal también. Archivo generado: ver docs/APARIENCIA.md.",
       " *",
       " *   -color-accent-*     controles de AtlantaFX (botón principal, foco, selección)",
       " *   -sica-acento        firma: página activa, marca, indicadores",
       " *   -sica-sobre-acento  texto sobre un relleno de acento",
       " *   -sica-marca         degradado del logotipo y de la cabecera de la credencial",
       " */", ""]
for ident, nombre, base in ACENTOS:
    b = rgb(base)
    # oscuro
    fg = ajustar(con_luz(b, max(luz(b), 0.62)), PANEL_OSCURO, 4.6, 0.01)
    emph, on = relleno(con_luz(b, min(max(luz(b), 0.45), 0.55)))
    firma = ajustar(con_luz(b, max(luz(b), 0.58)), PANEL_OSCURO, 4.0, 0.01)
    out += [f"/* {nombre} */",
            f".dark.acento-{ident} {{",
            f"  -color-accent-fg: {hexa(fg)};",
            f"  -color-accent-emphasis: {hexa(emph)};",
            f"  -color-accent-muted: {rgba(b, 0.45)};",
            f"  -color-accent-subtle: {rgba(b, 0.16)};",
            f"  -sica-acento: {hexa(firma)};",
            f"  -sica-acento-suave: {rgba(firma, 0.13)};",
            f"  -sica-acento-borde: {rgba(firma, 0.38)};",
            f"  -sica-acento-tinte: {rgba(b, 0.24)};",
            f"  -sica-brillo: {rgba(b, 0.12)};",
            f"  -sica-sobre-acento: {on};",
            f"  -sica-marca: linear-gradient(to bottom right, {hexa(con_luz(emph, min(luz(emph) + 0.14, 0.85)))}, {hexa(emph)} 55%, {hexa(con_luz(emph, max(luz(emph) - 0.12, 0.08)))});",
            "}"]
    # claro
    fg = ajustar(con_luz(b, min(luz(b), 0.42)), PANEL_CLARO, 4.8, -0.01)
    emph, on = relleno(con_luz(b, min(luz(b), 0.50)))
    out += [f".light.acento-{ident} {{",
            f"  -color-accent-fg: {hexa(fg)};",
            f"  -color-accent-emphasis: {hexa(emph)};",
            f"  -color-accent-muted: {rgba(b, 0.34)};",
            f"  -color-accent-subtle: {rgba(b, 0.10)};",
            f"  -sica-acento: {hexa(fg)};",
            f"  -sica-acento-suave: {rgba(b, 0.10)};",
            f"  -sica-acento-borde: {rgba(b, 0.34)};",
            f"  -sica-acento-tinte: {rgba(b, 0.16)};",
            f"  -sica-brillo: {rgba(b, 0.06)};",
            f"  -sica-sobre-acento: {on};",
            f"  -sica-marca: linear-gradient(to bottom right, {hexa(con_luz(emph, min(luz(emph) + 0.14, 0.85)))}, {hexa(emph)} 55%, {hexa(con_luz(emph, max(luz(emph) - 0.12, 0.08)))});",
            "}", ""]
open(sys.argv[1], 'w', encoding='utf-8', newline='\n').write("\n".join(out))
print("ok", len(ACENTOS))
