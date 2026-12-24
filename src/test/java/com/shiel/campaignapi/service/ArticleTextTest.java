package com.shiel.campaignapi.service;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.shiel.campaignapi.service.ArticleText.Block;
import com.shiel.campaignapi.service.ArticleText.Type;

class ArticleTextTest {
	private static String widget(String type, String html) {
		return "<div data-widget_type=\"" + type + ".default\"><div class=\"elementor-widget-container\">" + html
				+ "</div></div>";
	}

	@Test
	void keepsTheTextAndLeavesOutTheRestOfThePage() {
		String content = ArticleText.clean(widget("heading", "<h2>LOVE IN BIBLE</h2>")
				+ widget("text-editor", "<p>God&#8217;s <strong>love</strong>&nbsp; is\n great.</p>"
						+ "<blockquote><p>Give thanks. (Psalm 136: 1)</p></blockquote><ul><li><p>First</p></li></ul>")
				+ widget("text-editor", "<blockquote><p>Related Topics</p></blockquote>") + widget("icon-list", "<ul><li>Martha</li></ul>")
				+ widget("social-icons", "Facebook") + widget("text-editor", "<script>x()</script><p>&nbsp;</p><p>.</p>"),
				"Love in Bible");
		assertEquals("God’s love is great.\n> Give thanks. (Psalm 136: 1)\n- First", content);
		assertEquals(List.of(new Block(Type.TEXT, "God’s love is great."),
				new Block(Type.QUOTE, "Give thanks. (Psalm 136: 1)"), new Block(Type.ITEM, "First")),
				ArticleText.blocks(content));
	}

	@Test
	void aBoldLineIsAHeadingAndALongHeadingIsText() {
		String sentence = "word ".repeat(30).trim();
		assertEquals("# 1. Steadfast love\nHe is good\n" + sentence, ArticleText.clean(widget("text-editor",
				"<p><strong><span>1. Steadfast </span></strong><b>love</b></p><p>He is <b>good</b></p><h2>" + sentence
						+ "</h2>"),
				""));
	}

	@Test
	void readsLineBreaksLooseTextAndPagesWithoutWidgets() {
		assertEquals("One\nTwo\nThree\nFour",
				ArticleText.clean("One<br>Two<div>Three</div><p><span>Four</span></p>", ""));
	}

	@Test
	void textCannotPretendToBeAHeading() {
		assertEquals("not a heading", ArticleText.clean("<p># not a heading</p>", ""));
	}

	@Test
	void tidiesTitlesAndCutsExcerptsAtAWord() {
		assertEquals("KINDNESS RELATED BIBLE WORDS", ArticleText.title("&#8220;KINDNESS&#8221;RELATED  BIBLE WORDS\u200b"));
		assertEquals("Power and Authority", ArticleText.title("Power and Authority: "));
		String excerpt = ArticleText.excerpt("# Heading\nShort\n" + "word ".repeat(60));
		assertTrue(excerpt.endsWith("word…") && excerpt.length() <= 201, excerpt);
		assertNull(ArticleText.excerpt("# Only a heading"));
	}
}
