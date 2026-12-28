package com.trangnx.ttsbrowser.extraction

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StoryAddressTest {
    private val hand = "https://truyendich.me/doc-truyen/thau-huong-cao-thu/chuong-1"
    private val ai = "https://truyendich.me/doc-truyen/ai/thau-huong-cao-thu/chuong-1"
    private val convert = "https://truyendich.me/doc-truyen/cv/thau-huong-cao-thu/chuong-1"

    @Test
    fun editionsOfAStoryShareItsKey() {
        val addresses = listOf(hand, ai, convert).map { StoryAddress.of(it)!! }
        assertEquals(setOf("truyendich.me/thau-huong-cao-thu"), addresses.map { it.storyKey }.toSet())
        assertEquals(1, addresses.map { it.chapterKey }.toSet().size)
        assertEquals("/doc-truyen/ai/thau-huong-cao-thu/", addresses[1].storyPath)
    }

    @Test
    fun movesAChapterToAnotherEditionKeepingItsQuery() {
        assertEquals(ai, StoryAddress.inEdition(hand, "/doc-truyen/ai/thau-huong-cao-thu/"))
        assertEquals("$hand?a=1", StoryAddress.inEdition("$convert?a=1", "/doc-truyen/thau-huong-cao-thu/"))
        assertEquals(ai, StoryAddress.inEdition(ai, "/doc-truyen/ai/thau-huong-cao-thu/"))
    }

    @Test
    fun neverMovesAChapterToAnotherStory() {
        assertNull(StoryAddress.inEdition(hand, "/doc-truyen/ai/truyen-khac/"))
        assertNull(StoryAddress.inEdition("https://a.vn/gioi-thieu", "/truyen/"))
    }

    @Test
    fun findsTheStoryOnOtherUrlShapes() {
        assertEquals("truyenhdx.com/vuong-phi", StoryAddress.of("https://truyenhdx.com/truyen/vuong-phi/chap/7310525-chuong-1")?.storyKey)
        assertEquals("truyenfull.vision/chuong-chau", StoryAddress.of("https://www.truyenfull.vision/chuong-chau/chuong-1/")?.storyKey)
        assertEquals("site.vn/ten-truyen", StoryAddress.of("https://site.vn/ten-truyen-chuong-5.html")?.storyKey)
        assertNull(StoryAddress.of("https://site.vn/chuong-5"))
        assertNull(StoryAddress.of("https://site.vn/truyen/ten-truyen"))
    }

    @Test
    fun partsOfAChapterAreDifferentChapters() {
        assertNotEquals(
            StoryAddress.chapterKeyOf("https://site.vn/t/chuong-5"),
            StoryAddress.chapterKeyOf("https://site.vn/t/chuong-5-2"),
        )
    }

    @Test
    fun listsTheEditionsAPageOffers() {
        val anchors = listOf(
            LinkCandidate("https://truyendich.me/doc-truyen/thau-huong-cao-thu", "Thâu Hương Cao Thủ"),
            LinkCandidate(hand, "Bản Dịch"), LinkCandidate(ai, "Dịch AI"), LinkCandidate(convert, "Convert"),
            LinkCandidate("https://truyendich.me/doc-truyen/ai/thau-huong-cao-thu/chuong-2", "Chương 2"),
            LinkCandidate("https://truyendich.me/doc-truyen/ai/truyen-khac/chuong-1", "Truyện khác"),
        )
        assertEquals(
            listOf(
                Edition("/doc-truyen/thau-huong-cao-thu/", "Bản Dịch"),
                Edition("/doc-truyen/ai/thau-huong-cao-thu/", "Dịch AI"),
                Edition("/doc-truyen/cv/thau-huong-cao-thu/", "Convert"),
            ),
            StoryAddress.editionsOn(hand, anchors),
        )
    }

    @Test
    fun aStoryWithOneEditionListsNone() {
        val list = (1..5).map { LinkCandidate("https://site.vn/truyen-a/chuong-$it", "Chương $it") }
        assertEquals(emptyList<Edition>(), StoryAddress.editionsOn("https://site.vn/truyen-a/chuong-3", list))
    }

    @Test
    fun recognizesHumanChecks() {
        val asked = "https://truyendich.me/doc-truyen/ten/chuong-400"
        assertTrue(VerificationPage.isRedirect(asked, "https://truyendich.me/verify-human?redirect=%2Fdoc-truyen%2Ften%2Fchuong-400"))
        assertFalse(VerificationPage.isRedirect(asked, "$asked/"))
        assertFalse(VerificationPage.isRedirect(asked, "https://truyendich.me/doc-truyen/ten"))
        assertTrue(VerificationPage.isTitle("Just a moment..."))
        assertFalse(VerificationPage.isTitle("Chờ một chút nữa thôi - Chương 5"))
        assertTrue(VerificationPage.isText("\nXác thực bảo mật\nĐạo hữu xin dừng bước để kiểm tra...\nChương 2\n"))
        val chapter = "Hắn bước vào phòng, cánh cửa khép lại sau lưng. ".repeat(100)
        assertFalse(VerificationPage.isText("$chapter\nXác thực bảo mật\n"))
    }
}
