import { Injectable, inject, signal, effect, DestroyRef } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { retry, timer } from 'rxjs';
import { AudioCaptureService } from './audio-capture.service';
import { OrchestratorService } from './orchestrator.service';
import { SseStreamService } from './sse-stream.service';
import { SessionService } from './session.service';
import { LogEntry, RespuestaEvent } from '../models/interview.models';

@Injectable({
  providedIn: 'root'
})
export class InterviewStateService {
  private readonly audioCaptureService = inject(AudioCaptureService);
  private readonly orchestratorService = inject(OrchestratorService);
  private readonly sseStreamService = inject(SseStreamService);
  private readonly sessionService = inject(SessionService);
  private readonly destroyRef = inject(DestroyRef);
  private passiveSubscription?: any;

  // --- Angular Signals for state ---
  readonly isCapturing = signal<boolean>(false);
  readonly isProcessing = signal<boolean>(false);
  readonly liveTranscript = signal<string>('');
  readonly currentQuestion = signal<string>('');
  readonly currentTranslation = signal<string>('');
  readonly currentSuggestedAnswer = signal<string>('');
  readonly isServiceHealthy = signal<boolean>(true);
  readonly logs = signal<LogEntry[]>([]);

  constructor() {
    this.setupAudioListeners();
    this.checkBackendHealth();
    this.addSystemLog('Sistema AISA inicializado. Listo para recibir preguntas en inglés.');
  }

  /**
   * Periodically check backend health
   */
  checkBackendHealth(): void {
    this.orchestratorService.getHealth().subscribe({
      next: (res) => {
        if (res && res.status === 'UP') {
          this.isServiceHealthy.set(true);
          this.addSystemLog('Conexión con el Orquestador: OK.');
          
          // Request JWT token using key on startup to ensure we are authenticated
          this.orchestratorService.login().subscribe({
            next: () => {
              this.addSystemLog('Autenticación JWT exitosa.');
              this.startPassiveListener();
            },
            error: (err) => this.addSystemLog(`Autenticación fallida: ${err.message}`)
          });
        }
      },
      error: (err) => {
        this.isServiceHealthy.set(false);
        this.addSystemLog(`Orquestador inaccesible: ${err.message}`);
      }
    });
  }

  /**
   * Bind events from the AudioCaptureService
   */
  private setupAudioListeners(): void {
    // Microphone capture status
    this.audioCaptureService.isCapturing$
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe(capturing => {
        this.isCapturing.set(capturing);
        if (capturing) {
          this.addSystemLog('Captura activa: Escuchando...');
          this.stopPassiveListener();
        } else {
          this.addSystemLog('Captura inactiva.');
          this.startPassiveListener();
        }
      });

    // Transcript results (interim & final)
    this.audioCaptureService.transcript$
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe(result => {
        if (result.isFinal) {
          this.liveTranscript.set('');
          const cleanText = result.text.trim();
          if (cleanText) {
            this.currentQuestion.set(cleanText);
            this.processQuestion(cleanText);
          }
        } else {
          this.liveTranscript.set(result.text);
        }
      });

    // Capture error events
    this.audioCaptureService.error$
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe(errMsg => {
        this.addSystemLog(`[STT ERROR] ${errMsg}`);
      });
  }

  /**
   * Triggers SpeechRecognition capture
   */
  toggleCapture(): void {
    if (this.isCapturing()) {
      this.audioCaptureService.stop();
    } else {
      this.currentQuestion.set('');
      this.currentTranslation.set('');
      this.currentSuggestedAnswer.set('');
      this.audioCaptureService.start();
    }
  }

  /**
   * Processes the question by invoking the SSE stream
   */
  processQuestion(questionText: string): void {
    this.stopPassiveListener();

    this.isProcessing.set(true);
    this.currentTranslation.set('');
    this.currentSuggestedAnswer.set('');
    this.addSystemLog(`Pregunta Final: "${questionText}"`);
    this.addSystemLog('Iniciando procesamiento bilingüe (SSE)...');

    // Subscribe to SSE stream with automatic reconnection logic (QA-verified)
    this.sseStreamService.getInterviewStream(questionText)
      .pipe(
        retry({
          count: 3,
          delay: (error, retryCount) => {
            this.addSystemLog(`[Reconexión] Intento ${retryCount}/3 de restablecer stream SSE...`);
            return timer(2000);
          }
        }),
        takeUntilDestroyed(this.destroyRef)
      )
      .subscribe({
        next: (event: RespuestaEvent) => {
          if (event.type === 'translation') {
            this.currentTranslation.set(event.respuesta);
            this.addSystemLog(`[Traducción ES] ${event.respuesta}`);
          } else if (event.type === 'chunk') {
            this.currentSuggestedAnswer.update(val => val + event.respuesta);
          }
        },
        error: (err) => {
          this.isProcessing.set(false);
          this.addSystemLog(`[Procesamiento Fallido] ${err.message}`);
          this.startPassiveListener(); // Re-activar escucha pasiva
        },
        complete: () => {
          this.isProcessing.set(false);
          this.addSystemLog('Flujo SSE finalizado con éxito.');
          this.saveToLogs();
          this.startPassiveListener(); // Re-activar escucha pasiva
        }
      });
  }

  /**
   * Submits a manual text question
   */
  submitManualQuestion(text: string): void {
    const cleanText = text.trim();
    if (cleanText) {
      this.currentQuestion.set(cleanText);
      this.processQuestion(cleanText);
    }
  }

  /**
   * Appends a log entry to the terminal display list
   */
  addSystemLog(message: string): void {
    const timestamp = Date.now();
    const newLog: LogEntry = {
      id: crypto.randomUUID(),
      sessionId: this.sessionService.getSessionId(),
      pregunta: '',
      traduccion: '',
      respuestaSugerida: `[${new Date(timestamp).toLocaleTimeString()}] ${message}`,
      timestamp
    };

    this.logs.update(current => {
      // Keep last 100 log entries (circular queue)
      const nextLogs = [...current, newLog];
      if (nextLogs.length > 100) {
        nextLogs.shift();
      }
      return nextLogs;
    });
  }

  /**
   * Saves the complete transaction turn to log list
   */
  private saveToLogs(): void {
    const timestamp = Date.now();
    const entry: LogEntry = {
      id: crypto.randomUUID(),
      sessionId: this.sessionService.getSessionId(),
      pregunta: this.currentQuestion(),
      traduccion: this.currentTranslation(),
      respuestaSugerida: this.currentSuggestedAnswer(),
      timestamp
    };

    this.logs.update(current => {
      const nextLogs = [...current, entry];
      if (nextLogs.length > 100) {
        nextLogs.shift();
      }
      return nextLogs;
    });
  }

  /**
   * Resets active session ID and clears logs/state
   */
  resetSession(): void {
    this.stopPassiveListener();
    this.sessionService.resetAll();
    this.currentQuestion.set('');
    this.currentTranslation.set('');
    this.currentSuggestedAnswer.set('');
    this.liveTranscript.set('');
    this.isProcessing.set(false);
    this.logs.set([]);
    this.addSystemLog(`Sesión reiniciada. Nuevo SessionID generado.`);
    this.checkBackendHealth();
  }

  /**
   * Updates session ID manually and restarts passive listener.
   */
  updateSessionId(newId: string): void {
    const cleanId = newId.trim();
    if (cleanId && cleanId !== this.sessionService.getSessionId()) {
      this.stopPassiveListener();
      this.sessionService.setSessionId(cleanId);
      this.currentQuestion.set('');
      this.currentTranslation.set('');
      this.currentSuggestedAnswer.set('');
      this.liveTranscript.set('');
      this.isProcessing.set(false);
      this.logs.set([]);
      this.addSystemLog(`ID de Sesión cambiado a: "${cleanId}"`);
      this.checkBackendHealth(); // Recheck health and connect passive stream
    }
  }

  /**
   * Inicia la escucha pasiva del stream SSE para sincronización en tiempo real.
   * Útil para capturar preguntas y sugerencias generadas desde el cliente Android.
   */
  startPassiveListener(): void {
    if (this.isCapturing() || this.isProcessing() || !this.sessionService.getToken()) {
      return;
    }

    if (this.passiveSubscription) {
      this.passiveSubscription.unsubscribe();
    }

    this.passiveSubscription = this.sseStreamService.getPassiveStream()
      .pipe(
        retry({
          count: 9999, // Intentos indefinidos para mantener la escucha activa
          delay: (error, retryCount) => {
            if (error && error.message && error.message.includes('403')) {
              this.addSystemLog(`[Escucha Pasiva] Error 403 (Prohibido). Asegúrate de reconstruir el orquestador en la máquina Fedora ejecutando 'docker compose up --build -d' para activar el endpoint de sincronización.`);
            } else {
              this.addSystemLog(`[Escucha Pasiva] Conexión perdida: ${error.message || error}. Reintentando en 3s (intento ${retryCount})...`);
            }
            return timer(3000);
          }
        }),
        takeUntilDestroyed(this.destroyRef)
      )
      .subscribe({
        next: (event: RespuestaEvent) => {
          this.isProcessing.set(true);

          if (event.type === 'translation') {
            if (event.pregunta) {
              this.currentQuestion.set(event.pregunta);
              this.addSystemLog(`[Captura Externa - Android] Pregunta: "${event.pregunta}"`);
            }
            this.currentTranslation.set(event.respuesta);
            this.currentSuggestedAnswer.set('');
          } else if (event.type === 'chunk') {
            this.currentSuggestedAnswer.update(val => val + event.respuesta);
          }
        },
        error: (err) => {
          this.isProcessing.set(false);
          this.addSystemLog(`[Escucha Pasiva] Error crítico: ${err.message}.`);
        },
        complete: () => {
          this.isProcessing.set(false);
          this.saveToLogs();
          this.addSystemLog('[Escucha Pasiva] Transmisión de respuesta completada.');
          // Auto-reiniciar la escucha pasiva para la siguiente pregunta
          this.startPassiveListener();
        }
      });
  }

  stopPassiveListener(): void {
    if (this.passiveSubscription) {
      this.passiveSubscription.unsubscribe();
      this.passiveSubscription = undefined;
      this.addSystemLog('Escucha pasiva de eventos externos detenida.');
    }
  }
}
