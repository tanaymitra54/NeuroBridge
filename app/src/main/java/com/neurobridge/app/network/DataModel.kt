package com.neurobridge.app.network

import com.google.gson.annotations.SerializedName

// --- Request Data Classes ---

data class OpenRouterRequest(
    val model: String,
    val messages: List<RequestMessage>
)

data class RequestMessage(
    val role: String,
    val content: List<ContentPart>
)

sealed class ContentPart {
    abstract val type: String
}

data class TextContentPart(
    val text: String,
    override val type: String = "text"
) : ContentPart()

data class ImageContentPart(
    @SerializedName("image_url")
    val imageUrl: ImageUrl,
    override val type: String = "image_url"
) : ContentPart()

data class ImageUrl(
    val url: String
)

// --- Response Data Classes ---

data class OpenRouterResponse(
    val id: String,
    val choices: List<Choice>
)

data class Choice(
    val message: ResponseMessage
)

data class ResponseMessage(
    val role: String,
    val content: String
)
