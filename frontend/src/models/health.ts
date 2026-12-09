export interface SpringHealth {
  status: string;
  databaseStatus: 'NOT_CONNECTED' | 'NOT_CHECKED';
}

export interface AiHealth {
  status: string;
  providerConfigured: boolean;
}

export interface ApiError {
  code: string;
  message: string;
  requestId: string | null;
  details: unknown;
}
