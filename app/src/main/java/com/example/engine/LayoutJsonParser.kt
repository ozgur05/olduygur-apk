package com.example.engine

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Parses verbatim desktop `layouts/old_uyghur.json` and `layouts/old_uyghur_qwerty.json`
 * (including UTF-8 BOM and `//` or `/* */` JSONC comments).
 */
object LayoutJsonParser {

    fun loadFromAssets(context: Context, assetPath: String): KeyboardLayout {
        val raw = context.assets.open(assetPath).bufferedReader(Charsets.UTF_8).use { it.readText() }
        return parse(raw)
    }

    fun parse(jsoncText: String): KeyboardLayout {
        val cleaned = stripJsoncCommentsAndBom(jsoncText)
        val root = JSONObject(cleaned)

        val metaObj = root.optJSONObject("meta") ?: JSONObject()
        val meta = LayoutMeta(
            id = metaObj.optString("id", "old_uyghur"),
            name = metaObj.optString("name", "Old Uyghur"),
            language = metaObj.optString("language", "oui"),
            description = metaObj.optString("description", ""),
            author = metaObj.optString("author", ""),
            version = metaObj.optInt("version", 1)
        )

        val behaviorObj = root.optJSONObject("behavior") ?: JSONObject()
        val capsMode = when (behaviorObj.optString("caps_mode", "ignore").lowercase()) {
            "shift_letters" -> CapsMode.SHIFT_LETTERS
            "swap_shift" -> CapsMode.SWAP_SHIFT
            else -> CapsMode.IGNORE
        }
        val normalize = behaviorObj.optBoolean("normalize", true)

        val keysMap = LinkedHashMap<String, KeyDef>()
        val keysObj = root.optJSONObject("keys") ?: JSONObject()
        val keyIter = keysObj.keys()
        while (keyIter.hasNext()) {
            val rawVk = keyIter.next()
            val canonicalVk = KeyboardLayout.normalizeVk(rawVk)
            val cased = KeyboardLayout.isCasedVk(canonicalVk)
            val value = keysObj.get(rawVk)
            val keyDef = when (value) {
                is String -> KeyDef(
                    vk = canonicalVk,
                    cased = cased,
                    base = parseAction(value)
                )
                is JSONObject -> KeyDef(
                    vk = canonicalVk,
                    cased = cased,
                    base = parseAction(value.opt("base")),
                    shift = parseAction(value.opt("shift")),
                    altGr = parseAction(value.opt("altgr")),
                    shiftAltGr = parseAction(value.opt("shift_altgr"))
                )
                else -> KeyDef(vk = canonicalVk, cased = cased)
            }
            keysMap[canonicalVk] = keyDef
        }

        val deadKeysMap = LinkedHashMap<String, DeadKeyDef>()
        val deadKeysObj = root.optJSONObject("dead_keys")
        if (deadKeysObj != null) {
            val dkIter = deadKeysObj.keys()
            while (dkIter.hasNext()) {
                val dkName = dkIter.next()
                val dkObj = deadKeysObj.getJSONObject(dkName)
                val standalone = parseCodePointSpec(dkObj.opt("standalone"))
                val compMap = LinkedHashMap<Int, List<Int>>()
                val compObj = dkObj.optJSONObject("compose")
                if (compObj != null) {
                    val cIter = compObj.keys()
                    while (cIter.hasNext()) {
                        val keyToken = cIter.next()
                        val keyCps = UnicodeUtils.parseTokenToCodePoints(keyToken)
                        if (keyCps.isNotEmpty()) {
                            compMap[keyCps[0]] = parseCodePointSpec(compObj.get(keyToken))
                        }
                    }
                }
                deadKeysMap[dkName] = DeadKeyDef(
                    name = dkName,
                    standalone = standalone,
                    compositions = compMap
                )
            }
        }

        val ligatures = ArrayList<LigatureDef>()
        val ligArr = root.optJSONArray("ligatures")
        if (ligArr != null) {
            for (i in 0 until ligArr.length()) {
                val obj = ligArr.getJSONObject(i)
                val seq = parseCodePointSpec(obj.opt("sequence"))
                val res = parseCodePointSpec(obj.opt("result"))
                if (seq.isNotEmpty()) {
                    ligatures.add(LigatureDef(seq, res))
                }
            }
        }

        val composeSeqs = ArrayList<ComposeSequenceDef>()
        val compArr = root.optJSONArray("compose_sequences")
        if (compArr != null) {
            for (i in 0 until compArr.length()) {
                val obj = compArr.getJSONObject(i)
                val keys = parseCodePointSpec(obj.opt("keys"))
                val out = parseCodePointSpec(obj.opt("output"))
                if (keys.isNotEmpty() && out.isNotEmpty()) {
                    composeSeqs.add(ComposeSequenceDef(keys, out))
                }
            }
        }

        return KeyboardLayout(
            meta = meta,
            capsMode = capsMode,
            normalize = normalize,
            keys = keysMap,
            deadKeys = deadKeysMap,
            ligatures = ligatures,
            composeSequences = composeSeqs
        )
    }

    private fun parseAction(value: Any?): KeyAction {
        if (value == null || value === JSONObject.NULL) return KeyAction.None
        return when (value) {
            is String -> {
                val cps = UnicodeUtils.parseTokenToCodePoints(value)
                if (cps.isEmpty()) KeyAction.None else KeyAction.emit(cps)
            }
            is Int -> KeyAction.emit(listOf(value))
            is JSONArray -> {
                val cps = parseCodePointSpec(value)
                if (cps.isEmpty()) KeyAction.None else KeyAction.emit(cps)
            }
            is JSONObject -> {
                if (value.optBoolean("compose", false)) {
                    KeyAction.compose()
                } else if (value.has("dead")) {
                    KeyAction.dead(value.getString("dead"))
                } else if (value.has("emit")) {
                    KeyAction.emit(parseCodePointSpec(value.get("emit")))
                } else {
                    KeyAction.None
                }
            }
            else -> KeyAction.None
        }
    }

    private fun parseCodePointSpec(value: Any?): List<Int> {
        if (value == null || value === JSONObject.NULL) return emptyList()
        return when (value) {
            is String -> UnicodeUtils.parseTokenToCodePoints(value)
            is Int -> listOf(value)
            is JSONArray -> {
                val out = ArrayList<Int>(value.length())
                for (i in 0 until value.length()) {
                    when (val elem = value.get(i)) {
                        is String -> out.addAll(UnicodeUtils.parseTokenToCodePoints(elem))
                        is Int -> out.add(elem)
                    }
                }
                out
            }
            else -> emptyList()
        }
    }

    /**
     * Strips UTF-8 BOM, `//` line comments, and `/* ... */` block comments outside JSON strings.
     */
    fun stripJsoncCommentsAndBom(input: String): String {
        val src = if (input.startsWith("\uFEFF")) input.substring(1) else input
        val sb = StringBuilder(src.length)
        var i = 0
        val n = src.length
        var inString = false
        var escaped = false

        while (i < n) {
            val ch = src[i]
            if (inString) {
                sb.append(ch)
                if (escaped) {
                    escaped = false
                } else if (ch == '\\') {
                    escaped = true
                } else if (ch == '"') {
                    inString = false
                }
                i++
            } else {
                if (ch == '"') {
                    inString = true
                    sb.append(ch)
                    i++
                } else if (ch == '/' && i + 1 < n && src[i + 1] == '/') {
                    i += 2
                    while (i < n && src[i] != '\n' && src[i] != '\r') i++
                } else if (ch == '/' && i + 1 < n && src[i + 1] == '*') {
                    i += 2
                    while (i + 1 < n && !(src[i] == '*' && src[i + 1] == '/')) i++
                    i = (i + 2).coerceAtMost(n)
                } else {
                    sb.append(ch)
                    i++
                }
            }
        }
        return sb.toString()
    }
}
