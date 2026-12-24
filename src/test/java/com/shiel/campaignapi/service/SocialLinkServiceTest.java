package com.shiel.campaignapi.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import com.shiel.campaignapi.dto.SocialLinkRequest;
import com.shiel.campaignapi.entity.SocialLink;
import com.shiel.campaignapi.entity.SocialLink.Platform;
import com.shiel.campaignapi.repository.SocialLinkRepository;

class SocialLinkServiceTest {
	private static final String URL = "https://www.youtube.com/@channel";
	private final SocialLinkRepository links = mock(SocialLinkRepository.class);
	private final SocialLinkService service = new SocialLinkService(links);

	@Test
	void anUpdateReplacesEveryField() {
		SocialLink saved = new SocialLink();
		saved.set(new SocialLinkRequest(Platform.OTHER, "Old", "Old text", "http://old.example", "http://old.example/a.png", 1, true));
		when(links.findById(1L)).thenReturn(Optional.of(saved));
		when(links.save(any())).thenAnswer(call -> call.getArgument(0));

		assertSame(saved, service.update(1L, new SocialLinkRequest(Platform.YOUTUBE, "Channel", null, URL, null, 2, false)));
		assertEquals(Platform.YOUTUBE, saved.getPlatform());
		assertEquals("Channel", saved.getTitle());
		assertEquals(URL, saved.getUrl());
		assertNull(saved.getDescription());
		assertNull(saved.getImage());
		assertEquals(2, saved.getSortOrder());
		assertFalse(saved.isActive());
	}

	@Test
	void refusesWrongValues() {
		for (SocialLinkRequest wrong : List.of(new SocialLinkRequest(null, "A", null, URL, null, 0, true),
				new SocialLinkRequest(Platform.OTHER, " ", null, URL, null, 0, true),
				new SocialLinkRequest(Platform.OTHER, "A", null, null, null, 0, true),
				new SocialLinkRequest(Platform.OTHER, "A", null, "javascript:alert(1)", null, 0, true),
				new SocialLinkRequest(Platform.OTHER, "A", null, "https://", null, 0, true),
				new SocialLinkRequest(Platform.OTHER, "A", null, URL, "file:///a.png", 0, true),
				new SocialLinkRequest(Platform.OTHER, "A".repeat(256), null, URL, null, 0, true),
				new SocialLinkRequest(Platform.OTHER, "A", null, URL, null, -1, true))) {
			assertThrows(IllegalArgumentException.class, () -> service.add(wrong), wrong.toString());
		}
		verify(links, never()).save(any());
	}

	@Test
	void aDeletedLinkCannotBeChanged() {
		when(links.findById(1L)).thenReturn(Optional.empty());
		assertThrows(ResponseStatusException.class, () -> service.delete(1L));
		assertThrows(ResponseStatusException.class,
				() -> service.update(1L, new SocialLinkRequest(Platform.OTHER, "A", null, URL, null, 0, true)));
	}
}
