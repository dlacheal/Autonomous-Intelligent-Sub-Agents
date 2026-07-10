# Walkthrough - Consola Unificada Completa con Sincronización Bilingüe (aisa-web)

Se ha completado de manera exitosa toda la consola web bilingüe **aisa-web** (Fases 11.1 a 11.8), integrando la interfaz de usuario reactiva, resiliencia de red, empaquetado en contenedores, orquestación del stack completo y la **sincronización en tiempo real multi-dispositivo con Android**.

---

## FASE 11.1 - Scaffold & Config

1. **Proxy del Servidor de Desarrollo**:
   - Creado [proxy.conf.json](file:///d:/GitHub/AISA/aisa-web/proxy.conf.json) configurado para redirigir las solicitudes `/api/*` al backend orquestador en `http://localhost:8082` (máquina local).
   - Integrada la opción `proxyConfig` en el target `serve` de [angular.json](file:///d:/GitHub/AISA/aisa-web/angular.json).

2. **Entornos de Desarrollo y Producción**:
   - Generada la estructura de entornos ejecutando `npx ng g environments`.
   - Configurado [environment.ts](file:///d:/GitHub/AISA/aisa-web/src/environments/environment.ts) y [environment.development.ts](file:///d:/GitHub/AISA/aisa-web/src/environments/environment.development.ts) con la constante `apiUrl: '/api'` para usar el proxy local y evitar problemas de CORS.

---

## FASE 11.2 - Core & Dominio

1. **Modelos del Dominio**:
   - Creado [interview.models.ts](file:///d:/GitHub/AISA/aisa-web/src/app/core/models/interview.models.ts) que contiene todas las interfaces de TypeScript que reflejan con precisión los eventos y respuestas del orquestador (`Question`, `Translation`, `SuggestedAnswer` y `LogEntry`).

2. **SessionService**:
   - Creado [session.service.ts](file:///d:/GitHub/AISA/aisa-web/src/app/core/services/session.service.ts) encargado de generar y persistir un identificador de sesión único (`sessionId`) vía `crypto.randomUUID()` en `localStorage`, guardar/recuperar el token JWT de autenticación y gestionar las API Keys.

3. **OrchestratorService**:
   - Creado [orchestrator.service.ts](file:///d:/GitHub/AISA/aisa-web/src/app/core/services/orchestrator.service.ts) que implementa un cliente REST usando `HttpClient` de Angular (habilitado mediante `provideHttpClient()` en [app.config.ts](file:///d:/GitHub/AISA/aisa-web/src/app/app.config.ts)).

4. **SseStreamService**:
   - Creado [sse-stream.service.ts](file:///d:/GitHub/AISA/aisa-web/src/app/core/services/sse-stream.service.ts) utilizando `fetch` y `ReadableStream` para realizar llamadas tipo `POST` y decodificar incrementalmente los eventos SSE (`translation`, `chunk`, `done`, `error`) hacia un `Observable` con control de cancelación de red.

---

## FASE 11.3 - Módulo STT Web

1. **AudioCaptureService**:
   - Creado [audio-capture.service.ts](file:///d:/GitHub/AISA/aisa-web/src/app/core/services/audio-capture.service.ts) para capturar el audio del usuario.
   - **SpeechRecognition**: Utilización de la Web Speech API nativa del navegador (`webkitSpeechRecognition`) para transcribir la voz en tiempo real con resultados parciales (`interimResults: true`).
   - **MediaRecorder (Fallback)**: Si el navegador no soporta el reconocimiento nativo, se activa de forma automática un fallback que graba el audio en bloques binarios y expone un endpoint placeholder de subida (`/api/interview/audio-chunk`).

---

## FASE 11.5 - Flujo Reactivo

1. **InterviewStateService**:
   - Creado [interview-state.service.ts](file:///d:/GitHub/AISA/aisa-web/src/app/core/services/interview-state.service.ts) que centraliza el estado global usando **Signals de Angular 21** para una reactividad fina y un renderizado óptimo.
   - Vincula los observables de voz y SSE directo a señales que los componentes consumen en sus plantillas.
   - Se implementó la auto-limpieza usando `takeUntilDestroyed()`.
   - Se configuró la estrategia de detección de cambios `ChangeDetectionStrategy.OnPush` en todos los componentes para maximizar el rendimiento.

---

## FASE 11.4 - UI Principal & Componentes (Aesthetics WOW)

Creamos una consola interactiva con un diseño oscuro premium, glassmorphism y animaciones fluidas:

1. **ConnectionPanelComponent**:
   - Ubicación: [connection-panel.component.ts](file:///d:/GitHub/AISA/aisa-web/src/app/features/interview/components/connection-panel/connection-panel.component.ts)
   - Permite visualizar, copiar y editar/ingresar manualmente el **Session ID** en un input premium para sincronizar fácilmente la consola web con el ID de sesión del cliente Android (p. ej., ingresando `entrevista-trujillo-2026`). Permite regenerar la sesión y muestra el estado de salud en tiempo real del orquestador.

2. **CaptureControlComponent**:
   - Ubicación: [capture-control.component.ts](file:///d:/GitHub/AISA/aisa-web/src/app/features/interview/components/capture-control/capture-control.component.ts)
   - Botón de micrófono flotante con efectos de ondas concéntricas animadas en SCSS y previsualización de la transcripción parcial. Permite el envío de preguntas manuales en inglés mediante un cuadro de texto premium.

3. **BilingualPanelComponent**:
   - Ubicación: [bilingual-panel.component.ts](file:///d:/GitHub/AISA/aisa-web/src/app/features/interview/components/bilingual-panel/bilingual-panel.component.ts)
   - Layout side-by-side bilingüe que divide la pantalla en la pregunta en inglés capturada (izquierda) y la traducción al español en tiempo real (derecha).

4. **SuggestedAnswerComponent**:
   - Ubicación: [suggested-answer.component.ts](file:///d:/GitHub/AISA/aisa-web/src/app/features/interview/components/suggested-answer/suggested-answer.component.ts)
   - Tarjeta con bordes de luz difusa y animación de escritura que muestra la respuesta sugerida generada token-a-token, con botón de copiado rápido al portapapeles.

5. **TerminalLogsComponent**:
   - Ubicación: [terminal-logs.component.ts](file:///d:/GitHub/AISA/aisa-web/src/app/features/interview/components/terminal-logs/terminal-logs.component.ts)
   - Consola estilo hacker/ciberpunk para ver el historial y depurar los eventos de red del sistema en orden cronológico con autodesplazamiento vertical reactivo.

6. **Integración Global**:
   - Actualizados [app.ts](file:///d:/GitHub/AISA/aisa-web/src/app/app.ts), [app.html](file:///d:/GitHub/AISA/aisa-web/src/app/app.html) y [app.scss](file:///d:/GitHub/AISA/aisa-web/src/app/app.scss) con un fondo degradado animado oscuro que unifica toda la consola.

---

## FASE 11.6 - Estilos & UX

1. **Glow Dark Theme**:
   - Establecido un diseño visual oscuro moderno consistente con el cliente Android, combinando Slate-950 con acentos neon en violeta y cian.
2. **Layout Adaptativo**:
   - Estructurado mediante CSS Grid/Flexbox responsivo: en ordenadores anchos se visualiza en 2 columnas paralelas y en dispositivos móviles colapsa a 1 columna.
3. **Typing Animation**:
   - Incorporado un cursor parpadeante violeta interactivo (`|`) al final de la respuesta sugerida que se muestra únicamente cuando se está recibiendo el stream de datos.
4. **Cockpit de Badges de Estado**:
   - Diseñados badges interactivos con luces y pulsaciones glow en [ConnectionPanel](file:///d:/GitHub/AISA/aisa-web/src/app/features/interview/components/connection-panel/connection-panel.component.html) para representar los cuatro estados principales:
     - `CONNECTED` (Conexión exitosa, verde brillante).
     - `ERROR` (Error de red/caída del orquestador, rojo parpadeante).
     - `CAPTURING` (Micrófono activo grabando voz, rojo pulsante).
     - `IDLE` (Micrófono en espera, gris pizarra).

---

## FASE 11.7 - Testing & QA (Reconexión & Resiliencia)

1. **Reconexión Automática**:
   - Integrada lógica de resiliencia en [InterviewStateService](file:///d:/GitHub/AISA/aisa-web/src/app/core/services/interview-state.service.ts). Si el stream SSE se interrumpe de forma inesperada (p. ej. caída temporal del gateway/orquestador), la directiva RxJS `retry({ count: 3, delay: 2000 })` ejecuta de forma transparente hasta 3 reintentos separados por 2 segundos antes de dar la solicitud por fallida. Cada intento queda debidamente registrado en la consola de logs.
2. **QA de Sesión Compartida**:
   - El sistema persiste el `sessionId` en `localStorage` y usa el mismo DTO `ConsultaEvent` que el cliente móvil. Esto permite que, al compartir un mismo Interview ID en la web y la app de Android, ambos clientes sincronicen el flujo conversacional y la visualización de datos en tiempo real.

---

## FASE 11.8 - Build & Despliegue

1. **Nginx de Producción**:
   - Creado [nginx.conf](file:///d:/GitHub/AISA/aisa-web/nginx.conf) escuchando en el puerto `4200` y optimizado para SSE: deshabilita el buffering de proxy (`proxy_buffering off;`) para que las respuestas en streaming fluyan token-a-token instantáneamente a través del proxy inverso `/api` hacia `aisa-orchestrator:8082`.
2. **Dockerfile Distroless/Unprivileged**:
   - Creado [Dockerfile](file:///d:/GitHub/AISA/aisa-web/Dockerfile) multi-stage. Compila con `node:20-alpine` y sirve con `nginxinc/nginx-unprivileged:alpine`. Esto permite ejecutar el servidor Nginx sin privilegios de administrador (usuario no-root `101`), garantizando la máxima seguridad compatible con estándares empresariales.
3. **Orquestación Completa en Docker Compose**:
   - Creado el archivo maestro [docker-compose.yml](file:///d:/GitHub/AISA/docker-compose.yml) en la raíz del proyecto para orquestar y enlazar todos los componentes:
     - **Consola Web**: `aisa-web` (Puerto `4200`)
     - **Backend Gateway**: `aisa-orchestrator` (Puerto `8082`)
     - **Motor RAG**: `aisa-rag-cv` (Puerto `8083`)
     - **Plataforma de Eventos**: `aisa-kafka` (Puerto `9092`)
     - **Servidor de Caché**: `aisa-redis` (Puerto `6379`)
     - **Base de Datos Vectorial**: `aisa-pgvector` (Puerto `25432`)
     - **Motor de Inferencia LLM**: `aisa-ollama` (Puerto `11434`)

---

## MÓDULO ADICIONAL: Sincronización Simultánea Multi-Dispositivo (Web + Android)

Se implementó una solución de alto rendimiento para que las capturas de voz realizadas desde el cliente móvil Android se reflejen en tiempo real en la pantalla de la consola web:

1. **Backend - Endpoint de Escucha Pasiva**:
   - Añadido el endpoint `GET /api/interview/stream/{sessionId}` en [InterviewController.java](file:///d:/GitHub/AISA/orchestrator/src/main/java/com/aisa/orchestrator/controller/InterviewController.java).
   - Este endpoint registra un oyente pasivo (como la consola web) en el mismo sumidero reactivo (`Sinks.Many`) de la sesión compartida, de modo que cualquier cliente que consuma el stream recibirá simultáneamente la misma transmisión del asistente.

2. **Backend - Inyección de Pregunta Original**:
   - Modificado [TranslationWorker.java](file:///d:/GitHub/AISA/orchestrator/src/main/java/com/aisa/orchestrator/service/workers/TranslationWorker.java) para empaquetar la pregunta original en inglés y la traducción al español en el campo `respuesta` del evento de traducción usando el separador `" ||| "`.
   - Modificado [InterviewController.java](file:///d:/GitHub/AISA/orchestrator/src/main/java/com/aisa/orchestrator/controller/InterviewController.java) para parsear esta cadena sobre la marcha y emitir las claves JSON `translation` y `pregunta` de manera estructurada en el payload del Server-Sent Event.

3. **Frontend - Escucha en Segundo Plano y Decodificación Dinámica (Micrófono off)**:
   - Creado el método `getPassiveStream()` en [sse-stream.service.ts](file:///d:/GitHub/AISA/aisa-web/src/app/core/services/sse-stream.service.ts) para conectarse mediante `GET` de manera persistente a la sesión.
   - Modificado [interview-state.service.ts](file:///d:/GitHub/AISA/aisa-web/src/app/core/services/interview-state.service.ts) para iniciar o detener la escucha pasiva dinámicamente según el estado del micrófono local de la web:
     - **Micrófono Apagado (Estado `IDLE`)**: Se activa de manera persistente `startPassiveListener()`. Cuando detecta un evento externo (p. ej., captura de voz desde Android), actualiza instantáneamente las señales y dibuja el flujo conversacional en tiempo real.
     - **Micrófono Encendido (Estado `CAPTURING`)**: Se detiene la escucha pasiva de inmediato (`stopPassiveListener()`) para evitar colisiones y que transmisiones externas interfieran en la transcripción activa de la web.
     - **Durante el Procesamiento de una Pregunta Web**: La escucha pasiva permanece desconectada y se reactiva automáticamente al finalizar o fallar la petición.
     - **Reseteo de Sesión**: Se limpia de forma preventiva la suscripción activa al cambiar de `sessionId` para evitar fugas de memoria.
   - Cuenta con reintentos infinitos (`retry({ count: 9999, delay: 3000 })`) para que la consola web mantenga la escucha en segundo plano indefinidamente incluso si se desconecta la red o se reinicia el servidor Fedora.

---

## Verificación

- **Compilación de Producción (`npm run build`)**: Compilado de forma exitosa y libre de errores en `9.4` segundos.
