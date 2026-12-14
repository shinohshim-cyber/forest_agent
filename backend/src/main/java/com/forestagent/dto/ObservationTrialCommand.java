package com.forestagent.dto;

import java.time.Instant;

public record ObservationTrialCommand(long forestId, Instant startAt, Instant endAt, String trialReference) {}
