import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpHeaders } from '@angular/common/http';
import { Observable, tap } from 'rxjs';
import { environment } from '../../../environments/environment';
import { SessionService } from './session.service';
import {
  TokenResponse,
  DirectConsultaResponse,
  AsyncConsultaResponse,
  QueuedQuestionResponse,
  TraducirSoloResponse
} from '../models/interview.models';

@Injectable({
  providedIn: 'root'
})
export class OrchestratorService {
  private readonly http = inject(HttpClient);
  private readonly sessionService = inject(SessionService);
  private readonly apiUrl = environment.apiUrl; // e.g. '/api'

  /**
   * Helper to build HTTP headers with JWT token.
   */
  private getHeaders(): HttpHeaders {
    let headers = new HttpHeaders({
      'Content-Type': 'application/json'
    });
    const token = this.sessionService.getToken();
    if (token) {
      headers = headers.set('Authorization', `Bearer ${token}`);
    }
    return headers;
  }

  /**
   * Obtains a JWT Token using the client API Key and stores it.
   */
  login(apiKey?: string, origen = 'web'): Observable<TokenResponse> {
    const key = apiKey || this.sessionService.getApiKey();
    return this.http.post<TokenResponse>(`${this.apiUrl}/auth/token`, {
      apiKey: key,
      origen
    }).pipe(
      tap(res => {
        if (res && res.token) {
          this.sessionService.setToken(res.token);
          this.sessionService.setApiKey(key);
        }
      })
    );
  }

  /**
   * Health check of the orchestrator service.
   */
  getHealth(): Observable<{ status: string; service: string; version: string }> {
    return this.http.get<{ status: string; service: string; version: string }>(
      `${this.apiUrl}/aisa/health`
    );
  }

  /**
   * Health check of the interview module.
   */
  getInterviewHealth(): Observable<{ status: string; service: string; motor: string }> {
    return this.http.get<{ status: string; service: string; motor: string }>(
      `${this.apiUrl}/interview/health`
    );
  }

  /**
   * Direct query (synchronous response from Ollama).
   */
  consulta(mensaje: string, origen = 'web'): Observable<DirectConsultaResponse> {
    const sessionId = this.sessionService.getSessionId();
    return this.http.post<DirectConsultaResponse>(
      `${this.apiUrl}/aisa/consulta`,
      { mensaje, sessionId, origen },
      { headers: this.getHeaders() }
    );
  }

  /**
   * Asynchronous query via Kafka.
   */
  consultaAsync(mensaje: string, origen = 'web'): Observable<AsyncConsultaResponse> {
    return this.http.post<AsyncConsultaResponse>(
      `${this.apiUrl}/aisa/consulta/async`,
      { mensaje, sessionId: this.sessionService.getSessionId(), origen },
      { headers: this.getHeaders() }
    );
  }

  /**
   * Send a question to the interview client (async via Kafka, triggers SSE stream).
   */
  enviarPregunta(pregunta: string, origen = 'web'): Observable<QueuedQuestionResponse> {
    return this.http.post<QueuedQuestionResponse>(
      `${this.apiUrl}/interview/pregunta`,
      { pregunta, sessionId: this.sessionService.getSessionId(), origen },
      { headers: this.getHeaders() }
    );
  }

  /**
   * Simple translate endpoint (blocks and waits for answer from Kafka).
   */
  traducir(texto: string): Observable<TraducirSoloResponse> {
    return this.http.post<TraducirSoloResponse>(
      `${this.apiUrl}/interview/traducir`,
      { texto },
      { headers: this.getHeaders() }
    );
  }
}
