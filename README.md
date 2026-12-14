# 🌸 Bloom 3D — Live Wallpaper

**Bloom 3D** es un fondo de pantalla animado interactivo en 3D que transforma tu pantalla de inicio en un jardín botánico vivo, personalizable y fluido.

---

## ✨ Funciones principales

### 🌷 Jardín 3D personalizable
- **Elige tu flor protagonista:** cambia al instante entre **Flores**, **Rosa 3D**, **Tulipán**, **Lirios** y **Orquídeas**.
- **Elementos del jardín:** activa, oculta y ajusta el tamaño de cada elemento por separado — flores principales, **Musgo y Pasto Base**, **Flores Silvestres** y **Hongos**.
- **Encuadre a tu gusto:** ajusta el zoom de la cámara, la escala general de la escena y la altura del foco.

### 🎨 Estilo, colores y atmósferas
- **Atmósferas del domo:** cambia el ambiente del fondo entre *Jardín Bokeh*, *Atardecer*, *Noche Mágica*, *Mañana Clara* y *Bruma Pastel*.
- **Color de las flores:** modo **Multicolor** o paletas dedicadas (*Rojas*, *Rosas*, *Amarillas*, *Blancas*, *Azules* y *Moradas*).
- **Perfiles de color 3D:** elige entre *Natural*, *Vibrante*, *Pastel Suave*, *Blanco y Negro* y *Dorado Cálido*.
- **Control de iluminación:** regula la exposición y el brillo de la escena en tiempo real.

### 🌀 Movimiento e interacción táctil
- **Giro interactivo:** rota el jardín suavemente al deslizar entre páginas del escritorio o directamente con el dedo.
- **Giro automático continuo:** ajusta la velocidad o invierte el sentido de rotación (horario / antihorario).
- **Inclinación vertical:** inclina la cámara hacia arriba y abajo para explorar desde el horizonte del suelo hasta una vista aérea, con sensibilidad y ángulo base configurables.

### 📱 Experiencia pensada para el día a día
- **Vista previa en pantalla completa:** colapsa el panel de ajustes con un toque o deslizando hacia abajo para ver cómo quedará tu fondo antes de aplicarlo.
- **Interfaz oscura con Tema Dinámico:** los controles se adaptan automáticamente a los colores de tu dispositivo.
- **Ahorro de batería:** la animación se pausa automáticamente cuando la pantalla está apagada o usas otras aplicaciones.

---

## 📱 Compatibilidad y compilación

- **Android 8.0 (API 26) a Android 16 (API 36):** `minSdk 26`, `compileSdk 36` y `targetSdk 36`.
- **Java 17** para compilar; edge-to-edge se gestiona con AndroidX y el color dinámico solo se activa desde Android 12.
- Compila el APK de depuración con `.\gradlew.bat app:assembleDebug`.
- Los builds `release` usan una firma propia solo si se definen las cuatro variables de entorno `BLOOM_RELEASE_STORE_FILE`, `BLOOM_RELEASE_STORE_PASSWORD`, `BLOOM_RELEASE_KEY_ALIAS` y `BLOOM_RELEASE_KEY_PASSWORD`. Sin ellas, el APK release queda sin firmar; no uses ni publiques un build release sin configurar una clave de lanzamiento segura.

No guardes el keystore ni sus contraseñas en el repositorio. El rango de compatibilidad declarado es API 26–36; Android 17 o posterior puede ejecutar la app, pero aún no está configurado ni verificado como nivel objetivo.

---

## 👨‍💻 Desarrollador

Creado por **DallStudio**
- 🌐 Web: [dall-studio.web.app](https://dall-studio.web.app)
- ▶️ Google Play: [Más apps de DallStudio](https://play.google.com/store/apps/dev?id=7787263335758620240)
- 💬 Telegram: [@dall_studioficial](https://t.me/dall_studioficial)
- ✉️ Contacto: `dall.studioficial@gmail.com`
