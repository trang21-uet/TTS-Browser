package com.trangnx.ttsbrowser.extraction

/**
 * Finds the lines sites put around a chapter's text: the title again, the posting date, who wrote or
 * translated it, and at the end the author's greetings, requests for donations and links. Only short lines at the very start and end are looked at, up to
 * the first long paragraph, and never dialogue, so a sentence of the story is not taken for one.
 */
internal object ChapterEnds {
    private const val LINES = 6
    private const val LAST_LINES = 8
    private const val MAX_LENGTH = 120
    private const val MAX_WORDS_BESIDE_DATE = 6

    private const val HEADING = "(?:chương|chuong|chapter|chap|hồi|tiết)\\s*(?:thứ\\s*)?(\\d+)"
    private val heading = Regex("^$HEADING")
    private val headingInside = Regex(HEADING)
    private val titleSeparator = Regex("[|:–—]|\\s-\\s")
    private val word = Regex("[\\p{L}\\p{N}]+")
    private val date = Regex("\\b(?:\\d{1,2}[/.-]\\d{1,2}[/.-]\\d{2,4}|\\d{4}[/.-]\\d{1,2}[/.-]\\d{1,2})\\b")
    private val time = Regex("\\b\\d{1,2}:\\d{2}(?::\\d{2})?\\b")
    private val ago = Regex("^(?:(?:cập nhật|đăng)\\s*:?\\s*)?\\d+\\s+(?:giây|phút|giờ|ngày|tuần|tháng|năm)\\s+trước\\.?$")
    private val credit = Regex(
        "^(?:tên tác giả|tác giả|dịch giả|người dịch|nhóm dịch|dịch|editor|edit|biên tập|biên|beta|converter|convert|" +
            "nguồn|người đăng|đăng bởi|author|translator|translated by|cập nhật|ngày đăng|lượt xem|lượt đọc|số chữ|số từ)\\s*[:：].+",
    )
    private val donation = Regex(
        "\\bdonate\\b|\\bmomo\\b|\\bpaypal\\b|\\bpatreon\\b|\\bko-fi\\b|\\bstk\\b|số tài khoản|chuyển khoản|" +
            "\\b(?:mb ?bank|vietcombank|techcombank|agribank|vietinbank|bidv|tpbank|vpbank|acb|sacombank)\\b|" +
            "ủng hộ (?:nhóm|dịch giả|tác giả|người dịch|team|converter|editor|truyện|website|web|trang)|" +
            "(?:cầu|xin|mời) .*(?:nguyệt phiếu|đề cử|kim đậu|kim phiếu|cà phê|vote)",
    )
    /** Only looked for at the end, where the author speaks to the readers. */
    private val farewell = Regex(
        "^(?:https?://|www\\.)\\S+$|đăng ký (?:ủng hộ )?kênh|\\blì xì (?:em|e|mình|tác giả|dịch giả|ad|nhóm)\\b|" +
            "^(?:chúc|cảm ơn|cám ơn|đa tạ|cảm tạ) (?:tất cả |toàn thể )?(?:cả nhà|mọi người|các bạn|bạn đọc|độc giả|quý độc giả|quý vị|các đạo hữu|chư vị đạo hữu|anh em|ae)(?:\\s|$)",
    )
    private const val DIALOGUE = "-–—\"“”«‘'"

    /** Indices in [lines] (the chapter's paragraphs without its title) to hide. */
    fun find(lines: List<String>, title: String): Set<Int> {
        val head = lines.indices.take(LINES).takeWhile { isShort(lines[it]) }
        val tail = lines.indices.reversed().take(LAST_LINES).takeWhile { isShort(lines[it]) }
        val names = normalize(title)
        return buildSet {
            head.filterTo(this) { index -> normalize(lines[index]).let { repeats(it, names) || isMeta(it) } }
            tail.filterTo(this) { index -> normalize(lines[index]).let { isMeta(it) || isFarewell(it) } }
        }
    }

    private fun isShort(line: String) = line.length <= MAX_LENGTH

    private fun isMeta(line: String): Boolean {
        if (line.isEmpty() || line[0] in DIALOGUE) return false
        return isDate(line) || credit.matches(line) || donation.containsMatchIn(line)
    }

    private fun isFarewell(line: String) = line.isNotEmpty() && line[0] !in DIALOGUE && farewell.containsMatchIn(line)

    /** "05:08 15/04/2020 | Lục Như Hòa Thượng", "3 ngày trước". */
    private fun isDate(line: String): Boolean {
        if (ago.matches(line)) return true
        if (!date.containsMatchIn(line)) return false
        val rest = line.replace(date, " ").replace(time, " ")
        return word.findAll(rest).count() <= MAX_WORDS_BESIDE_DATE && line.last() !in ".!?…"
    }

    /** The chapter's title again: with its number, or one whole part of it ("Tên truyện - Chương 12: Tên chương"). */
    private fun repeats(line: String, title: String): Boolean {
        if (line.isEmpty() || line[0] in DIALOGUE) return false
        val own = words(line)
        val number = heading.find(line)?.groupValues?.get(1)
        if (number != null) {
            val name = words(line.replaceFirst(heading, ""))
            return if (name.isEmpty()) number == numberIn(title) else containsRun(words(title), name)
        }
        // A sentence of the story may well say the chapter's name; a heading has no full stop.
        if (own.isEmpty() || line.last() in ".!?…") return false
        return own == words(title) || title.split(titleSeparator).any { words(it) == own }
    }

    private fun numberIn(title: String) = headingInside.find(title)?.groupValues?.get(1)

    private fun words(text: String) = word.findAll(text).map { it.value }.toList()

    private fun containsRun(all: List<String>, run: List<String>) = all.windowed(run.size).any { it == run }

    private fun normalize(text: String) = ContentFilter.normalize(text)
}
