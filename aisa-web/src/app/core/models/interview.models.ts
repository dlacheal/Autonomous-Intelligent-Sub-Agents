export interface Question {
  id?: string;
  sessionId: string;
  pregunta: string;
  origen?: string;
}

export interface Translation {
  sessionId: string;
  translation: string;
}

export interface SuggestedAnswer {
  sessionId: string;
  answer: string;
  isStreaming: boolean;
  elapsedMs?: number;
  contextoCV?: string[];
}

export interface LogEntry {
  id: string;
  sessionId: string;
  pregunta: string;
  traduccion: string;
  respuestaSugerida: string;
  contextoCV?: string[];
  timestamp: number;
}

export interface TokenResponse {
  token: string;
  type: string;
  subject: string;
  role: string;
}

export interface RespuestaEvent {
  id: string;
  sessionId: string;
  respuesta: string;
  type: 'translation' | 'chunk' | 'done' | 'error';
  modelo?: string;
  origen?: string;
  timestamp: number;
  pregunta?: string;
}

export interface DirectConsultaResponse {
  id: string;
  sessionId: string;
  respuesta: string;
  type: string;
  modelo?: string;
  origen?: string;
  timestamp: number;
}

export interface AsyncConsultaResponse {
  status: string;
  id: string;
  sessionId: string;
  topic: string;
}

export interface QueuedQuestionResponse {
  sessionId: string;
  status: string;
  message: string;
}

export interface TraducirSoloResponse {
  original: string;
  traduccion: string;
  respuestaSugerida: string;
  sessionId: string;
}
