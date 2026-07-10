import { Injectable, inject } from '@angular/core';
import { Subject, Observable, BehaviorSubject } from 'rxjs';
import { HttpClient } from '@angular/common/http';
import { environment } from '../../../environments/environment';

@Injectable({
  providedIn: 'root'
})
export class AudioCaptureService {
  private readonly http = inject(HttpClient);
  private readonly apiUrl = environment.apiUrl;

  private recognition: any;
  private mediaRecorder: MediaRecorder | null = null;
  private audioChunks: Blob[] = [];
  private isFallbackMode = false;

  private readonly isCapturingSubject = new BehaviorSubject<boolean>(false);
  readonly isCapturing$: Observable<boolean> = this.isCapturingSubject.asObservable();

  private readonly transcriptSubject = new Subject<{ text: string; isFinal: boolean }>();
  readonly transcript$: Observable<{ text: string; isFinal: boolean }> = this.transcriptSubject.asObservable();

  private readonly errorSubject = new Subject<string>();
  readonly error$: Observable<string> = this.errorSubject.asObservable();

  constructor() {
    this.initSpeechRecognition();
  }

  /**
   * Initializes SpeechRecognition API if supported by the browser.
   */
  private initSpeechRecognition(): void {
    const SpeechRecognition =
      (window as any).SpeechRecognition || (window as any).webkitSpeechRecognition;

    if (SpeechRecognition) {
      this.recognition = new SpeechRecognition();
      this.recognition.continuous = true;
      this.recognition.interimResults = true;
      this.recognition.lang = 'en-US'; // Interviewer is expected to speak in English

      this.recognition.onstart = () => {
        this.isCapturingSubject.next(true);
      };

      this.recognition.onresult = (event: any) => {
        let interimTranscript = '';
        let finalTranscript = '';

        for (let i = event.resultIndex; i < event.results.length; ++i) {
          const transcriptSegment = event.results[i][0].transcript;
          if (event.results[i].isFinal) {
            finalTranscript += transcriptSegment;
          } else {
            interimTranscript += transcriptSegment;
          }
        }

        if (finalTranscript) {
          this.transcriptSubject.next({ text: finalTranscript, isFinal: true });
        } else if (interimTranscript) {
          this.transcriptSubject.next({ text: interimTranscript, isFinal: false });
        }
      };

      this.recognition.onerror = (event: any) => {
        console.error('Speech recognition error:', event.error);
        this.errorSubject.next(`Error de reconocimiento de voz: ${event.error}`);
      };

      this.recognition.onend = () => {
        this.isCapturingSubject.next(false);
      };
    } else {
      console.warn('SpeechRecognition is not supported in this browser. Enabling MediaRecorder fallback.');
      this.isFallbackMode = true;
    }
  }

  /**
   * Starts capturing voice.
   */
  start(): void {
    if (this.isCapturingSubject.value) return;

    if (!this.isFallbackMode && this.recognition) {
      try {
        this.recognition.start();
      } catch (err: any) {
        console.error('Failed to start SpeechRecognition:', err);
        this.errorSubject.next('No se pudo iniciar el micrófono.');
      }
    } else {
      // Fallback: MediaRecorder local recording
      this.startMediaRecorderFallback();
    }
  }

  /**
   * Stops capturing voice.
   */
  stop(): void {
    if (!this.isCapturingSubject.value) return;

    if (!this.isFallbackMode && this.recognition) {
      this.recognition.stop();
    } else if (this.mediaRecorder) {
      this.mediaRecorder.stop();
    }
  }

  /**
   * MediaRecorder fallback capture.
   */
  private startMediaRecorderFallback(): void {
    navigator.mediaDevices.getUserMedia({ audio: true })
      .then(stream => {
        this.audioChunks = [];
        this.mediaRecorder = new MediaRecorder(stream);
        
        this.mediaRecorder.ondataavailable = (event: BlobEvent) => {
          if (event.data.size > 0) {
            this.audioChunks.push(event.data);
          }
        };

        this.mediaRecorder.onstart = () => {
          this.isCapturingSubject.next(true);
          this.transcriptSubject.next({
            text: '[Fallback: Grabando audio localmente...] Habla ahora...',
            isFinal: false
          });
        };

        this.mediaRecorder.onstop = () => {
          this.isCapturingSubject.next(false);
          const audioBlob = new Blob(this.audioChunks, { type: 'audio/webm' });
          
          this.transcriptSubject.next({
            text: '[Grabación de Fallback Completada]',
            isFinal: true
          });

          // Upload the fallback chunks to the server
          this.uploadAudioChunks(audioBlob);

          // Stop all audio tracks to release microphone
          stream.getTracks().forEach(track => track.stop());
        };

        this.mediaRecorder.start(1000); // Capture chunks every 1 second
      })
      .catch(err => {
        console.error('Fallback MediaRecorder permission error:', err);
        this.errorSubject.next('No se pudieron obtener permisos de micrófono para grabación local.');
      });
  }

  /**
   * Sends audio chunks to the orchestrator (fallback method).
   * Note: The orchestrator endpoint /api/interview/audio is currently a placeholder.
   */
  private uploadAudioChunks(audioBlob: Blob): void {
    const formData = new FormData();
    formData.append('audio', audioBlob, 'fallback_capture.webm');

    console.log('[Fallback STT] Subiendo blob de audio local de tamaño:', audioBlob.size);

    // POST endpoint placeholder (will fail with 404/500 if not implemented on orchestrator, which we log gracefully)
    this.http.post(`${this.apiUrl}/interview/audio-chunk`, formData)
      .subscribe({
        next: () => console.log('[Fallback STT] Audio subido correctamente al orquestador.'),
        error: (err) => console.warn('[Fallback STT] No se pudo subir el audio al orquestador (endpoint no implementado en backend):', err.message)
      });
  }

  /**
   * Returns if the browser is using SpeechRecognition fallback.
   */
  isFallbackEnabled(): boolean {
    return this.isFallbackMode;
  }
}
