import { Injectable } from '@angular/core';

@Injectable({
  providedIn: 'root'
})
export class SessionService {
  private readonly SESSION_ID_KEY = 'aisa_session_id';
  private readonly TOKEN_KEY = 'aisa_jwt_token';
  private readonly API_KEY_KEY = 'aisa_api_key';

  // Default API key matching the one configured in application.yaml for AIVA
  private readonly DEFAULT_API_KEY = 'aiva-secret-api-key-2026';

  constructor() {
    this.initSession();
  }

  /**
   * Initializes session ID if not already present.
   */
  private initSession(): void {
    if (!this.getSessionId()) {
      this.createNewSession();
    }
    if (!this.getApiKey()) {
      this.setApiKey(this.DEFAULT_API_KEY);
    }
  }

  /**
   * Generates and sets a new session ID.
   */
  createNewSession(): string {
    const newId = crypto.randomUUID();
    localStorage.setItem(this.SESSION_ID_KEY, newId);
    return newId;
  }

  /**
   * Gets the current session ID.
   */
  getSessionId(): string {
    return localStorage.getItem(this.SESSION_ID_KEY) || '';
  }

  /**
   * Sets a custom session ID.
   */
  setSessionId(sessionId: string): void {
    localStorage.setItem(this.SESSION_ID_KEY, sessionId.trim());
  }

  /**
   * Gets the current JWT auth token.
   */
  getToken(): string {
    return localStorage.getItem(this.TOKEN_KEY) || '';
  }

  /**
   * Sets the JWT auth token.
   */
  setToken(token: string): void {
    localStorage.setItem(this.TOKEN_KEY, token);
  }

  /**
   * Clears the JWT token.
   */
  clearToken(): void {
    localStorage.removeItem(this.TOKEN_KEY);
  }

  /**
   * Gets the current API Key.
   */
  getApiKey(): string {
    return localStorage.getItem(this.API_KEY_KEY) || this.DEFAULT_API_KEY;
  }

  /**
   * Sets the current API Key.
   */
  setApiKey(apiKey: string): void {
    localStorage.setItem(this.API_KEY_KEY, apiKey);
  }

  /**
   * Clears all session storage variables.
   */
  resetAll(): void {
    localStorage.removeItem(this.SESSION_ID_KEY);
    localStorage.removeItem(this.TOKEN_KEY);
    localStorage.removeItem(this.API_KEY_KEY);
    this.initSession();
  }
}
