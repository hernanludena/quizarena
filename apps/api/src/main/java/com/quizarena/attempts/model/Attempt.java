package com.quizarena.attempts.model;
public record Attempt(String id, String setId, String version, long startedAt, long expiresAt, String status, Integer correct, Integer total, Long durationMs) {}
