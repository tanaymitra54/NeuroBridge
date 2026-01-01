package com.neurobridge.app

import android.graphics.Bitmap
import android.util.Base64
import com.neurobridge.app.network.ContentPart
import com.neurobridge.app.network.ImageContentPart
import com.neurobridge.app.network.ImageUrl
import com.neurobridge.app.network.OpenRouterRequest
import com.neurobridge.app.network.RequestMessage
import com.neurobridge.app.network.RetrofitClient
import com.neurobridge.app.network.TextContentPart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

class AiManager(private val apiKey: String) {

    /**
     * Get a description of the scene from a base64 encoded image.
     */
    suspend fun getDescription(base64Image: String): String {
        return withContext(Dispatchers.IO) {
            try {
                val request = OpenRouterRequest(
                    model = "xiaomi/mimo-v2-flash:free",
                    messages = listOf(
                        RequestMessage(
                            role = "user",
                            content = listOf(
                                TextContentPart("Describe the scene in front of you."),
                                ImageContentPart(ImageUrl("data:image/jpeg;base64,$base64Image"))
                            )
                        )
                    )
                )

                val response = RetrofitClient.instance.getChatCompletion(
                    apiKey = "Bearer $apiKey",
                    referer = "com.neurobridge.app",
                    request = request
                )
                response.choices.firstOrNull()?.message?.content ?: "No description available."
            } catch (e: Exception) {
                e.printStackTrace()
                "Error: ${e.message}"
            }
        }
    }

    /**
     * Convert a bitmap to a base64 string.
     */
    fun bitmapToBase64(bitmap: Bitmap): String {
        val byteArrayOutputStream = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 80, byteArrayOutputStream)
        val byteArray = byteArrayOutputStream.toByteArray()
        return Base64.encodeToString(byteArray, Base64.DEFAULT)
    }
}
