package `in`.satishyadav.epustak.core.security

import `in`.satishyadav.epustak.domain.model.NormalizedPoint
import org.json.JSONArray
import org.json.JSONObject

/**
 * Pure JSON serializer for normalized [0.0, 1.0] ink stroke paths and anchor rectangles
 * so ink annotations scale consistently across Portrait and Landscape screen orientations.
 */
object NormalizedStrokeSerializer {

    fun encodeStrokes(strokes: List<List<NormalizedPoint>>): String {
        val outer = JSONArray()
        for (stroke in strokes) {
            val strokeArray = JSONArray()
            for (pt in stroke) {
                val obj = JSONObject()
                obj.put("x", pt.x.coerceIn(0f, 1f).toDouble())
                obj.put("y", pt.y.coerceIn(0f, 1f).toDouble())
                strokeArray.put(obj)
            }
            outer.put(strokeArray)
        }
        return outer.toString()
    }

    fun decodeStrokes(json: String): List<List<NormalizedPoint>> {
        if (json.isBlank()) return emptyList()
        return runCatching {
            val outer = JSONArray(json)
            buildList {
                for (i in 0 until outer.length()) {
                    val strokeArr = outer.optJSONArray(i) ?: continue
                    val points = buildList {
                        for (j in 0 until strokeArr.length()) {
                            val obj = strokeArr.optJSONObject(j) ?: continue
                            val x = obj.optDouble("x", Double.NaN)
                            val y = obj.optDouble("y", Double.NaN)
                            if (!x.isNaN() && !y.isNaN()) {
                                add(NormalizedPoint(x.toFloat().coerceIn(0f, 1f), y.toFloat().coerceIn(0f, 1f)))
                            }
                        }
                    }
                    if (points.isNotEmpty()) add(points)
                }
            }
        }.getOrDefault(emptyList())
    }

    fun encodeAnchorRect(left: Float, top: Float, right: Float, bottom: Float): String {
        return JSONObject().apply {
            put("l", left.coerceIn(0f, 1f).toDouble())
            put("t", top.coerceIn(0f, 1f).toDouble())
            put("r", right.coerceIn(0f, 1f).toDouble())
            put("b", bottom.coerceIn(0f, 1f).toDouble())
        }.toString()
    }
}
