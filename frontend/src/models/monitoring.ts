export interface MonitoringStatus {
  implementationStatus: string; enabled: boolean; executionAllowed: boolean; timerRegistered: boolean;
  disabledReason: string | null; evaluationPolicyVersion: string;
  trial: { state: string; timerRegistered: boolean; nextAt: string | null; endsAt: string | null;
    cyclesStarted: number; httpAttempts: number; weatherHttpAttempts: number; airHttpAttempts: number;
    snapshotRowsReserved: number; analysisRowsReserved: number; logRowsReserved: number;
    stopReason: string | null; active: boolean };
  lastCycle: null | { startedAt: string; finishedAt: string | null; status: string; selected: number;
    completed: number; reused: number; failed: number; httpAttempts: number; errorCode: string | null };
}
