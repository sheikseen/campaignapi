package com.shiel.campaignapi.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.shiel.campaignapi.dto.RevenueReportDto;
import com.shiel.campaignapi.repository.BookingRepository;

class AdminServiceTest {
	private final BookingRepository bookings = mock(BookingRepository.class);
	private final AdminService service = new AdminService(null, null, bookings, null, null, null, null);

	@Test
	void revenueAddsDaysUpToMonths() {
		when(bookings.sumByDay(any(), any(), any())).thenReturn(List.of(
				new Object[] { LocalDate.of(2026, 1, 5), new BigDecimal("600"), 1L },
				new Object[] { LocalDate.of(2026, 1, 9), new BigDecimal("400"), 2L },
				new Object[] { LocalDate.of(2026, 2, 1), new BigDecimal("100"), 1L }));

		RevenueReportDto report = service.getRevenue(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 2, 28), "month");

		assertEquals(new BigDecimal("1100"), report.totalAmount());
		assertEquals(4, report.bookings());
		assertEquals(List.of(new RevenueReportDto.Point("2026-01", new BigDecimal("1000"), 3),
				new RevenueReportDto.Point("2026-02", new BigDecimal("100"), 1)), report.points());
	}

	@Test
	void revenueRejectsABadRangeOrGrouping() {
		LocalDate day = LocalDate.of(2026, 1, 1);
		assertThrows(IllegalArgumentException.class, () -> service.getRevenue(day, day.minusDays(1), "day"));
		assertThrows(IllegalArgumentException.class, () -> service.getRevenue(day, day, "week"));
	}

	@Test
	void csvCellsAreQuotedAndCannotRunAsFormulas() {
		assertEquals("\"x,\"\"y\"\"\"", AdminService.csvCell("x,\"y\""));
		assertEquals("'=1+1", AdminService.csvCell("=1+1"));
		assertEquals("'+91", AdminService.csvCell("+91"));
		assertEquals("", AdminService.csvCell(null));
	}
}
