package com.shiel.campaignapi.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** One person at the entrance: the booker, stored on the booking, or a dependent. */
public interface Attendee {

	enum ReceivedVia {
		CASH, UPI
	}

	LocalDateTime getCheckedInAt();

	void setCheckedInAt(LocalDateTime checkedInAt);

	Integer getCheckedInBy();

	void setCheckedInBy(Integer checkedInBy);

	/** Null when not recorded, 0 when not paid. */
	BigDecimal getReceivedAmount();

	void setReceivedAmount(BigDecimal receivedAmount);

	/** Null when nothing was received. */
	ReceivedVia getReceivedVia();

	void setReceivedVia(ReceivedVia receivedVia);

	/** The camp fee for this person at today's prices. */
	BigDecimal fee();
}
