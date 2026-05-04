package com.screentranslator.screen

import android.content.Context
import android.content.SharedPreferences
import android.util.Base64
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL

data class AiSettings(
    val apiKey: String,
    val baseUrl: String,
    val model: String,
    val targetLang: String,
)

data class MergedGroup(
    val text: String,
    val translated: String,
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
)

class AiProcessor(private val context: Context) {

    companion object {
        private const val TAG = "AiProcessor"
        private const val PREFS_NAME = "app_settings"
    }

    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getSettings(): AiSettings {
        return AiSettings(
            apiKey = prefs.getString("apiKey", "") ?: "",
            baseUrl = prefs.getString("baseUrl", "https://openrouter.ai/api/v1") ?: "https://openrouter.ai/api/v1",
            model = prefs.getString("model", "google/gemini-2.0-flash-001") ?: "google/gemini-2.0-flash-001",
            targetLang = prefs.getString("targetLang", "Thai") ?: "Thai",
        )
    }

    fun isConfigured(): Boolean {
        return getSettings().apiKey.isNotEmpty()
    }

    fun bitmapToBase64(bitmap: android.graphics.Bitmap): String {
        val stream = ByteArrayOutputStream()
        bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 80, stream)
        return Base64.encodeToString(stream.toByteArray(), Base64.NO_WRAP)
    }

    fun analyzeScreen(
        imageBase64: String,
        textBlocks: List<com.screentranslator.models.TextBlock>,
        settings: AiSettings,
        screenWidth: Int,
        screenHeight: Int
    ): List<MergedGroup> {
        val ocrContext = textBlocks.mapIndexed { i, b ->
            "[${i}] \"${b.text}\" at (${b.boundingBox.left},${b.boundingBox.top},${b.boundingBox.right},${b.boundingBox.bottom})"
        }.joinToString("\n")

        val prompt = """You are given a screenshot of a mobile app and OCR-detected text blocks with their bounding boxes.

Your tasks:
1. Group text blocks that belong to the same logical unit (same label, same sentence, same UI element, same paragraph) into single merged boxes.
2. Translate the merged text to ${settings.targetLang}.

Rules:
- Combine text into one string, preserving reading order
- Set bounding box to the union of all member boxes (smallest rect that contains all)
- Each group should be a coherent, self-contained piece of text
- Keep groups separate if they are clearly distinct UI elements or different pieces of content
- Preserve the original text exactly as OCR detected it in the "text" field
- Provide a natural, accurate translation in the "translated" field
- If the text is already in ${settings.targetLang}, the translation should be the same as the original
- If a text block is a brand name, product name, or proper noun that shouldn't be translated, keep it as-is

OCR text blocks detected:
$ocrContext

Return a JSON object with a "groups" array. Each group has "text" (original), "translated", and bounding box coordinates."""

        val baseUrl = settings.baseUrl.trimEnd('/')

        val schema = JSONObject().apply {
            put("type", "object")
            put("properties", JSONObject().apply {
                put("groups", JSONObject().apply {
                    put("type", "array")
                    put("items", JSONObject().apply {
                        put("type", "object")
                        put("properties", JSONObject().apply {
                            put("text", JSONObject().put("type", "string"))
                            put("translated", JSONObject().put("type", "string"))
                            put("left", JSONObject().put("type", "number"))
                            put("top", JSONObject().put("type", "number"))
                            put("right", JSONObject().put("type", "number"))
                            put("bottom", JSONObject().put("type", "number"))
                        })
                        put("required", JSONArray().apply {
                            put("text"); put("translated"); put("left"); put("top"); put("right"); put("bottom")
                        })
                        put("additionalProperties", false)
                    })
                })
            })
            put("required", JSONArray().apply { put("groups") })
            put("additionalProperties", false)
        }

        val body = JSONObject().apply {
            put("model", settings.model)
            put("messages", JSONArray().apply {
                put(JSONObject().apply {
                    put("role", "user")
                    put("content", JSONArray().apply {
                        put(JSONObject().apply {
                            put("type", "image_url")
                            put("image_url", JSONObject().apply {
                                put("url", "data:image/jpeg;base64,$imageBase64")
                            })
                        })
                        put(JSONObject().apply {
                            put("type", "text")
                            put("text", prompt)
                        })
                    })
                })
            })
            put("response_format", JSONObject().apply {
                put("type", "json_schema")
                put("json_schema", JSONObject().apply {
                    put("name", "translated_groups")
                    put("strict", true)
                    put("schema", schema)
                })
            })
        }

        Log.d(TAG, "Sending AI request to $baseUrl/chat/completions")

        val url = URL("$baseUrl/chat/completions")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Authorization", "Bearer ${settings.apiKey}")
            doOutput = true
            connectTimeout = 30000
            readTimeout = 60000
        }

        conn.outputStream.use { os ->
            os.write(body.toString().toByteArray(Charsets.UTF_8))
        }

        val responseCode = conn.responseCode
        val responseBody = if (responseCode == 200) {
            conn.inputStream.bufferedReader().readText()
        } else {
            val err = conn.errorStream?.bufferedReader()?.readText() ?: "Unknown error"
            throw Exception("API error $responseCode: $err")
        }

        conn.disconnect()

        val json = JSONObject(responseBody)
        val content = json
            .getJSONArray("choices")
            .getJSONObject(0)
            .getJSONObject("message")
            .getString("content")

        val parsed = JSONObject(content)
        val groupsArray = parsed.getJSONArray("groups")

        val groups = mutableListOf<MergedGroup>()
        for (i in 0 until groupsArray.length()) {
            val g = groupsArray.getJSONObject(i)
            groups.add(MergedGroup(
                text = g.getString("text"),
                translated = g.getString("translated"),
                left = Math.round(g.optDouble("left", g.optDouble("left", 0.0))).toInt(),
                top = Math.round(g.optDouble("top", 0.0)).toInt(),
                right = Math.round(g.optDouble("right", 0.0)).toInt(),
                bottom = Math.round(g.optDouble("bottom", 0.0)).toInt(),
            ))
        }

        Log.d(TAG, "AI returned ${groups.size} merged groups")
        return groups
    }
}
