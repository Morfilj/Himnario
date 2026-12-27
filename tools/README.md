# Convertir capturas de himnos a JSON (Gemini API)

Este script lee **una captura de pantalla** (o una **carpeta entera**) con un himno y sus acordes, y lo agrega en formato ChordPro a un archivo JSON listo para importar en la app **Himnario**.

---

## 1. Conseguir tu clave de API (gratis)

1. Abre **Google AI Studio**: https://aistudio.google.com/apikey
2. Inicia sesión con tu cuenta de Google.
3. Haz clic en **Create API key** y copia la clave que te aparece.

> **Importante:** No subas tu clave a GitHub ni la compartas con nadie.

---

## 2. Instalar la librería (una sola vez)

Abre la terminal en la carpeta del proyecto (`Himnario`) y ejecuta:

```powershell
pip install -r tools/requirements.txt
```

---

## 3. Poner tu clave en la terminal (Windows PowerShell)

```powershell
$env:GEMINI_API_KEY="TU_CLAVE_AQUI"
```

*(En CMD sería: `set GEMINI_API_KEY=TU_CLAVE_AQUI`)*

---

## 4. Ejecutar el script

* **Una sola captura:**
  ```powershell
  python tools/captura_a_himno.py C:\ruta\captura.png
  ```

* **Una carpeta con varias capturas:**
  ```powershell
  python tools/captura_a_himno.py C:\ruta\mis_capturas
  ```

Esto crea (o actualiza sin borrar los anteriores) el archivo **`himnos_importar.json`**.

* **Si quieres guardarlo directo en la base inicial de la app:**
  ```powershell
  python tools/captura_a_himno.py C:\ruta\mis_capturas --out app/src/main/assets/himnos.json
  ```

---

## 5. Importarlo en la app

1. Pasa el archivo `himnos_importar.json` a tu celular (por WhatsApp, Drive o cable USB).
2. En la app **Himnario**, entra al buscador.
3. Toca **`⋮ → Importar JSON / ChordPro`** y elige `himnos_importar.json`.
