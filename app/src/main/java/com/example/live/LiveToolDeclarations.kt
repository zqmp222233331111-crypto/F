package com.example.live

import org.json.JSONArray
import org.json.JSONObject

/**
 * Builds Gemini Live API tool declarations for live companion interactions:
 * web_search, change_ayesha_outfit, set_ayesha_emotion, and optional memory tools.
 */
object LiveToolDeclarations {

    fun expectedFunctionToolNames(
        includeMemoryTools: Boolean
    ): List<String> = buildList {
        add("web_search")
        add("change_ayesha_outfit")
        add("set_ayesha_emotion")
        if (includeMemoryTools) {
            add("save_memory")
            add("delete_memory")
        }
    }

    fun buildToolsArray(
        includeMemoryTools: Boolean
    ): JSONArray {
        val toolsArray = JSONArray()
        val functionDeclarations = JSONArray()

        functionDeclarations.put(
            fn(
                name = "web_search",
                description = "Search Google live for real-time facts: today's news, weather, live sports/cricket scores, product prices, movies, or recent events.",
                properties = mapOf(
                    "query" to prop("STRING", "Clear search query in Bengali or English")
                ),
                required = listOf("query")
            )
        )

        functionDeclarations.put(
            fn(
                name = "change_ayesha_outfit",
                description = "Change Ayesha's visible dress/outfit right now ONLY when the user requests another dress, mentions a color/saree/top/jacket/bow, or dislikes the current outfit. Never switch dresses unprompted.",
                properties = mapOf(
                    "outfit_id" to prop(
                        "STRING",
                        "One of: white_floral, yellow, black_heart, red_rose, maroon_top, pink_saree, blue_saree, blue_saree_cheek, black_red_dupatta, red_bindi_saree, black_white_floral, magenta_halter_saree, purple_cheek_saree, olive_gold_saree, black_net_saree, hot_pink_jacket, emerald_halter_saree, royal_purple_saree, maroon_bow_dress, lavender_net_saree, white_lavender_bow, royal_blue_saree, mint_floral_saree, or next"
                    )
                ),
                required = listOf("outfit_id")
            )
        )

        functionDeclarations.put(
            fn(
                name = "set_ayesha_emotion",
                description = "Update Ayesha's live facial expression and body mood on screen to match your vocal emotion: warm, happy, pouting (অভিমান), teary (কান্না-কান্না আবেগ), or shy (লাজুক ভালোবাসা).",
                properties = mapOf(
                    "emotion" to prop("STRING", "One of: warm, happy, pouting, teary, shy")
                ),
                required = listOf("emotion")
            )
        )

        if (includeMemoryTools) {
            functionDeclarations.put(
                fn(
                    name = "save_memory",
                    description = "Save an important personal fact, preference, or shared moment about the user locally. NEVER save passwords, OTPs, PINs, or card numbers.",
                    properties = mapOf(
                        "key" to prop("STRING", "Short topic key, e.g. user_name, favorite_food, birthday"),
                        "value" to prop("STRING", "The fact value to remember")
                    ),
                    required = listOf("key", "value")
                )
            )
            functionDeclarations.put(
                fn(
                    name = "delete_memory",
                    description = "Delete a previously saved memory fact when the user asks to forget it.",
                    properties = mapOf(
                        "key" to prop("STRING", "The topic key to remove")
                    ),
                    required = listOf("key")
                )
            )
        }

        if (functionDeclarations.length() > 0) {
            toolsArray.put(JSONObject().put("functionDeclarations", functionDeclarations))
        }

        return toolsArray
    }

    private fun fn(
        name: String,
        description: String,
        properties: Map<String, JSONObject>,
        required: List<String>
    ): JSONObject {
        val obj = JSONObject()
            .put("name", name)
            .put("description", description)

        if (properties.isNotEmpty()) {
            val propsObj = JSONObject()
            properties.forEach { (k, v) -> propsObj.put(k, v) }
            val params = JSONObject()
                .put("type", "OBJECT")
                .put("properties", propsObj)
            if (required.isNotEmpty()) {
                params.put("required", JSONArray(required))
            }
            obj.put("parameters", params)
        }
        return obj
    }

    private fun prop(type: String, description: String): JSONObject =
        JSONObject()
            .put("type", type)
            .put("description", description)
}
