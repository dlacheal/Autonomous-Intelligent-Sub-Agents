# AISA Agent SDK

`aisa-agent-sdk` es el kit de desarrollo de software (SDK) oficial para la creación de sub-agentes autónomos inteligentes dentro del ecosistema **AISA V2**. Basado en **Quarkus** (el framework Java supersónico y subatómico), proporciona abstracciones, servicios y utilidades estandarizadas para acelerar la integración de agentes con capacidades de comunicación event-driven (Kafka), persistencia en memoria (Redis), telemetría, seguridad avanzada y trazabilidad distribuida.

---

## 🛠️ Arquitectura y Componentes Clave

El SDK se compone de varios módulos diseñados para interactuar de forma reactiva y no bloqueante. A continuación se detalla su arquitectura base:

```mermaid
graph TD
    SubAgent[Sub-Agente Personalizado] -->|Extiende| BaseAgent[BaseAisaAgent]
    BaseAgent -->|Inyecta| Identity[AgentIdentityProvider]
    BaseAgent -->|Inyecta| Memory[AgentMemoryService (Redis)]
    BaseAgent -->|Inyecta| Metrics[AgentMetricsService (Micrometer)]
    BaseAgent -->|Inyecta| Heartbeat[AgentHeartbeatService (Kafka)]
    BaseAgent -->|Inyecta| Security[AgentSecurityPolicy]
    
    Security -->|Usa| InjectionDetector[PromptInjectionDetector]
    Tracing[CorrelationContext & TracingFilter] -.->|Propaga Headers| HTTP[JAX-RS / REST]
    Tracing -.->|Propaga Headers| Kafka[Apache Kafka]
```

### 1. Agente Base (`com.aisa.sdk.base.BaseAisaAgent`)
Clase abstracta que sirve como cimiento para todos los sub-agentes de la red AISA. Al extenderla, el agente hereda automáticamente los servicios de ciclo de vida e inyección de dependencias CDI.

> [!IMPORTANT]  
> Asegúrate de extender `com.aisa.sdk.base.BaseAisaAgent` y no la clase de health check del mismo nombre ubicada en el paquete raíz `com.aisa.sdk`.

### 2. Gestión de Identidad y Capacidades
- **`AgentIdentity`**: Registro inmutable (`record`) que encapsula la metadata del agente: `agentId`, `name`, `version`, `type` y `capabilities`.
- **`DefaultAgentIdentityProvider`**: Carga dinámicamente las propiedades de configuración prefijadas con `aisa.agent.*`.
- **Endpoint `/agent/capabilities`**: Expone automáticamente en formato JSON el nombre del agente y sus capacidades operativas a los orquestadores externos.

### 3. Monitoreo y Heartbeats (`com.aisa.sdk.heartbeat`)
El servicio `AgentHeartbeatService` emite de forma asíncrona y periódica (por defecto cada 30 segundos) un evento `HeartbeatEvent` hacia el tópico de Kafka `aisa.agent.heartbeat`.
El heartbeat incluye telemetría en tiempo real:
- Estado del agente (`UP`, `DOWN`).
- Estimación de latencia de operaciones en milisegundos.
- Uso de memoria Heap en MB.
- Uso de CPU de la máquina/proceso (obtenido a través de Micrometer o `OperatingSystemMXBean`).

### 4. Memoria Episódica (`com.aisa.sdk.memory`)
Proporciona persistencia conversacional estructurada a través de Redis:
- **`AgentMemoryService`**: Permite guardar (`save`), recuperar (`retrieve`), limpiar (`clear`) y truncar (`truncate`) el historial de mensajes de una sesión.
- **`MemoryEntry`**: Estructura de datos inmutable que almacena el rol (user, assistant, system), contenido textual y timestamp del mensaje.

### 5. Métricas y Telemetría (`com.aisa.sdk.metrics`)
Integración nativa con Micrometer y Prometheus para la exposición automatizada de métricas operacionales:
- `aisa_agent_requests_total`: Contador del total de peticiones procesadas.
- `aisa_agent_errors_total`: Contador de fallos o excepciones durante el procesamiento.
- `aisa_agent_cache_hits`: Contador de aciertos en la caché.
- `aisa_agent_latency`: Distribución de latencia y tiempos de procesamiento.

### 6. Seguridad y Postura OWASP (`com.aisa.sdk.security`)
Implementación de controles de seguridad alineados con las directrices de seguridad de OWASP para Aplicaciones LLM:
- **Validación de Sesión**: Restringe las sesiones a caracteres alfanuméricos y guiones (`^[a-zA-Z0-9\-_]+$`).
- **Detección de Abuso de Herramientas (LLM07)**: Filtra comandos peligrosos del sistema (ej. `sudo`, `rm -rf`, `chmod`).
- **Saneamiento de Payloads**: Remueve etiquetas `<script>` y neutraliza inyecciones XSS.
- **Detector de Inyecciones de Prompts (LLM01)**: Emplea reglas regex para detectar patrones de jailbreak como *"ignore previous instructions"*, *"override system"*, entre otros.

### 7. Trazabilidad y Correlación Distribuida (`com.aisa.sdk.tracing`)
- **`CorrelationContext`**: Propaga IDs de correlación (`x-correlation-id`), sesión (`x-session-id`) y traza (`x-trace-id`) utilizando almacenamiento local de hilo (`ThreadLocal`).
- Soporta lectura y escritura automatizada de encabezados de Kafka para asegurar la correlación asíncrona de punta a punta.
- **`TracingFilter`**: Filtro HTTP reactivo (JAX-RS) que propaga de forma transparente los encabezados de traza en peticiones REST.

---

## 🚀 Guía de Integración Rápida

Para implementar un nuevo sub-agente utilizando el SDK:

### 1. Añadir Dependencia
Si el SDK ya se encuentra en tu repositorio local o corporativo, agrega la dependencia en tu `pom.xml`:
```xml
<dependency>
    <groupId>com.aisa</groupId>
    <artifactId>aisa-agent-sdk</artifactId>
    <version>1.0.0</version>
</dependency>
```

### 2. Crear tu Agente
Crea una clase que extienda `BaseAisaAgent` y define el método `process` de forma reactiva:

```java
package com.aisa.agent;

import com.aisa.sdk.base.BaseAisaAgent;
import com.aisa.sdk.event.AgentEvent;
import com.aisa.sdk.event.TranslationEvent;
import io.smallrye.mutiny.Uni;
import jakarta.enterprise.context.ApplicationScoped;

@ApplicationScoped
public class MyCustomAgent extends BaseAisaAgent {

    @Override
    public Uni<Void> process(AgentEvent event) {
        return Uni.createFrom().item(event)
            .invoke(evt -> {
                // 1. Validar entrada (Seguridad)
                if (evt instanceof TranslationEvent translation) {
                    security.validateInput(translation.getPreguntaOriginal(), translation.getSessionId());
                    
                    // 2. Registrar métrica
                    metrics.incrementRequests();
                    
                    // 3. Procesar lógica principal
                    System.out.println("Procesando pregunta: " + translation.getPreguntaOriginal());
                }
            })
            .onFailure().invoke(err -> metrics.incrementErrors())
            .replaceWithVoid();
    }
}
```

---

## ⚙️ Configuración (application.yml)

El SDK provee configuraciones por defecto que pueden ser personalizadas en el archivo `application.yml` de la aplicación destino:

```yaml
aisa:
  agent:
    id: "mi-agente-id"            # ID único del sub-agente
    name: "mi-agente-servicio"    # Nombre descriptivo
    version: "1.0.0"              # Versión del software
    type: "translation"           # Tipo de agente
    capabilities:                 # Lista de capacidades expuestas
      - "translate:es-en"
      - "sentiment-analysis"

kafka:
  bootstrap:
    servers: "127.0.0.1:9092"     # Servidor Kafka

redis:
  hosts: "redis://127.0.0.1:6379" # Servidor Redis
```

---

## 💻 Desarrollo Local y Pruebas

### Prerrequisitos
- **Java 21**
- **Maven 3.9+**

### Ejecución en Modo Desarrollo
Para iniciar Quarkus en modo Live Coding:
```shell
./mvnw quarkus:dev
```

### Ejecutar Pruebas Unitarias e Integración
```shell
./mvnw clean test
```

### Compilar y Empaquetar
Para empaquetar el SDK en un JAR estándar:
```shell
./mvnw package
```

Para generar un binario nativo (requiere GraalVM o Docker):
```shell
./mvnw package -Dnative
```
