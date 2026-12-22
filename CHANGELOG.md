# Historial de cambios

**Compilación:** desde el 26-10-2026 Widget UV se compila y firma solo en el equipo del autor. GitHub guarda el código; no ejecuta compilaciones (se retira el flujo de GitHub Actions).

## 2.0.1 — 22 de diciembre de 2026

- **Ubicación en interiores:** si la posición nueva tarda, se usa la que el móvil ya conoce (de las últimas 6 horas). Antes la app se rendía a los 6 segundos sin mirarla y decía que no te encontraba.
- Si la posición conocida tiene menos de 10 minutos se usa directamente, y la app tarda menos en actualizarse.
- Las descargas automáticas usan el lugar de la última vez que abriste la app. Antes pedían la ubicación en segundo plano, donde Android no la da, y el lugar quedaba como «no encontrado».
- El aviso dice qué pasa (sin permiso, ubicación apagada o no encontrada), tiene un botón para arreglarlo y ya no es rojo.

## 2.0.0 — 22 de diciembre de 2026

**Autor: Mosqueteroweb.** De «qué índice hay ahora» a «cuándo tengo que protegerme hoy»:

- **Horas de protección:** la app y los tres widgets dicen de qué hora a qué hora el índice llega a 3 o más, que es cuando la OMS recomienda protegerse. Dentro de la franja dicen hasta cuándo, y cuando ha pasado enseñan la de mañana.
- **Curva del día** con los colores de riesgo y la hora actual marcada. Al tocarla se ve el índice de cada hora.
- **Previsión de mañana** en su propia pestaña. Como se guardan tres días, una mañana sin conexión sigue habiendo datos, y se avisa de que son del día anterior.
- **Elegir una ciudad a mano**, con la hora de esa ciudad y sin consultar la ubicación.
- Un solo consejo, que tiene en cuenta el resto del día y no solo la hora actual. Desaparecen los minutos de sol para la vitamina D, que no tenían una fuente fiable.
- Las descargas automáticas que fallan se reintentan; antes se esperaba a la siguiente, siete horas después o más.
- Una hora sin dato ya no cuenta como índice 0: ese día se muestra como «Sin datos».
- Los widgets no se cortan con la letra grande del sistema y tienen nombre y vista previa en inglés.
- «Acerca de» explica qué son las horas de protección y a quién se envía la ubicación aproximada.
- Con el tema oscuro, la barra inferior también es oscura.

## 1.6.1 — 22 de diciembre de 2026

**Autor: Mosqueteroweb.** Datos de hoy y de donde estás:

- Al volver a la app se actualizan la hora, el índice y el lugar; antes podía enseñar los datos del día anterior como actuales.
- Los widgets recogen siempre lo último que descarga la app; antes lo ignoraban si se habían refrescado hacía menos de un minuto.
- Si no hay previsión de hoy, la app y los widgets dicen «Sin datos» en vez de «0,0 Bajo, sin riesgo».
- Los tres widgets dicen de qué lugar son los datos, y la app avisa cuando no ha podido encontrar tu ubicación.
- Quitar el último widget 1x1 ya no detiene las descargas de los otros tamaños.
- El 1x1 ya no corta la hora del máximo, ni el 2x2 la hora actual cuando el lugar tiene un nombre largo.

## 1.6.0 — 3 de noviembre de 2026

**Autor: Mosqueteroweb.** Pantallas grandes y plegables (auditoría de UX en Galaxy Z Fold8). Los tres widgets se adaptan al tamaño real de su hueco: el texto crece hasta un 70 % en celdas grandes y caben tantas horas como quepan enteras, sin cortar la última. Se pueden estirar más (hasta 200 dp el 1x1 y 420 dp los otros dos). En la pantalla interior de un plegable o en una tablet, la app muestra el índice a la izquierda y la previsión y los consejos a la derecha.

## 1.5.0 — 26 de octubre de 2026

**Autor: Mosqueteroweb.** Auditoría de accesibilidad: colores de nivel con contraste suficiente en la app y los widgets, TalkBack con frases completas, círculo y consejos que no se rompen con letra grande y widgets con descripción. [Auditoría](docs/1.5.0/AUDITORIA_ACCESIBILIDAD.md).

## 1.4.0 — 26 de octubre de 2026

**Autor: Mosqueteroweb.** Auditoría de UX: sin recargas al cambiar de tema o tamaño de letra, barra de estado visible, coma decimal en español, textos más claros y vistas previas reales de los tres widgets. [Auditoría](docs/1.4.0/AUDITORIA_UX.md).

## 1.3.0 — 26 de octubre de 2026

**Autor: Mosqueteroweb.** Auditoría de seguridad y privacidad: ubicación redondeada a ~1 km antes de enviarla, solo ubicación aproximada, validación de los datos UV, firma permanente, datos fuera de las transferencias entre móviles y GitHub Actions reparado. Quien tenga instalada una versión anterior debe desinstalarla una vez (las anteriores se firmaron con claves temporales). [Auditoría](docs/1.3.0/AUDITORIA_SEGURIDAD.md).
