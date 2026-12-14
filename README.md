# Aura 3D • Live Wallpaper (Jetpack Compose + Material 3 + OpenGL ES 2.0)

Aplicación nativa Android (`WallpaperService` + panel de ajustes en **Jetpack Compose & Material Design 3**) con escenario 3D integrado listo para usar como **Fondo de Pantalla Animado (Live Wallpaper)** con consumo `0%` de batería en reposo.

## Arquitectura (Mejores Prácticas Android)

- **Gradle Kotlin DSL + Version Catalog:** `settings.gradle.kts`, `build.gradle.kts`, `app/build.gradle.kts`, `gradle/libs.versions.toml` y Gradle Wrapper (`gradlew`, Gradle 8.11.1 + AGP 8.7.3 + Kotlin 2.0.21).
- **UI Declarativa en Jetpack Compose + Material 3 Oscuro (`app/src/main/java/com/studio3d/wallpaper/ui/`):**
  - `MainActivity.kt`: `ComponentActivity` con `enableEdgeToEdge` oscuro y `AuraTheme(darkTheme = true)`.
  - `WallpaperViewModel.kt`: arquitectura UDF (*Unidirectional Data Flow*) con `StateFlow<WallpaperUiState>` sincronizado con `SceneRepository` y `SceneRenderer`.
  - `AuraWallpaperScreen.kt`: vista previa 3D interactiva a pantalla completa (`InteractiveGlView`) con encuadre dinámico de proyección, **BottomSheet colapsable** de 2 estados (expandido / vista previa completa mediante gesto de arrastre o botón flotante), pestañas compactas con ícono + etiqueta corta (`Escena`, `Física`, `Estilo`, `Info`), carruseles `LazyRow` de borde a borde, selectores visuales (`FlowerColorSwatch` circulares e indicadores degradados), barra inferior fija para aplicar el fondo y píldora de ayuda táctil con auto-*fade-out* al primer toque.
  - `theme/Theme.kt`: tema Material 3 oscuro con soporte **Material You** dinámico (`dynamicDarkColorScheme` en Android 12+).
- **Motor 3D OpenGL ES 2.0, Domo Atmosférico Procedural y Assets Binarios `.bin` (`gl/`, `model/`, `service/`):**
  - Las fuentes editables (`.obj`, `.jpg` y `.png`) permanecen ordenadas en `/storage/emulated/0/flower3D` (`suelo`, `flores`, `hongos`, `rosa`, `tulipan`, `lirios`, `orquidea`).
  - En tiempo de compilación (`build_apk.py`), se compilan automáticamente a activos binarios protegidos **`.bin`** (`domo.bin`, `suelo.bin`, `flores.bin`, `hongos.bin`, `rose_petals.bin`, `tulipan.bin`, `lirios.bin`, `orquidea.bin` + texturas `.bin`) con buffers VBO pre-compilados y decodificados por `AuraAssetCodec.java`, sin incluir ningún `.obj`, `.jpg` ni `.png` en el APK/AAB.
  - **Domo Atmosférico Procedural en GLSL (`GlShaders.java`):** Renderizado 100% matemático en el fragment shader sin texturas (0% costuras, 0% pixelado, 0% *banding* gracias a *IGN dithering*), con convergencia exacta de bruma en el horizonte del suelo y 5 atmósferas dinámicas (**Jardín Bokeh**, **Atardecer**, **Noche Mágica**, **Mañana Clara** y **Bruma Pastel**) que armonizan en tiempo real la iluminación de toda la escena.
  - Motor OpenGL ES 2.0 nativo con VBOs, 4x MSAA, iluminación hemisférica de 3 puntos + Fresnel rim translúcido y pausa estricta del hilo `EGL14` (`Object.wait()`) al ocultarse el fondo.

## Compilación en el Dispositivo (Sin PC / Sin Android Studio)

```bash
# Compilación Release optimizada con R8 (recomendada):
python3 build_apk.py

# Compilación Android App Bundle (.aab para Google Play):
python3 build_apk.py --aab

# Compilación Debug rápida:
python3 build_apk.py --debug
```

Genera el APK alineado y firmado en:
- `dist/Aura3D-LiveWallpaper.apk`
- `/storage/emulated/0/Download/Aura3D-LiveWallpaper.apk`

También es 100% compatible con **Android Studio** abriendo directamente la carpeta `android-wallpaper/`.
