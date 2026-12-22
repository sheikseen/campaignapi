package com.shiel.campaignapi.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

class ImageServiceTest {

	@Test
	void acceptsOnlyRealImages() {
		assertEquals(".jpg", extension("\u00FF\u00D8\u00FF\u00E0rest"));
		assertEquals(".png", extension("\u0089PNG\r\n\u001A\nrest"));
		assertEquals(".webp", extension("RIFF1234WEBPVP8 "));
		assertNull(extension("RIFF1234WAVE"));
		assertNull(extension("<svg onload=alert(1)>"));
		assertNull(extension("<html></html>"));
		assertNull(extension(""));
	}

	private static String extension(String content) {
		return ImageService.extensionOf(content.getBytes(StandardCharsets.ISO_8859_1));
	}
}
