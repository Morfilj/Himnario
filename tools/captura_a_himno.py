#!/usr/bin/env python3
"""Convierte capturas de pantalla de himnos (con acordes) en un archivo JSON
listo para importar en la app Himnario.

Uso:
    python tools/captura_a_himno.py captura.png
    python tools/captura_a_himno.py ./carpeta_capturas --out himnos_importar.json
"""

import argparse
import json
import mimetypes
import os
import re
import sys
import time
from pathlib import Path

from google import genai
from google.genai import types

SCRIPT_DIR = Path(__file__).resolve().parent
SUPPORTED_EXTENSIONS = {".png", ".jpg", ".jpeg", ".webp"}
DEFAULT_MODEL = "gemini-3.5-flash-lite"
DEFAULT_OUTPUT = SCRIPT_DIR / "himnos_importar.json"
MAX_RETRIES = 3
RETRY_BASE_SECONDS = 3

SINGLE_CHORD_PATTERN = re.compile(
    r"^[A-G][#b]?(?:maj|min|m|dim|aug|sus|add)?\d*(?:[#b]\d+)*(?:/[A-G][#b]?)?$"
)
CHORD_MATCH_REGEX = re.compile(r"\S+")

PROMPT = """Transcribe esta captura de pantalla de un himno o canción cristiana con acordes.

NO pongas corchetes [ ]. Solo copia el texto TAL COMO SE VE en la imagen, con cada línea de acordes ARRIBA de su línea de letra usando espacios para mantener la alineación vertical exacta.

Devuelve ÚNICAMENTE un objeto JSON válido con estas claves exactas:
- "numero": número entero del himno si aparece en la imagen; si no aparece, usa 0.
- "titulo": título completo tal como aparece (incluyendo notas entre paréntesis como "(Solemne)"), sin el número inicial.
- "tono": tonalidad principal en cifrado americano (ej: "G", "C", "Am", "Eb", "F#m"). Si ves cifrado latino (Do, Re, Mi, Fa, Sol, La, Si), conviértelo a americano (C, D, E, F, G, A, B).
- "textoPlano": el contenido completo en texto plano con saltos de línea "\\n", donde cada acorde queda en su propia línea directamente ENCIMA de la sílaba/letra que le corresponde en la línea siguiente.

Reglas estrictas:
1. Conserva la alineación vertical con espacios (cada acorde justo encima de la letra donde suena).
2. NO omitas NINGÚN acorde. Verifica línea por línea que todos los acordes de la imagen estén en `textoPlano`.
3. Conserva números de estrofa ("1 ", "2 ", "3 ", "4 "), etiquetas ("Coro", "Puente", etc.), tildes y líneas en blanco entre estrofas.
4. Convierte TODOS los acordes a cifrado americano (C, D, E, F, G, A, B, con m, 7, maj7, sus4, # o b si aplica).
5. No inventes acordes ni agregues texto fuera del JSON."""


def is_chord_line(line: str) -> bool:
    tokens = line.strip().split()
    if not tokens:
        return False
    return all(SINGLE_CHORD_PATTERN.match(tok) for tok in tokens)


def merge_chord_and_lyric_line(chord_line: str, lyric_line: str) -> str:
    matches = list(CHORD_MATCH_REGEX.finditer(chord_line))
    if not matches:
        return lyric_line

    chars = list(lyric_line)
    max_pos = matches[-1].start()
    if len(chars) < max_pos:
        chars.extend([" "] * (max_pos - len(chars)))

    # Insertar de derecha a izquierda para no desplazar posiciones previas
    for match in reversed(matches):
        pos = min(max(match.start(), 0), len(chars))
        chars.insert(pos, f"[{match.group(0)}]")

    return "".join(chars).rstrip()


def convert_chord_over_lyric_to_chordpro(text: str) -> str:
    lines = text.splitlines()
    output: list[str] = []
    i = 0

    while i < len(lines):
        current = lines[i]
        nxt = lines[i + 1] if i + 1 < len(lines) else None

        if is_chord_line(current) and nxt is not None and nxt.strip() and not is_chord_line(nxt):
            output.append(merge_chord_and_lyric_line(current, nxt))
            i += 2
        else:
            output.append(current)
            i += 1

    return "\n".join(output)


def cargar_json_existente(output_path: Path) -> list[dict]:
    if not output_path.exists():
        return []
    try:
        contenido = output_path.read_text(encoding="utf-8").strip()
        if not contenido:
            return []
        data = json.loads(contenido)
        return data if isinstance(data, list) else [data]
    except Exception as e:
        print(f"Aviso: no se pudo leer {output_path} ({e}). Se creará una lista nueva.")
        return []


def obtener_imagenes(entrada: Path) -> list[Path]:
    if entrada.is_file():
        if entrada.suffix.lower() not in SUPPORTED_EXTENSIONS:
            raise ValueError(
                f"Formato no soportado: {entrada.suffix}. Usa PNG, JPG, JPEG o WEBP."
            )
        return [entrada]
    if entrada.is_dir():
        imagenes = sorted(
            p for p in entrada.iterdir()
            if p.is_file() and p.suffix.lower() in SUPPORTED_EXTENSIONS
        )
        return imagenes
    raise FileNotFoundError(f"No existe la ruta: {entrada}")


def _es_error_temporal(error: Exception) -> bool:
    texto = str(error).lower()
    return any(
        clave in texto
        for clave in ("503", "429", "unavailable", "resource_exhausted", "high demand", "overloaded")
    )


def convertir_imagen(client: genai.Client, img_path: Path, model: str) -> dict:
    mime_type, _ = mimetypes.guess_type(img_path.name)
    if not mime_type:
        mime_type = "image/png"

    image_bytes = img_path.read_bytes()

    response = None
    for intento in range(1, MAX_RETRIES + 2):
        try:
            response = client.models.generate_content(
                model=model,
                contents=[
                    types.Part.from_bytes(data=image_bytes, mime_type=mime_type),
                    PROMPT,
                ],
                config=types.GenerateContentConfig(
                    response_mime_type="application/json",
                    temperature=0.1,
                ),
            )
            break
        except Exception as e:
            if intento <= MAX_RETRIES and _es_error_temporal(e):
                espera = RETRY_BASE_SECONDS * (2 ** (intento - 1))
                print(f"  Servidor ocupado, reintentando en {espera}s (intento {intento}/{MAX_RETRIES})...")
                time.sleep(espera)
            else:
                raise

    raw_text = (response.text or "").strip()
    if not raw_text:
        raise ValueError("Gemini devolvió una respuesta vacía.")

    data = json.loads(raw_text)
    if isinstance(data, list):
        data = data[0] if data else {}

    titulo = str(data.get("titulo", "")).strip() or img_path.stem.upper()
    tono = str(data.get("tono", "")).strip()
    texto_plano = str(data.get("textoPlano", "")).strip()
    if texto_plano:
        letra = convert_chord_over_lyric_to_chordpro(texto_plano).strip()
    else:
        letra = str(data.get("letraConAcordes", "")).strip()
    try:
        numero = int(data.get("numero", 0) or 0)
    except (ValueError, TypeError):
        numero = 0

    if not letra:
        raise ValueError("No se detectó letra en la imagen.")

    return {
        "numero": numero,
        "titulo": titulo,
        "tono": tono,
        "letraConAcordes": letra,
    }


def main() -> int:
    parser = argparse.ArgumentParser(
        description="Convierte capturas de himnos con acordes a JSON para la app Himnario."
    )
    parser.add_argument(
        "entrada",
        nargs="?",
        help="Ruta a una imagen (PNG/JPG/WEBP) o a una carpeta con varias capturas.",
    )
    parser.add_argument(
        "--out",
        default=DEFAULT_OUTPUT,
        help=f"Archivo JSON de salida (por defecto: {DEFAULT_OUTPUT}).",
    )
    parser.add_argument(
        "--model",
        default=DEFAULT_MODEL,
        help=f"Modelo de Gemini a usar (por defecto: {DEFAULT_MODEL}).",
    )
    args = parser.parse_args()

    api_key = os.environ.get("GEMINI_API_KEY", "").strip()
    if not api_key:
        print("Error: falta la variable de entorno GEMINI_API_KEY.")
        print("En Windows (CMD):")
        print('  setx GEMINI_API_KEY "tu_api_key_aqui"')
        print("En Windows (PowerShell):")
        print('  $env:GEMINI_API_KEY="tu_api_key_aqui"')
        print("Consigue tu clave gratis en: https://aistudio.google.com/apikey")
        return 1

    entrada_str = (args.entrada or "").strip()
    if not entrada_str:
        entrada_str = input(
            "Arrastra aquí la captura o carpeta con imágenes y pulsa Enter: "
        ).strip().strip('"').strip("'")

    if not entrada_str:
        print("Error: no se indicó ninguna ruta.")
        return 1

    try:
        imagenes = obtener_imagenes(Path(entrada_str))
    except Exception as e:
        print(f"Error: {e}")
        return 1

    if not imagenes:
        print(f"No se encontraron imágenes ({', '.join(sorted(SUPPORTED_EXTENSIONS))}) en {entrada_str}")
        return 1

    output_path = Path(args.out)
    himnos = cargar_json_existente(output_path)
    siguiente_numero = max((int(h.get("numero", 0) or 0) for h in himnos), default=0) + 1

    client = genai.Client(api_key=api_key)
    agregados = 0

    for img_path in imagenes:
        print(f"Procesando: {img_path.name} ...")
        try:
            himno = convertir_imagen(client, img_path, args.model)
            if himno["numero"] <= 0:
                himno["numero"] = siguiente_numero
                siguiente_numero += 1
            else:
                siguiente_numero = max(siguiente_numero, himno["numero"] + 1)

            himnos.append(himno)
            agregados += 1
            print(f"  OK -> #{himno['numero']} {himno['titulo']} (Tono: {himno['tono'] or 'N/A'})")
        except Exception as e:
            print(f"  Error al procesar {img_path.name}: {e}")

    if agregados > 0:
        output_path.parent.mkdir(parents=True, exist_ok=True)
        output_path.write_text(
            json.dumps(himnos, ensure_ascii=False, indent=2),
            encoding="utf-8",
        )
        print(f"\nListo: se agregaron {agregados} himno(s) en {output_path} (total: {len(himnos)}).")
    else:
        print("\nNo se agregó ningún himno.")
        return 1

    return 0


if __name__ == "__main__":
    sys.exit(main())
