package com.example.ai

class OpenRouterRequestException(
    val model: String,
    val statusCode: Int,
    val responseBody: String
) : Exception(
    "OpenRouter request for model $model failed with HTTP $statusCode"
)
