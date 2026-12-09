package io.github.tavantuan24.asalife.domain.chat

private val BOLD = Regex("""\*\*(.+?)\*\*|__(.+?)__""")
private val ITALIC = Regex("""(?<![\w*])\*(?![\s*])(.+?)(?<![\s*])\*(?![\w*])""")
private val CODE = Regex("""`([^`\n]+)`""")
private val HEADING = Regex("""(?m)^[ \t]*#{1,6}[ \t]+""")
private val STAR_BULLET = Regex("""(?m)^([ \t]*)\*[ \t]+""")

/**
 * Asa's replies are shown as plain text; the model sometimes still writes simple markdown.
 * Strips bold/italic/code markers and headings so old stored replies read clean too.
 */
fun chatPlainText(text: String): String {
    if (text.none { it == '*' || it == '_' || it == '`' || it == '#' }) return text
    return text
        .replace(STAR_BULLET) { it.groupValues[1] + "• " }
        .replace(BOLD) { it.groupValues[1].ifEmpty { it.groupValues[2] } }
        .replace(ITALIC) { it.groupValues[1] }
        .replace(CODE) { it.groupValues[1] }
        .replace(HEADING, "")
}
