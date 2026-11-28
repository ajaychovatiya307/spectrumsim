package com.spectrumsim.dto;

import java.time.Instant;

/**
 * Standard error body returned by every failed API call.
 *
 * <pre>
 * {
 *   "timestamp": "2026-11-29T10:15:30Z",
 *   "status": 404,
 *   "error": "Not Found",
 *   "message": "Project 42 not found",
 *   "path": "/api/v1/projects/42"
 * }
 * </pre>
 *
 * @param timestamp when the error happened (UTC)
 * @param status    HTTP status code
 * @param error     HTTP status reason phrase
 * @param message   human-readable explanation, safe to show to the client
 * @param path      request path that caused the error
 */
public record ErrorResponse(Instant timestamp, int status, String error, String message, String path) {
}
