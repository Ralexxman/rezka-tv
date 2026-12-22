package dev.alaev.rezkatv.rezka

import org.hamcrest.MatcherAssert.assertThat
import org.hamcrest.Matchers.equalTo
import org.junit.jupiter.api.Test

class ModelTest {

    private fun card(subtitle: String) = Card("1", "https://r.test/1/", "Лучшие драмы", "", subtitle, null)

    @Test
    fun joinsTitleAndSubtitleInCaption() {
        val caption = card("1 место").caption
        val expected = "Лучшие драмы · 1 место"
        assertThat("место в списке видно на плашке", caption, equalTo(expected))
    }

    @Test
    fun showsOnlyTitleWhenSubtitleIsEmpty() {
        val caption = card("").caption
        val expected = "Лучшие драмы"
        assertThat("у подборки без места нет лишней точки", caption, equalTo(expected))
    }
}
