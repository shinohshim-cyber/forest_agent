export interface MonitoringStatus {
  implementationStatus: string; enabled: boolean; executionAllowed: boolean; timerRegistered: boolean;
  disabledReason: string; evaluationPolicyVersion: string;
  lastCycle: null | { startedAt: string; finishedAt: string | null; status: string; selected: number;
    completed: number; reused: number; failed: number; httpAttempts: number; errorCode: string | null };
}
