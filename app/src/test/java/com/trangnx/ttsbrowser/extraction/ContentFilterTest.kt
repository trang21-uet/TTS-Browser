package com.trangnx.ttsbrowser.extraction

import com.trangnx.ttsbrowser.text.SentenceSegmenter
import com.trangnx.ttsbrowser.text.indexAfterChange
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.text.Normalizer

class ContentFilterTest {
    private val long = "Hắn đi qua con phố dài, trong lòng nghĩ về chuyện cũ. ".repeat(5).trim()

    private fun chapter(title: String, vararg paragraphs: String) = Chapter(
        url = "https://site.vn/truyen/chuong-12", title = title, paragraphs = paragraphs.toList(),
        prevUrl = null, nextUrl = null, source = ContentSource.Readability,
    )

    private fun rules(vararg rules: Pair<RuleKind, String>) =
        ContentRules(rules.mapIndexed { i, (kind, value) -> ContentRule(i.toLong(), RuleScope.Story, kind, value) })

    private fun hiddenTexts(chapter: Chapter, rules: ContentRules = ContentRules()) =
        ContentFilter.hiddenIn(chapter, rules).map { chapter.paragraphs[it.index] }

    @Test
    fun hidesWhatSitesPutAroundTheText() {
        val chapter = chapter(
            "Chương 12: Trở về quê cũ", "Chương 12: Trở về quê cũ", "05:08 15/04/2020|Lục Như Hòa Thượng", "Tác giả: Mộng Nhập",
            long, long, "Donate ủng hộ nhóm dịch qua MoMo 0123", "Người dịch: ABC",
        )
        assertEquals(
            listOf("05:08 15/04/2020|Lục Như Hòa Thượng", "Tác giả: Mộng Nhập", "Donate ủng hộ nhóm dịch qua MoMo 0123", "Người dịch: ABC"),
            hiddenTexts(chapter).filter { it != chapter.title },
        )
    }

    @Test
    fun hidesTheTitleRepeatedWholeOrInPart() {
        val chapter = chapter("Cẩu Tại - Chương 12: Trở về quê cũ", "chương 12", "Chương 12: Trở về quê cũ", "Trở về quê cũ", long)
        assertEquals(3, hiddenTexts(chapter).size)
    }

    @Test
    fun keepsShortSentencesOfTheStory() {
        val lines = arrayOf(
            "Hắn cười.", "- Tác giả: là ta!", "Trở về.", "Trở về quê cũ.", "Ngày 15/04/2020, hắn rời khỏi thành phố mà không ai hay biết.",
            "Ba ngày trước, hắn đã tới.", "\"Chuyển khoản cho ta đi.\"", long, "Hắn đi mất.",
        )
        assertEquals(emptyList<String>(), hiddenTexts(chapter("Chương 12: Trở về quê cũ", *lines)))
    }

    @Test
    fun hidesTheAuthorsWordsToTheReadersAtTheEnd() {
        val words = listOf(
            "Chúc cả nhà ngủ ngon.",
            "Đa tạ các đạo hữu lì xì em ạ, chúc cả nhà một năm mới thật nhiều sức khoẻ, vạn sự như ý.",
            "Đạo hữu có lòng lì xì e thì thông tin đây ạ:",
            "AgriBank: 0000 - TechcomBank: 0000",
            "Momo: 0000 - Paypal: ten@example. com",
            "Mời mọi người đăng ký kênh youtube để kênh đạt móc quan trọng là 10k sub ạ.",
            "https://www.youtube.com/@Kenh",
        )
        val story = listOf(long, "“Chúc mọi người ngủ ngon.”", "Hắn chúc mọi người ngủ ngon.")
        assertEquals(words, hiddenTexts(chapter("Chương 12", *(story + words).toTypedArray())))
        assertEquals(emptyList<String>(), hiddenTexts(chapter("Chương 12", words[0], long, long)))
    }

    @Test
    fun leavesTheMiddleOfTheChapterAlone() {
        assertEquals(emptyList<String>(), hiddenTexts(chapter("Chương 12", long, "Tác giả: Mộng Nhập", long)))
    }

    @Test
    fun cleaningTheEndsCanBeTurnedOff() {
        val chapter = chapter("Chương 12", "Tác giả: Mộng Nhập", long)
        assertEquals(1, hiddenTexts(chapter).size)
        assertEquals(0, hiddenTexts(chapter, rules(RuleKind.KeepEnds to "")).size)
    }

    @Test
    fun textRulesIgnoreCaseSpacingAndAccentForm() {
        val chapter = chapter("Chương 12", long, "Mời bạn ĐỌC  truyện tại site.vn", long)
        val decomposed = Normalizer.normalize("đọc truyện tại", Normalizer.Form.NFD)
        assertEquals(1, hiddenTexts(chapter, rules(RuleKind.Phrase to decomposed)).size)
        assertEquals(0, hiddenTexts(chapter, rules(RuleKind.Paragraph to decomposed)).size)
        assertEquals(1, hiddenTexts(chapter, rules(RuleKind.Paragraph to "mời bạn đọc truyện tại site.vn")).size)
        assertEquals(1, hiddenTexts(chapter, rules(RuleKind.Regex to "site\\.(vn|com)$")).size)
    }

    @Test
    fun aRuleThatWouldHideEverythingIsNotApplied() {
        assertEquals(emptyList<String>(), hiddenTexts(chapter("Chương 12", long, long), rules(RuleKind.Phrase to "hắn")))
    }

    @Test
    fun brokenRegexMatchesNothing() {
        assertFalse(ContentFilter.isValidRegex("(abc"))
        assertTrue(ContentFilter.isValidRegex("^Chương \\d+"))
        assertEquals(emptyList<Int>(), ContentFilter.matches(chapter("T", "(abc"), RuleKind.Regex, "(abc"))
    }

    @Test
    fun theStorysRegionWinsOverTheSites() {
        val story = ContentRule(1, RuleScope.Story, RuleKind.Region, "#a")
        val site = ContentRule(2, RuleScope.Site, RuleKind.Region, "#b")
        assertEquals("#a", ContentRules(listOf(site, story)).page.region)
    }

    @Test
    fun hidingKeepsPositionsAndTheTextOfOtherSentences() {
        val chapter = chapter("Chương 12", "Hắn bước ra khỏi căn nhà cũ. Trời đã tối từ lâu lắm rồi.", "Quảng cáo.", "Gió thổi qua hàng cây ven đường. Không ai còn ở lại nơi đây.")
        val segmenter = SentenceSegmenter()
        val all = segmenter.segment(chapter)
        val left = segmenter.segment(chapter.copy(hidden = setOf(1)))
        assertEquals(all.filter { it.paragraphIndex != 1 }.map { it.text to it.start }, left.map { it.text to it.start })
        assertEquals(left.indices.toList(), left.map { it.index })

        val ad = all.first { it.paragraphIndex == 1 }
        assertEquals("Gió thổi qua hàng cây ven đường.", left[left.indexAfterChange(ad)].text)
        assertEquals("Không ai còn ở lại nơi đây.", left[left.indexAfterChange(all.last())].text)
    }
}
