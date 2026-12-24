package com.shiel.campaignapi.controller;

import java.util.List;

import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.shiel.campaignapi.dto.SocialLinkRequest;
import com.shiel.campaignapi.entity.ActivityLog.Action;
import com.shiel.campaignapi.entity.SocialLink;
import com.shiel.campaignapi.service.ActivityLogService;
import com.shiel.campaignapi.service.SocialLinkService;

/** An empty list is answered with [] and not with 404, unlike the older lists. */
@RestController
public class SocialLinkController {
	private final SocialLinkService socialLinkService;
	private final ActivityLogService activityLog;

	public SocialLinkController(SocialLinkService socialLinkService, ActivityLogService activityLog) {
		this.socialLinkService = socialLinkService;
		this.activityLog = activityLog;
	}

	/** Public, for the mobile app. */
	@GetMapping("/social-links/all")
	public List<SocialLink> getActiveLinks() {
		return socialLinkService.findActive();
	}

	@GetMapping("/admin/social-links")
	public List<SocialLink> getLinks() {
		return socialLinkService.findAll();
	}

	@PostMapping("/admin/social-links")
	public SocialLink addLink(@RequestBody SocialLinkRequest request) {
		return logged(Action.SOCIAL_LINK_ADDED, socialLinkService.add(request));
	}

	@PostMapping("/admin/social-links/{linkId}")
	public SocialLink updateLink(@PathVariable Long linkId, @RequestBody SocialLinkRequest request) {
		return logged(Action.SOCIAL_LINK_UPDATED, socialLinkService.update(linkId, request));
	}

	@DeleteMapping("/admin/social-links/{linkId}")
	public SocialLink deleteLink(@PathVariable Long linkId) {
		return logged(Action.SOCIAL_LINK_DELETED, socialLinkService.delete(linkId));
	}

	private SocialLink logged(Action action, SocialLink link) {
		activityLog.record(action, link.getLinkId(), link.getTitle());
		return link;
	}
}
