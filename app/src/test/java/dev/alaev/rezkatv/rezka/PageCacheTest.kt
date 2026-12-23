package dev.alaev.rezkatv.rezka

import org.hamcrest.MatcherAssert.assertThat
import org.hamcrest.Matchers.nullValue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.security.MessageDigest

class PageCacheTest {

    @Test
    fun ignoresDetailsSavedWithReducedPoster(@TempDir dir: File) {
        val url = "https://r.test/300.html"
        val expected = nullValue()
        val details = RezkaParser.details("""<div class="b-sidecover"><img src="/i/300-cover.jpg" /></div>""", url)
        val hash = MessageDigest.getInstance("SHA-1").digest("d:$url".toByteArray())
        val name = hash.joinToString("") { "%02x".format(it) }
        File(dir, name).writeText(CacheJson.details(details))

        val cached = PageCache(dir).details(url)

        assertThat("запись прежнего формата с уменьшенным постером", cached, expected)
    }

    @Test
    fun ignoresPagesSavedWithoutNextFolder(@TempDir dir: File) {
        val url = "https://r.test/favorites/"
        val expected = nullValue()
        val hash = MessageDigest.getInstance("SHA-1").digest("p:$url".toByteArray())
        val name = hash.joinToString("") { "%02x".format(it) }
        File(dir, name).writeText(CacheJson.page(Page(emptyList(), null)))

        val cached = PageCache(dir).page(url)

        assertThat("запись прежнего формата без следующей папки", cached, expected)
    }
}
