package com.alperen.spendcraft.core.ai

/**
 * AI cevabını ekranda düz yazı olarak okunur hale getirir.
 *
 * Öneri kartı Markdown çizmiyor; model tablo veya kalın yazı döndürürse
 * kullanıcı `|`, `**` ve `<br>` işaretlerini görüyordu.
 */
internal object AdviceText {

    /** Modele her istekte eklenen biçim kuralı. */
    const val FORMAT_RULES =
        "Cevabı düz yazı olarak ver: tablo, Markdown, yıldız işareti ve HTML kullanma. " +
            "En fazla 5 kısa madde yaz, her maddeyi yeni satırda \"• \" ile başlat. " +
            "Başka uygulama, banka veya marka adı verme."

    private val lineBreak = Regex("<br\\s*/?>", RegexOption.IGNORE_CASE)
    private val tableRule = Regex("^\\s*\\|?\\s*:?-{3,}:?\\s*(\\|\\s*:?-{3,}:?\\s*)*\\|?\\s*$")
    private val heading = Regex("^\\s*#{1,6}\\s+")
    private val bullet = Regex("^\\s*[*-]\\s+")
    private val blankLines = Regex("\\n{3,}")

    fun plain(raw: String): String = raw
        .replace("\r\n", "\n")
        .replace(lineBreak, "\n")
        .replace("**", "")
        .replace("__", "")
        .replace("`", "")
        .lines()
        .filterNot { tableRule.matches(it) }
        .joinToString("\n") { line ->
            val text = line.replace(heading, "").replace(bullet, "• ").trim()
            if (text.startsWith("|") || text.endsWith("|")) {
                text.split("|").map { it.trim() }.filter { it.isNotEmpty() }.joinToString(" – ")
            } else {
                text
            }
        }
        .replace(blankLines, "\n\n")
        .trim()
}
