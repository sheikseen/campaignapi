package com.shiel.campaignapi.controller;

import java.util.List;

import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.shiel.campaignapi.config.CurrentUser;
import com.shiel.campaignapi.dto.MyPrayer;
import com.shiel.campaignapi.dto.PageResponse;
import com.shiel.campaignapi.dto.PrayerCard;
import com.shiel.campaignapi.dto.PrayerDecision;
import com.shiel.campaignapi.dto.PrayerForm;
import com.shiel.campaignapi.dto.PrayerRequestDto;
import com.shiel.campaignapi.dto.ThanksRequest;
import com.shiel.campaignapi.entity.ActivityLog.Action;
import com.shiel.campaignapi.entity.PrayerRequest;
import com.shiel.campaignapi.service.ActivityLogService;
import com.shiel.campaignapi.service.PrayerRequestService;
import com.shiel.campaignapi.service.PrayerRequestService.View;

/** Everybody can read GET /prayer-requests. The rest of that path is for members, /admin for admins. */
@RestController
public class PrayerRequestController {
	private final PrayerRequestService prayers;
	private final ActivityLogService activityLog;

	public PrayerRequestController(PrayerRequestService prayers, ActivityLogService activityLog) {
		this.prayers = prayers;
		this.activityLog = activityLog;
	}

	@GetMapping("/prayer-requests")
	public PageResponse<PrayerCard> getShown(Pageable pageable) {
		return prayers.findShown(CurrentUser.id(), pageable);
	}

	@GetMapping("/prayer-requests/mine")
	public List<MyPrayer> getMine() {
		return prayers.findMine(CurrentUser.id());
	}

	@PostMapping("/prayer-requests")
	public MyPrayer add(@RequestBody PrayerForm form) {
		return prayers.add(CurrentUser.id(), form);
	}

	@PostMapping("/prayer-requests/{prayerId}")
	public MyPrayer update(@PathVariable Long prayerId, @RequestBody PrayerForm form) {
		return prayers.update(CurrentUser.id(), prayerId, form);
	}

	@PostMapping("/prayer-requests/{prayerId}/answered")
	public MyPrayer markAnswered(@PathVariable Long prayerId, @RequestBody ThanksRequest request) {
		return prayers.markAnswered(CurrentUser.id(), prayerId, request.thanks());
	}

	@PostMapping("/prayer-requests/{prayerId}/renew")
	public MyPrayer renew(@PathVariable Long prayerId) {
		return prayers.renew(CurrentUser.id(), prayerId);
	}

	@DeleteMapping("/prayer-requests/{prayerId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void deleteOwn(@PathVariable Long prayerId) {
		prayers.deleteOwn(CurrentUser.id(), prayerId);
	}

	@PostMapping("/prayer-requests/{prayerId}/praying")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void setPraying(@PathVariable Long prayerId, @RequestParam boolean praying) {
		prayers.setPraying(CurrentUser.id(), prayerId, praying);
	}

	@PostMapping("/prayer-requests/{prayerId}/report")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void report(@PathVariable Long prayerId) {
		prayers.report(CurrentUser.id(), prayerId);
	}

	@GetMapping("/admin/prayer-requests")
	public PageResponse<PrayerRequestDto> find(@RequestParam(required = false) String q,
			@RequestParam(required = false) View view, Pageable pageable) {
		return prayers.find(q, view, pageable);
	}

	@PostMapping("/admin/prayer-requests/{prayerId}/approve")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void approve(@PathVariable Long prayerId, @RequestBody PrayerDecision decision) {
		log(Action.PRAYER_APPROVED, prayers.approve(prayerId, decision));
	}

	@PostMapping("/admin/prayer-requests/{prayerId}/reject")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void reject(@PathVariable Long prayerId, @RequestBody PrayerDecision decision) {
		log(Action.PRAYER_REJECTED, prayers.reject(prayerId, decision));
	}

	@PostMapping("/admin/prayer-requests/{prayerId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void edit(@PathVariable Long prayerId, @RequestBody PrayerDecision decision) {
		log(Action.PRAYER_UPDATED, prayers.edit(prayerId, decision));
	}

	@PostMapping("/admin/prayer-requests/{prayerId}/approve-thanks")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void approveThanks(@PathVariable Long prayerId, @RequestBody PrayerDecision decision) {
		log(Action.PRAYER_THANKS_APPROVED, prayers.approveThanks(prayerId, decision));
	}

	@PostMapping("/admin/prayer-requests/{prayerId}/keep")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void keep(@PathVariable Long prayerId) {
		log(Action.PRAYER_KEPT, prayers.clearReports(prayerId));
	}

	@PostMapping("/admin/prayer-requests/{prayerId}/emergency")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void setEmergency(@PathVariable Long prayerId, @RequestParam boolean emergency) {
		log(emergency ? Action.PRAYER_EMERGENCY_ON : Action.PRAYER_EMERGENCY_OFF,
				prayers.setEmergency(prayerId, emergency));
	}

	@DeleteMapping("/admin/prayer-requests/{prayerId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void delete(@PathVariable Long prayerId) {
		log(Action.PRAYER_DELETED, prayers.deleteAsAdmin(prayerId));
	}

	/** Without the text, which can be personal. */
	private void log(Action action, PrayerRequest prayer) {
		activityLog.record(action, prayer.getPrayerId(), "Prayer request " + prayer.getPrayerId());
	}
}
