# Widget UV para Android

App y widgets que dicen **a qué horas tienes que protegerte del sol hoy**, con el índice ultravioleta (UV) previsto para el sitio donde estás o la ciudad que elijas.

<p align="center">
  <img src="docs/capturas/1.png" width="200" alt="App con las horas de protección y la curva del día">
  <img src="docs/capturas/2.png" width="200" alt="Los tres widgets en la pantalla de inicio">
</p>

---

## 📱 Características principales

1. **Horas de protección**: de qué hora a qué hora el índice llega a 3 o más, el valor desde el que la OMS recomienda protegerse. Se redondea al lado seguro.
2. **Tres widgets** (1x1, 2x1 y 2x2) que se adaptan al tamaño de su hueco. El 2x1 y el 2x2 añaden el perfil del día.
3. **Curva del día** con los colores de la OMS, y la previsión de mañana.
4. **Tu ubicación aproximada o una ciudad a mano**: la ubicación se redondea a 1 km y solo se consulta al abrir la app.
5. **Poca batería**: la previsión se descarga a las 7:00 y a las 14:00 y se guardan tres días, así que funciona sin conexión.
6. **En español e inglés**, sin anuncios ni estadísticas.
7. **Preset para KWGT** (Kustom Widget Maker) con fórmulas de Open-Meteo en [kwgt/KWGT_PRESET_GUIDE.md](kwgt/KWGT_PRESET_GUIDE.md).

---

## 🎨 Escala de Radiación UV y Colores Oficiales (OMS)

| Rango UV | Nivel de Riesgo | Color Hex | Recomendación |
| :--- | :--- | :--- | :--- |
| **0.0 - 2.9** | **Bajo** | `#43A047` (Verde) | Sin riesgo. Seguro para actividades al aire libre. |
| **3.0 - 5.9** | **Moderado** | `#FDD835` (Amarillo) | Usar protector solar, sombrero y gafas de sol. |
| **6.0 - 7.9** | **Alto** | `#FB8C00` (Naranja) | Buscar sombra en horas centrales. Protección indispensable. |
| **8.0 - 10.9** | **Muy Alto** | `#E53935` (Rojo) | Evitar el sol directo del mediodía. Extremar precauciones. |
| **11.0+** | **Extremo** | `#8E24AA` (Violeta) | Peligro severo. Permanecer en interiores. |

---

## 🛠️ Estructura del código

```
app/src/main/java/com/hermes/widgetuv/
├── data/
│   ├── api/OpenMeteoClient.kt        # Previsión y búsqueda de ciudades en Open-Meteo
│   ├── location/LocationHelper.kt    # Ubicación aproximada y nombre del lugar
│   ├── location/PlaceStore.kt        # Ciudad elegida a mano y últimas usadas
│   ├── model/Protection.kt           # Horas de protección y qué toca en cada momento
│   ├── model/UvData.kt               # Escala de la OMS y previsión guardada
│   └── repository/UvRepository.kt    # Caché y descarga
├── ui/
│   ├── MainActivity.kt               # Estado y navegación
│   ├── DayScreen.kt, UvChart.kt      # Pantalla del día y curva
│   ├── PlaceScreen.kt                # Elegir lugar
│   ├── AboutScreen.kt                # Acerca de
│   └── UvTexts.kt                    # Textos de la app y los widgets, en español e inglés
├── widget/
│   ├── WidgetCard.kt, WidgetBars.kt  # Lo común a los tres tamaños
│   └── UvGlanceWidget*.kt            # 1x1, 2x1 y 2x2
└── worker/                           # Descargas a las 7:00 y 14:00 y refresco cada hora
```

---

## 🚀 Compilación y Despliegue

### Opción 1: Compilar la App Nativa con Android Studio
1. Abre la carpeta `widgetUV` en **Android Studio**.
2. Conecta tu móvil (o usa un emulador).
3. Pulsa en **Run / Install APK**.
4. En el escritorio de tu móvil, mantén pulsado -> **Widgets** -> Busca **Widget UV** -> Arrastra el widget **1x1** a tu pantalla de inicio.

### Opción 2: Usar KWGT
Sigue los pasos y fórmulas listadas en [kwgt/KWGT_PRESET_GUIDE.md](kwgt/KWGT_PRESET_GUIDE.md).
