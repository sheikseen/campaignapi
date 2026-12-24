package com.shiel.campaignapi.service;

import java.util.List;
import java.util.regex.Pattern;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.shiel.campaignapi.dto.SocialLinkRequest;
import com.shiel.campaignapi.entity.SocialLink;
import com.shiel.campaignapi.repository.SocialLinkRepository;

@Service
public class SocialLinkService {
	private static final int MAX_TEXT = 255;
	private static final int MAX_ORDER = 999;
	/** Phones open these links, so nothing but web pages. */
	private static final Pattern WEB_LINK = Pattern.compile("https?://[^\\s/]\\S*", Pattern.CASE_INSENSITIVE);

	private final SocialLinkRepository repository;

	public SocialLinkService(SocialLinkRepository repository) {
		this.repository = repository;
	}

	public List<SocialLink> findAll() {
		return repository.findAllByOrderBySortOrderAscLinkIdAsc();
	}

	public List<SocialLink> findActive() {
		return repository.findByActiveTrueOrderBySortOrderAscLinkIdAsc();
	}

	public SocialLink add(SocialLinkRequest request) {
		return save(new SocialLink(), request);
	}

	public SocialLink update(Long linkId, SocialLinkRequest request) {
		return save(find(linkId), request);
	}

	public SocialLink delete(Long linkId) {
		SocialLink link = find(linkId);
		repository.delete(link);
		return link;
	}

	private SocialLink find(Long linkId) {
		return repository.findById(linkId).orElseThrow(
				() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "This social link does not exist any more."));
	}

	private SocialLink save(SocialLink link, SocialLinkRequest request) {
		if (request.platform() == null) {
			throw new IllegalArgumentException("Choose a platform");
		}
		if (request.title() == null || request.title().isBlank()) {
			throw new IllegalArgumentException("Enter a title");
		}
		if (request.url() == null || !WEB_LINK.matcher(request.url()).matches()
				|| request.image() != null && !WEB_LINK.matcher(request.image()).matches()) {
			throw new IllegalArgumentException("Links must start with http:// or https://");
		}
		if (isTooLong(request.title()) || isTooLong(request.description()) || isTooLong(request.url())
				|| isTooLong(request.image())) {
			throw new IllegalArgumentException("Texts and links can have " + MAX_TEXT + " characters at most");
		}
		if (request.sortOrder() < 0 || request.sortOrder() > MAX_ORDER) {
			throw new IllegalArgumentException("The order must be from 0 to " + MAX_ORDER);
		}
		link.set(request);
		return repository.save(link);
	}

	private static boolean isTooLong(String text) {
		return text != null && text.length() > MAX_TEXT;
	}
}
