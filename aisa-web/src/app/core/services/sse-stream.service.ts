import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { SessionService } from './session.service';
import { RespuestaEvent } from '../models/interview.models';

@Injectable({
  providedIn: 'root'
})
export class SseStreamService {
  private readonly sessionService = inject(SessionService);
  private readonly apiUrl = environment.apiUrl;

  /**
   * Consumes SSE from the POST endpoint /api/interview/pregunta/stream
   * and wraps it inside an RxJS Observable.
   * 
   * @param pregunta The interviewer's question in English.
   * @param origen The client origin (default 'web').
   */
  getInterviewStream(pregunta: string, origen = 'web'): Observable<RespuestaEvent> {
    return new Observable<RespuestaEvent>(observer => {
      const abortController = new AbortController();
      const sessionId = this.sessionService.getSessionId();
      const token = this.sessionService.getToken();

      const headers: Record<string, string> = {
        'Content-Type': 'application/json'
      };
      if (token) {
        headers['Authorization'] = `Bearer ${token}`;
      }

      fetch(`${this.apiUrl}/interview/pregunta/stream`, {
        method: 'POST',
        headers,
        body: JSON.stringify({ pregunta, sessionId, origen }),
        signal: abortController.signal
      })
      .then(async response => {
        if (!response.ok) {
          throw new Error(`SSE request failed: ${response.statusText} (${response.status})`);
        }

        const reader = response.body?.getReader();
        if (!reader) {
          throw new Error('ReadableStream is not supported by the browser.');
        }

        const decoder = new TextDecoder('utf-8');
        let buffer = '';

        while (true) {
          const { value, done } = await reader.read();
          if (done) {
            break;
          }

          buffer += decoder.decode(value, { stream: true });
          
          // Split events by standard double-newline separator
          const parts = buffer.split('\n\n');
          // Keep the last segment in the buffer in case it is incomplete
          buffer = parts.pop() || '';

          for (const part of parts) {
            const trimmed = part.trim();
            if (trimmed) {
              const event = this.parseSseBlock(trimmed);
              if (event) {
                observer.next(event);

                // Auto-complete or auto-error based on event types
                if (event.type === 'done') {
                  observer.complete();
                  return;
                } else if (event.type === 'error') {
                  observer.error(new Error(event.respuesta || 'Unknown SSE Error'));
                  return;
                }
              }
            }
          }
        }
        observer.complete();
      })
      .catch(error => {
        // If the error was an intentional abort, ignore it
        if (error.name !== 'AbortError') {
          observer.error(error);
        }
      });

      // Cleanup logic on unsubscribe: Aborts the active connection
      return () => {
        abortController.abort();
      };
    });
  }

  /**
   * Passive stream connection (GET request) to receive events on the active session ID.
   */
  getPassiveStream(): Observable<RespuestaEvent> {
    return new Observable<RespuestaEvent>(observer => {
      const abortController = new AbortController();
      const sessionId = this.sessionService.getSessionId();
      const token = this.sessionService.getToken();

      const headers: Record<string, string> = {
        'Accept': 'text/event-stream'
      };
      if (token) {
        headers['Authorization'] = `Bearer ${token}`;
      }

      fetch(`${this.apiUrl}/interview/stream/${sessionId}`, {
        method: 'GET',
        headers,
        signal: abortController.signal
      })
      .then(async response => {
        if (!response.ok) {
          throw new Error(`Passive stream failed: ${response.statusText} (${response.status})`);
        }

        const reader = response.body?.getReader();
        if (!reader) {
          throw new Error('ReadableStream is not supported.');
        }

        const decoder = new TextDecoder('utf-8');
        let buffer = '';

        while (true) {
          const { value, done } = await reader.read();
          if (done) {
            break;
          }

          buffer += decoder.decode(value, { stream: true });
          const parts = buffer.split('\n\n');
          buffer = parts.pop() || '';

          for (const part of parts) {
            const trimmed = part.trim();
            if (trimmed) {
              const event = this.parseSseBlock(trimmed);
              if (event) {
                observer.next(event);
                if (event.type === 'done') {
                  observer.complete();
                  return;
                } else if (event.type === 'error') {
                  observer.error(new Error(event.respuesta || 'SSE Error'));
                  return;
                }
              }
            }
          }
        }
        observer.complete();
      })
      .catch(error => {
        if (error.name !== 'AbortError') {
          observer.error(error);
        }
      });

      return () => {
        abortController.abort();
      };
    });
  }

  /**
   * Helper to parse a single SSE event block.
   */
  private parseSseBlock(block: string): RespuestaEvent | null {
    const lines = block.split('\n');
    let eventName = 'message';
    let rawData = '';

    for (const line of lines) {
      if (line.startsWith('event:')) {
        eventName = line.substring(6).trim();
      } else if (line.startsWith('data:')) {
        rawData = line.substring(5).trim();
      }
    }

    try {
      // Parse the JSON data payload from the event
      const parsedData = JSON.parse(rawData);

      // Map raw data elements to the RespuestaEvent model
      let responseContent = '';
      let preguntaText = '';
      if (eventName === 'translation') {
        responseContent = parsedData.translation || '';
        preguntaText = parsedData.pregunta || '';
      } else if (eventName === 'chunk') {
        responseContent = parsedData.chunk || '';
      } else if (eventName === 'error') {
        responseContent = parsedData.error || '';
      } else if (eventName === 'done') {
        responseContent = parsedData.elapsedMs ? `${parsedData.elapsedMs}ms` : '';
      }

      return {
        id: crypto.randomUUID(),
        sessionId: this.sessionService.getSessionId(),
        respuesta: responseContent,
        type: eventName as 'translation' | 'chunk' | 'done' | 'error',
        timestamp: Date.now(),
        pregunta: preguntaText || undefined
      };
    } catch (e) {
      // Fallback for non-JSON or malformed data
      return {
        id: crypto.randomUUID(),
        sessionId: this.sessionService.getSessionId(),
        respuesta: rawData,
        type: eventName as 'translation' | 'chunk' | 'done' | 'error',
        timestamp: Date.now()
      };
    }
  }
}
