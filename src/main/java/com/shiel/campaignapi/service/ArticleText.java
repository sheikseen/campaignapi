package com.shiel.campaignapi.service;

import java.util.ArrayList;
import java.util.List;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.nodes.Node;
import org.jsoup.nodes.TextNode;
import org.jsoup.select.Elements;

/**
 * Takes the text of an article out of a page of the website. Saved with one part per line: "# " starts a heading,
 * "&gt; " a quote and "- " a list item. This can be searched, and contains no HTML.
 */
public final class ArticleText {
	public enum Type {
		HEADING("# "), QUOTE("> "), ITEM("- "), TEXT("");

		private final String mark;

		Type(String mark) {
			this.mark = mark;
		}
	}

	public record Block(Type type, String text) {
	}

	/** Longer ones are sentences that only look like a heading. */
	private static final int MAX_HEADING = 120;
	private static final int MIN_EXCERPT = 40;
	private static final int MAX_EXCERPT = 200;
	private static final String BLOCKS = "h1, h2, h3, h4, h5, h6, p, li, blockquote, div, ul, ol, table, tr, section";

	private ArticleText() {
	}

	/** The website is built with Elementor. Its other parts are menus, links and buttons. */
	public static String clean(String html, String title) {
		Document page = Jsoup.parseBodyFragment(html);
		page.select("script, style, svg, form, nav, iframe, noscript").remove();
		Elements parts = page.select(
				"[data-widget_type=heading.default], [data-widget_type=text-editor.default]");
		List<Block> blocks = new ArrayList<>();
		if (parts.isEmpty()) {
			read(page.body(), Type.TEXT, blocks);
		} else {
			parts.forEach(part -> read(part, Type.TEXT, blocks));
		}
		// The title of a list of links, which is left out itself.
		blocks.removeIf(block -> block.text().equalsIgnoreCase("Related Topics"));
		// The app shows the title above the text already.
		if (!blocks.isEmpty() && letters(blocks.get(0).text()).equals(letters(title))) {
			blocks.remove(0);
		}
		return String.join("\n", blocks.stream().map(block -> block.type().mark + block.text()).toList());
	}

	public static List<Block> blocks(String content) {
		return content.lines().filter(line -> !line.isBlank()).map(line -> {
			for (Type type : Type.values()) {
				if (line.startsWith(type.mark)) {
					return new Block(type, line.substring(type.mark.length()));
				}
			}
			throw new IllegalStateException("TEXT takes every line");
		}).toList();
	}

	/** The first real sentences, or null. */
	public static String excerpt(String content) {
		return blocks(content).stream().filter(block -> block.type() == Type.TEXT)
				.map(Block::text).filter(text -> text.length() >= MIN_EXCERPT).findFirst()
				.map(text -> text.length() <= MAX_EXCERPT ? text
						: text.substring(0, text.lastIndexOf(' ', MAX_EXCERPT) > 0 ? text.lastIndexOf(' ', MAX_EXCERPT)
								: MAX_EXCERPT) + "…")
				.orElse(null);
	}

	/** Without HTML, double spaces, characters that cannot be seen, and the quotes that some titles have. */
	public static String title(String html) {
		return tidy(Jsoup.parseBodyFragment(html).text().replaceAll("[“”\"]", " ")).replaceAll("\\s*:$", "");
	}

	private static void read(Element element, Type type, List<Block> blocks) {
		StringBuilder text = new StringBuilder();
		boolean bold = true;
		for (Node node : element.childNodes()) {
			if (node instanceof Element child && (child.is(BLOCKS) || !child.select(BLOCKS).isEmpty())) {
				add(text, type, bold, blocks);
				bold = true;
				read(child, typeOf(child, type), blocks);
			} else if (node instanceof Element child && child.normalName().equals("br")) {
				text.append('\n');
			} else {
				bold &= isBold(node);
				append(node, text);
			}
		}
		add(text, type, bold, blocks);
	}

	private static Type typeOf(Element element, Type around) {
		if (element.normalName().matches("h[1-6]")) {
			return Type.HEADING;
		}
		return switch (element.normalName()) {
		case "li" -> Type.ITEM;
		case "blockquote" -> Type.QUOTE;
		default -> around;
		};
	}

	private static void append(Node node, StringBuilder text) {
		if (node instanceof TextNode words) {
			text.append(words.getWholeText().replaceAll("\\s+", " "));
		} else if (node instanceof Element element) {
			if (element.normalName().equals("br")) {
				text.append('\n');
			}
			element.childNodes().forEach(child -> append(child, text));
		}
	}

	private static boolean isBold(Node node) {
		if (node instanceof TextNode words) {
			return tidy(words.getWholeText()).isEmpty();
		}
		if (!(node instanceof Element element) || tidy(element.text()).isEmpty()) {
			return true;
		}
		return element.normalName().matches("b|strong")
				|| element.childNodeSize() > 0 && element.childNodes().stream().allMatch(ArticleText::isBold);
	}

	private static void add(StringBuilder text, Type type, boolean bold, List<Block> blocks) {
		String all = text.toString();
		text.setLength(0);
		for (String line : all.split("\n")) {
			String tidy = tidy(line);
			// A line with only a dot or a dash is decoration.
			if (letters(tidy).isEmpty()) {
				continue;
			}
			Type real = type == Type.TEXT && bold ? Type.HEADING : type;
			if (real == Type.HEADING && tidy.length() > MAX_HEADING) {
				real = Type.TEXT;
			}
			// So that a sentence of the website cannot be taken for one of the marks.
			blocks.add(new Block(real, real == Type.TEXT ? tidy.replaceFirst("^[#>-] +", "") : tidy));
		}
	}

	private static String tidy(String text) {
		return text.replaceAll("[\\u200B-\\u200D\\u2060\\uFEFF\\u00AD]", "").replaceAll("[\\s\\u00A0]+", " ").trim();
	}

	private static String letters(String text) {
		return text.toLowerCase().replaceAll("[^\\p{L}\\p{N}]", "");
	}
}
