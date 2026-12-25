package com.shiel.campaignapi.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import java.util.Date;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import com.shiel.campaignapi.dto.PrayerCard;
import com.shiel.campaignapi.dto.PrayerDecision;
import com.shiel.campaignapi.dto.PrayerForm;
import com.shiel.campaignapi.entity.PrayerRequest;
import com.shiel.campaignapi.entity.PrayerRequest.Status;
import com.shiel.campaignapi.entity.User;
import com.shiel.campaignapi.repository.MemberMarkRepository;
import com.shiel.campaignapi.repository.PrayerRequestRepository;
import com.shiel.campaignapi.repository.UserRepository;

class PrayerRequestServiceTest {
	private static final int OWNER = 1;
	private static final int OTHER = 2;
	private static final PrayerDecision READ = new PrayerDecision(0, null, null, null);

	private final PrayerRequestRepository prayers = mock(PrayerRequestRepository.class);
	private final MemberMarkRepository marks = mock(MemberMarkRepository.class);
	private final UserRepository users = mock(UserRepository.class);
	private final PushNotificationService push = mock(PushNotificationService.class);
	private final PrayerRequestService service = new PrayerRequestService(prayers, marks, users, push);
	private final PrayerRequest prayer = new PrayerRequest(OWNER);

	@BeforeEach
	void setUp() {
		prayer.setText("Please pray");
		ReflectionTestUtils.setField(prayer, "prayerId", 5L);
		when(prayers.findById(5L)).thenReturn(Optional.of(prayer));
		when(prayers.save(any())).thenAnswer(call -> call.getArgument(0));
	}

	private PrayerCard cardFor(Integer viewer) {
		User owner = new User().setFullName("Mary");
		owner.setUserId(OWNER);
		when(prayers.findShown(any(), any())).thenReturn(new PageImpl<>(List.of(prayer)));
		when(users.findAllById(any())).thenReturn(List.of(owner));
		return service.findShown(viewer, PageRequest.of(0, 5)).content().get(0);
	}

	@Test
	void onlyMembersSeeNamesAndOnlyTheOwnerTheNumber() {
		assertNull(cardFor(null).name());
		assertEquals("Mary", cardFor(OTHER).name());
		assertNull(cardFor(OTHER).prayingCount());
		assertEquals(0L, cardFor(OWNER).prayingCount());
		prayer.setHideName(true);
		assertNull(cardFor(OTHER).name());
	}

	@Test
	void aThankYouIsHiddenUntilItIsApproved() {
		service.approve(5L, READ);
		service.markAnswered(OWNER, 5L, " Thank you ");
		assertNull(cardFor(OTHER).thanks());
		service.approveThanks(5L, READ);
		assertEquals("Thank you", cardFor(OTHER).thanks());
	}

	@Test
	void anAdminCannotApproveATextThatWasChanged() {
		assertThrows(ResponseStatusException.class, () -> service.approve(5L, new PrayerDecision(3, null, null, null)));
		assertThrows(ResponseStatusException.class,
				() -> service.approve(5L, new PrayerDecision(null, null, null, null)));
		assertEquals(Status.WAITING, prayer.getStatus());
	}

	@Test
	void managersAreToldOncePerWaitingRequest() {
		PrayerForm form = new PrayerForm("Please pray", false, false);
		service.update(OWNER, 5L, form);
		verify(push, never()).notifyMembers(any(), anyString(), anyString());
		service.approve(5L, READ);
		service.update(OWNER, 5L, form);
		service.update(OWNER, 5L, form);
		verify(push, times(1)).notifyMembers(any(), anyString(), anyString());
	}

	@Test
	void anEditHidesTheRequestAgain() {
		service.approve(5L, READ);
		assertTrue(prayer.isCurrent(new Date()));
		service.update(OWNER, 5L, new PrayerForm("Other words", false, false));
		assertEquals(Status.WAITING, prayer.getStatus());
		assertFalse(prayer.isCurrent(new Date()));
	}

	@Test
	void nobodyTouchesTheRequestOfSomebodyElse() {
		assertThrows(ResponseStatusException.class,
				() -> service.update(OTHER, 5L, new PrayerForm("x", false, false)));
		assertThrows(ResponseStatusException.class, () -> service.deleteOwn(OTHER, 5L));
		assertThrows(ResponseStatusException.class, () -> service.renew(OTHER, 5L));
		verify(prayers, never()).deleteById(any());
	}

	@Test
	void prayingNeedsARequestThatIsShown() {
		assertThrows(ResponseStatusException.class, () -> service.setPraying(OTHER, 5L, true));
		service.approve(5L, READ);
		prayer.setTeamOnly(true);
		assertThrows(ResponseStatusException.class, () -> service.setPraying(OTHER, 5L, true));
		prayer.setTeamOnly(false);
		assertThrows(IllegalArgumentException.class, () -> service.setPraying(OWNER, 5L, true));
		prayer.setExpiresAt(new Date(0));
		assertThrows(ResponseStatusException.class, () -> service.setPraying(OTHER, 5L, true));
		verify(marks, never()).add(anyString(), anyLong(), any());
	}

	@Test
	void theMemberIsToldOnceADay() {
		service.approve(5L, READ);
		when(marks.add(anyString(), eq(5L), any())).thenReturn(1);
		when(marks.countByKindAndRecordId(any(), eq(5L))).thenReturn(1L, 2L);
		service.setPraying(OTHER, 5L, true);
		service.setPraying(3, 5L, true);
		verify(push, times(1)).notifyMember(eq(OWNER), contains("praying"), eq("1 person is praying for your request."));
	}

	@Test
	void threeOpenRequestsAreTheMost() {
		when(prayers.countOpen(eq(OWNER), any())).thenReturn(3L);
		assertThrows(ResponseStatusException.class, () -> service.add(OWNER, new PrayerForm("x", false, false)));
		// Changing one of the three is fine, sending a rejected one again is not.
		service.update(OWNER, 5L, new PrayerForm("y", false, false));
		service.reject(5L, READ);
		assertThrows(ResponseStatusException.class,
				() -> service.update(OWNER, 5L, new PrayerForm("z", false, false)));
	}

	@Test
	void anEmergencyEndsWithTheRequest() {
		service.setEmergency(5L, true);
		service.approve(5L, READ);
		assertTrue(cardFor(null).emergency());
		service.setEmergency(5L, false);
		assertFalse(cardFor(null).emergency());

		service.setEmergency(5L, true);
		prayer.setExpiresAt(new Date(0));
		service.renew(OWNER, 5L);
		assertFalse(prayer.isEmergency());

		service.setEmergency(5L, true);
		service.markAnswered(OWNER, 5L, null);
		assertFalse(prayer.isEmergency());
		assertThrows(ResponseStatusException.class, () -> service.setEmergency(5L, true));

		service.reject(5L, READ);
		assertThrows(ResponseStatusException.class, () -> service.setEmergency(5L, true));
	}

	@Test
	void refusesEmptyAndLongTexts() {
		for (String text : new String[] { null, "  ", "x".repeat(501) }) {
			assertThrows(IllegalArgumentException.class, () -> service.add(OWNER, new PrayerForm(text, false, false)));
		}
	}
}
