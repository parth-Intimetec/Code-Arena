package com.codearena.backend.web;

import com.codearena.contracts.identity.UserProfileResponse;

record CookieAuthSessionResponse(
        String tokenType, long accessTokenExpiresInSeconds, UserProfileResponse user) {}
