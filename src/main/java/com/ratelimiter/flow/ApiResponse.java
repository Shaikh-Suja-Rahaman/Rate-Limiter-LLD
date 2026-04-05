package com.ratelimiter.flow;

public record ApiResponse<T>(int statusCode, T body, String message) {
}
