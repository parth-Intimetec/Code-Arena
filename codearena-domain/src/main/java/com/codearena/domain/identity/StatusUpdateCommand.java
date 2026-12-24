package com.codearena.domain.identity;

import com.codearena.contracts.identity.UserStatus;

public record StatusUpdateCommand(long targetUserId, UserStatus newStatus) {}
