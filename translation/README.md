# AISA Translation Agent (Agente de Traducción AISA)

El **Agente de Traducción AISA** (`aisa-agent-translation`) es un microservicio cognitivo, autónomo y reactivo diseñado bajo la arquitectura dirigida por eventos de AISA. Su función principal es interceptar las consultas entrantes en el ecosistema, normalizarlas semánticamente, detectar el idioma de origen y traducir las consultas de forma bidireccional (Español <-> Inglés) utilizando modelos de lenguaje avanzados (LLMs) ejecutados de forma local vía Ollama.

A partir de la versión 2.0, el agente está completamente integrado con el **AISA Agent SDK** (`aisa-agent-sdk`), heredando de forma estandarizada los servicios de **Identidad Formal**, **Registro de Capacidades**, **Métricas y Monitoreo**, **Seguridad/OWASP Guardrails** y **Memoria Episódica**.

Este agente está construido sobre **Quarkus 3.36.0** y **LangChain4j**, y está optimizado para baja latencia utilizando hilos virtuales de Java 21 y programación reactiva con SmallRye Mutiny.

---

## 🏗️ Arquitectura y Flujo de Datos

El **Agente de Traducción AISA** se implementa bajo una arquitectura dirigida por eventos (*Event-Driven Architecture*), operando de manera completamente no bloqueante mediante la integración de **SmallRye Mutiny**, hilos virtuales de **Java 21** y el soporte robusto del **AISA Agent SDK**.

### Diagrama del Pipeline Reactivo y Cognitivo

El siguiente diagrama detalla cómo se procesa una consulta desde su recepción asíncrona hasta la persistencia episódica y publicación de resultados:

```mermaid
graph TD
    KafkaIn["Topic: aisa.consulta"] -->|Consumidor Reactivo| Consumer["ConsultaConsumer"]
    Consumer -->|Deserializa ConsultaEvent| Agent["TranslationAgent"]
    Agent -->|1. Validación de Seguridad| Security["AgentSecurityPolicy (SDK)"]
    Security -->|2. Sanitiza Texto| Policy["TranslationPolicy"]
    Policy -->|3. Consulta Caché| Cache["CacheService (Redis)"]
    
    Cache -->|Cache Hit| MetricHit["Registra Hit y Latencia (SDK metrics)"]
    MetricHit -->|Retorna Evento| Producer["TranslationProducer"]
    
    Cache -->|Cache Miss| MemoryGet["AgentMemoryService (SDK Redis)"]
    MemoryGet -->|4. Obtiene Contexto Episódico| LLMFlow["LanguageDetector & Reasoner"]
    LLMFlow -->|5. Construye Prompt con Contexto| Prompt["PromptBuilderService"]
    Prompt -->|6. Invocación Ollama| LLM["TranslationService"]
    LLM -->|7. Corrección Técnica| Normalizer["SemanticNormalizationService"]
    Normalizer -->|8. Enforce Fallback| PolicyOut["TranslationPolicy"]
    
    PolicyOut -->|9. Guarda en Cache| CachePut["Redis cache:put"]
    CachePut -->|10. Actualiza Memoria Episódica| MemoryPut["AgentMemoryService (SDK Redis)"]
    MemoryPut -->|Retorna Evento| Producer
    
    Producer -->|Topic: aisa.translation| KafkaOut["Kafka Broker"]
    
    Scheduler["Quarkus Scheduler (SDK)"] -->|Ejecuta periódicamente| HeartbeatService["AgentHeartbeatService (SDK)"]
    HeartbeatService -->|Publica Estado y Métricas| HeartbeatKafka["Topic: aisa.agent.heartbeat"]

    classDef sdk fill:#f9f,stroke:#333,stroke-width:2px;
    classDef agent fill:#bbf,stroke:#333,stroke-width:2px;
    class Security,MemoryGet,MemoryPut,MetricHit,HeartbeatService sdk;
    class Agent,Policy,Cache,LLMFlow,Prompt,LLM,Normalizer,PolicyOut agent;
```

---

### Descripción Detallada del Flujo de Procesamiento

El pipeline asíncrono y cognitivo ejecuta las siguientes etapas secuenciales de manera optimizada:

#### 1. Consumo de Eventos y Recepción Asíncrona
El componente [ConsultaConsumer](file:///d:/GitHub/AISA/translation/src/main/java/com/aisa/translation/consumer/ConsultaConsumer.java) actúa como consumidor reactivo suscrito al tópico de Kafka `aisa.consulta`. Al recibir un [ConsultaEvent](file:///d:/GitHub/AISA/translation/src/main/java/com/aisa/translation/model/ConsultaEvent.java), lo deserializa y lo envía al [TranslationAgent](file:///d:/GitHub/AISA/translation/src/main/java/com/aisa/translation/agent/TranslationAgent.java) para su procesamiento inmediato.

#### 2. Validación de Seguridad Perimetral y Sanitización (OWASP Guardrails)
- **Validación del SDK**: El agente invoca la política de seguridad del SDK (`security.validateInput`) para analizar la entrada en búsqueda de inyecciones de prompts (*Prompt Injections*), intentos de evasión de políticas o abusos de herramientas.
- **Sanitización de Texto**: El componente [TranslationPolicy](file:///d:/GitHub/AISA/translation/src/main/java/com/aisa/translation/agent/TranslationPolicy.java) procesa el mensaje de entrada para eliminar caracteres de control, espacios excedentes o patrones sospechosos.

#### 3. Resolución Rápida de Caché de Capa Cero (Redis)
El [CacheService](file:///d:/GitHub/AISA/translation/src/main/java/com/aisa/translation/service/CacheService.java) realiza un lookup ultrarrápido en Redis utilizando una llave basada en el contenido sanitizado.
- **Caso Cache Hit (Acierto)**: Si la traducción ya existe en caché, se registra la latencia, se incrementa el contador de aciertos en el SDK y se salta directamente al paso de publicación. **Latencia esperada: <5ms.**
- **Caso Cache Miss (Fallo)**: Si la traducción no está cacheada, el flujo inicia el pipeline cognitivo y de inferencia LLM.

#### 4. Recuperación del Contexto Episódico (Memoria del Agente)
Se invoca el servicio de memoria episódica provisto por el SDK (`memory.retrieve`), el cual consulta en Redis los últimos turnos de la conversación del usuario (`sessionId`) para dotar de contexto temporal al LLM y evitar traducciones inconsistentes con el hilo temático.

#### 5. Detección de Idioma y Razonamiento de Flujo
- **Detección**: El componente [LanguageDetector](file:///d:/GitHub/AISA/translation/src/main/java/com/aisa/translation/agent/LanguageDetector.java) analiza la morfología del texto sanitizado para determinar si el idioma original es Español o Inglés.
- **Razonamiento**: [TranslationReasoner](file:///d:/GitHub/AISA/translation/src/main/java/com/aisa/translation/agent/TranslationReasoner.java) determina el flujo de traducción resultante (`ES -> EN` o `EN -> ES`) y establece el dominio contextual idóneo.

#### 6. Invocación Asíncrona al LLM Local (Ollama)
- **Construcción del Prompt**: El [PromptBuilderService](file:///d:/GitHub/AISA/translation/src/main/java/com/aisa/translation/service/PromptBuilderService.java) integra la consulta, el contexto de memoria recuperado y las directivas del sistema en un prompt optimizado.
- **Inferencia**: [TranslationService](file:///d:/GitHub/AISA/translation/src/main/java/com/aisa/translation/service/TranslationService.java) invoca de manera local el modelo `qwen2.5:7b` levantado en Ollama. Esta llamada de E/S se ejecuta sobre la piscina de hilos virtuales nativos de Java 21 (`runSubscriptionOn(Infrastructure.getDefaultWorkerPool())`) para evitar bloquear el hilo de mensajería reactiva.

#### 7. Normalización y Políticas de Salida (Post-procesamiento)
- **Normalización**: El componente [SemanticNormalizationService](file:///d:/GitHub/AISA/translation/src/main/java/com/aisa/translation/service/SemanticNormalizationService.java) analiza el JSON y la semántica de salida del LLM para asegurar consistencia técnica y de formato.
- **Validación de Fallback**: [TranslationPolicy](file:///d:/GitHub/AISA/translation/src/main/java/com/aisa/translation/agent/TranslationPolicy.java) actúa como última línea de defensa, aplicando un *fallback* seguro si el LLM falla, garantizando que el pipeline nunca emita traducciones vacías.

#### 8. Actualización de Memoria, Persistencia y Registro de Caché
Una vez completado el procesamiento cognitivo de la traducción:
- **Actualización de Memoria**: El agente registra el turno actual del usuario y la respuesta generada del asistente en el servicio de memoria de Redis del SDK, aplicando un truncamiento automático a los últimos 5 turnos (10 entradas en total) para no saturar los límites de tokens del contexto en futuras llamadas.
- **Actualización de Caché**: El nuevo texto traducido se guarda en el caché local de Redis para acelerar futuras consultas similares.

#### 9. Emisión del Evento de Salida (Kafka Outbound)
El [TranslationProducer](file:///d:/GitHub/AISA/translation/src/main/java/com/aisa/translation/producer/TranslationProducer.java) toma el evento resultante y publica un `TranslationEvent` con los metadatos y traducción final en el tópico de Kafka `aisa.translation`, permitiendo que el orquestador principal consolide la respuesta.


---

## 🧠 Características de Agente Autónomo (Vía AISA Agent SDK)

El agente hereda las capacidades core de un agente autónomo de la red AISA al extender `BaseAisaAgent`:

| Característica | Descripción | Componente SDK |
| :--- | :--- | :--- |
| **Identidad Formal** | Metadatos unificados de ID, Nombre, Tipo, Versión y Capacidades del agente. | `AgentIdentity` & `AgentIdentityProvider` |
| **Registro de Capacidades** | Endpoint REST `/agent/capabilities` expuesto automáticamente mediante Jandex. | `CapabilityResource` |
| **Monitoreo (Heartbeats)** | Publicación programada a Kafka de estado y rendimiento cada 30 segundos. | `AgentHeartbeatService` |
| **Memoria Episódica** | Almacenamiento continuo y truncado en Redis de pares de mensajes (usuario/asistente). | `AgentMemoryService` |
| **Seguridad y Guardrails** | Filtro de entrada contra Prompt Injection y Tool Abuse (OWASP Agentic AI). | `AgentSecurityPolicy` |
| **Métricas** | Contadores centralizados de peticiones exitosas, hits de caché, errores y latencia media. | `AgentMetricsService` |

---

## 🛠️ Stack Tecnológico

- **Runtime**: Java 21 (Virtual Threads)
- **Build System**: Maven (Maven Wrapper integrado)
- **Framework**: Quarkus 3.36.0
- **Shared SDK**: AISA Agent SDK 1.0.0
- **AI Integration**: LangChain4j 1.10.0 (Ollama)
- **Reactive Engine**: SmallRye Mutiny
- **Ecosistema de Mensajería**: SmallRye Reactive Messaging Kafka
- **Base de Datos de Estado/Caché**: Quarkus Redis Client Reactivo
- **Métricas y Salud**: Micrometer (Prometheus) & SmallRye Health

---

## 🚀 Desarrollo y Pruebas Locales

### Prerrequisitos
Tener levantado el ecosistema AISA localmente (Kafka, Redis, Ollama con el modelo `qwen2.5:7b`):
- Redis: `127.0.0.1:6379`
- Kafka: `127.0.0.1:9092`
- Ollama: `http://127.0.0.1:11434`

### Ejecución de Pruebas Unitarias e Integración
Para compilar y ejecutar todo el conjunto de pruebas con Maven:
```bash
./mvnw clean test
```

### Ejecutar en Modo Desarrollo (Quarkus Dev Mode)
Para arrancar el agente en modo desarrollo con recarga en caliente y consola Dev UI:
```bash
./mvnw quarkus:dev
```

---

## 🐳 Despliegue de Producción (Rootless)

Por políticas estrictas de seguridad (postura OWASP para Agentes de IA), la imagen de producción se ejecuta bajo un **usuario no privilegiado** (`aisa`, UID/GID 1000) dentro de un entorno Alpine endurecido.

### 1. Construcción de la Imagen
Construye la imagen local utilizando el archivo `Dockerfile` optimizado para Maven:
```bash
podman build -t aisa-agent-translation .
```

### 2. Ejecución del Contenedor en Producción
Para desplegar el contenedor de manera segura en la red host:
```bash
podman run -d \
  --name aisa-agent-translation \
  --network host \
  aisa-agent-translation
```

---

## 🔍 Monitoreo y Verificación

### 1. Endpoint de Registro de Capacidades (Discovery)
```bash
curl http://localhost:8084/agent/capabilities
```
**Respuesta esperada:**
```json
{
  "name": "translation-agent",
  "capabilities": [
    "translate-en-es",
    "translate-es-en",
    "semantic-normalization"
  ]
}
```

### 2. Verificar Usuario de Ejecución (Seguridad)
Comprueba que el contenedor no está corriendo como root:
```bash
podman exec aisa-agent-translation whoami
# Salida esperada:
# aisa
```

### 3. Health Checks (Monitoreo de Estado)
Quarkus expone los endpoints de salud del microservicio:
- **Liveness & Readiness**: `http://localhost:8084/q/health`
  ```bash
  curl http://localhost:8084/q/health
  ```

### 4. Métricas Prometheus
Consulta las métricas de rendimiento (latencia, aciertos de caché, conteo de errores, etc.):
- **Prometheus Metrics**: `http://localhost:8084/q/metrics`
  ```bash
  curl http://localhost:8084/q/metrics | grep aisa
  ```
