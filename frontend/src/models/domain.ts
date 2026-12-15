export type Profile = 'BALANCED' | 'PHYTONCIDE' | 'WEATHER' | 'AIR_QUALITY';
export interface Page<T> { items: T[]; page: number; size: number; total: number }
export interface Unavailable { status: 'UNAVAILABLE'; reason: string; isSample: boolean }
export interface Forest {
  id: string; name: string; address: string | null; latitude: number; longitude: number;
  operatingInfo: unknown; sourceUrl: string; sourceUpdatedAt: string | null; isSample: boolean;
}
export interface ForestDetail extends Forest {
  speciesVersion: string | null; speciesRatios: Record<string, number | null>;
  analysisRadiusM: number | null; speciesSourceUrl: string | null;
}
export interface Weather {
  id: string; forestId: string; validAt: string; issuedAt: string; fetchedAt: string;
  temperatureC: number | null; humidityPct: number | null; windMps: number | null;
  rainMm: number | null; rainProbabilityPct: number | null; source: string; locationCode: string; isSample: boolean;
}
export interface Air {
  id: string; forestId: string; stationName: string; observedAt: string; fetchedAt: string;
  pm10: number | null; pm25: number | null; source: string; isSample: boolean;
}
export type SavedFreshness = 'WITHIN_REFERENCE_AGE' | 'STALE' | 'UNKNOWN' | 'INVALID_TIME' | 'SAMPLE_NOT_CURRENT';
export interface SavedEnvironment {
  forestId: string; isSample: boolean; from: string; to: string; readAt: string;
  readMode: 'STORED_ONLY'; referencePolicyVersion: 'saved-env-view-v1'; latestProviderConfirmed: false;
  weather: {
    status: 'STORED' | 'MISSING'; reason: string | null; latestStoredIssuedAt: string | null;
    expectedIssuedAt: string | null; availableFrom: string | null; availableTo: string | null;
    freshness: SavedFreshness; issueAgeMinutes: number | null; locationCode: string | null;
    sourceUrl: string; truncated: boolean; slots: Weather[];
  };
  air: {
    status: 'STORED' | 'MISSING'; reason: string | null; freshness: SavedFreshness;
    observationAgeMinutes: number | null; stationName: string | null; sourceUrl: string; observation: Air | null;
  };
}
export interface Phytoncide {
  id: string | null; status: string; concentrationNgSm3: number | null; score: number | null;
  modelVersion: string; modelStatus: string; reason: string | null; sourceUrl: string;
  calculatedAt: string; isSample: boolean; warnings: string[];
}
export interface VisitScore { id: string | null; status: string; score: number | null; reason: string | null; profile: Profile; policyVersion: string; isSample: boolean }
export interface AnalysisSlot {
  forestId: string; validAt: string; weather: Weather | Unavailable; airObservation: Air | Unavailable;
  phytoncide: Phytoncide; visitScore: VisitScore; safetyStatus: string; warnings: string[];
}
export interface Conditions {
  departureArea: string | null; startDate: string | null; endDate: string | null;
  transportType: string | null; maxTravelMinutes: number | null; preferredTime: string | null; avoidRain: boolean | null; profile: Profile;
}
export interface Recommendation {
  rank: number; forestId: string; startAt: string; endAt: string; analysis: AnalysisSlot;
  travelMinutes: number | null; travelStatus: string; reason: string;
}
export interface ChatResponse {
  sessionId: string; messageId: string; requestId: string; intent: string; conditions: Conditions;
  answer: string; status: 'ANSWERED' | 'CLARIFICATION' | 'NO_MATCH' | 'PARTIAL';
  missingFields: string[]; recommendations: Recommendation[]; warnings: string[];
  evidence: { forest: Forest }[];
}
export interface ChatSession { id: string; title: string; isSample: boolean; createdAt: string; updatedAt: string }
export interface ChatMessage { id: string; role: 'USER' | 'ASSISTANT'; content: string; createdAt: string; metadata: unknown }
