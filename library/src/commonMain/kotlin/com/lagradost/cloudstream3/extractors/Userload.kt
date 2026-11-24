package com.lagradost.cloudstream3.extractors

import com.lagradost.cloudstream3.utils.ExtractorLink
import com.lagradost.cloudstream3.app
import com.lagradost.cloudstream3.utils.*

open class Userload : ExtractorApi() {
    override var name = "Userload"
    override var mainUrl = "https://userload.co"
    override val requiresReferer = false

    private fun splitInput(input: String): List<String> {
        var counter = 0
        val array = mutableListOf<String>()
        var buffer = ""
        for (c in input) {
            when (c) {
                '(' -> counter++
                ')' -> counter--
                else -> {}
            }
            buffer += c
            if (counter == 0) {
                if (buffer.isNotBlank() && buffer != "+")
                    array.add(buffer)
                buffer = ""
            }
        }
        return array
    }

    private suspend fun evaluateMath(mathExpression: String): String {
        return jsValueToString(evalJs("eval($mathExpression)"))
    }

    private suspend fun decodeVideoJs(text: String): List<String> {
        val cleaned = text.replace("""\s+|/\*.*?\*/""".toRegex(), "")
        val marker = """+(ﾟДﾟ)[ﾟoﾟ]"""
        if (!cleaned.contains(marker)) return emptyList()
        val data = cleaned.split(marker).getOrNull(1) ?: return emptyList()
        val chars = data.split("""+(ﾟДﾟ)[ﾟεﾟ]+""").drop(1)
        val newchars = chars.map { char ->
            char.replace("(oﾟｰﾟo)", "u")
                .replace("c", "0")
                .replace("(ﾟДﾟ)['0']", "c")
                .replace("ﾟΘﾟ", "1")
                .replace("!+[]", "1")
                .replace("-~", "1+")
                .replace("o", "3")
                .replace("_", "3")
                .replace("ﾟｰﾟ", "4")
                .replace("(+", "(")
        }

        val subchar = mutableListOf<String>()

        newchars.dropLast(1).forEach { v ->
            subchar.add(splitInput(v).map { evaluateMath(it).substringBefore(".") }.toString().filter { it.isDigit() })
        }
        var txtresult = ""
        subchar.forEach {
            val code = it.toIntOrNull(8) ?: return emptyList()
            txtresult = txtresult.plus(code.toChar())
        }
        val val1 = Regex(""""morocco="([\s\S]*?)"&mycountry="""").find(txtresult)?.groups?.get(1)?.value.toString().drop(1).dropLast(1)
        val val2 = txtresult.substringAfter("""&mycountry="+""").substringBefore(")")

        return listOf(val1, val2)
    }

    override suspend fun getUrl(url: String, referer: String?): List<ExtractorLink>? {
        val extractedLinksList: MutableList<ExtractorLink> = mutableListOf()

        val response = app.get(url).text
        val jsToUnpack = Regex("""ext/javascript">eval([\s\S]*?)</script>""").find(response)?.groups?.get(1)?.value
        val unpacked = JsUnpacker(jsToUnpack).unpack() ?: return null
        val videoJs = app.get("$mainUrl/api/assets/userload/js/videojs.js")
        val videoJsToDecode = videoJs.text
        val values = decodeVideoJs(videoJsToDecode)
        if (values.size < 2) return null
        val segments = unpacked.split(";")
        val morocco = segments.firstOrNull { it.contains(values[0]) }?.split("=")?.getOrNull(1)?.drop(1)?.dropLast(1)
        val mycountry = segments.firstOrNull { it.contains(values[1]) }?.split("=")?.getOrNull(1)?.drop(1)?.dropLast(1)
        if (morocco.isNullOrBlank() || mycountry.isNullOrBlank()) return null
        val videoLinkPage = app.post("$mainUrl/api/request/", data = mapOf(
            "morocco" to morocco,
            "mycountry" to mycountry
        ))
        val videoLink = videoLinkPage.text
        val nameSource = app.get(url).document.head().selectFirst("title")?.text() ?: ""
        extractedLinksList.add(
            newExtractorLink(
                name,
                name,
                videoLink
            ) {
                this.referer = mainUrl
                this.quality = getQualityFromName(nameSource)
            }
        )

        return extractedLinksList
    }
}
