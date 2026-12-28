package com.trangnx.ttsbrowser.extraction

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StoryKeyTest {
    private fun same(key: String, vararg urls: String) = urls.forEach { assertEquals(it, key, StoryKey.of(it)) }

    @Test
    fun chaptersAndEditionsOfAStoryShareAKey() = same(
        "site.vn/ten-truyen",
        "https://site.vn/ten-truyen/chuong-1", "https://www.site.vn/ten-truyen/chuong-20/", "https://site.vn/doc-truyen/ai/ten-truyen/chuong-3",
    )

    @Test
    fun urlsWithoutAChapterWordUseTheFolder() =
        same("tangthuvien.org/cau-chu-tuoc", "https://tangthuvien.org/cau-chu-tuoc/1", "https://tangthuvien.org/cau-chu-tuoc/25?x=1")

    @Test
    fun aSinglePageNameLosesItsNumber() = same("site.vn/ten-truyen", "https://site.vn/ten-truyen-12.html", "https://site.vn/ten-truyen-13.html")

    @Test
    fun otherPagesHaveNone() = assertNull(StoryKey.of("about:blank"))
}
