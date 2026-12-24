package com.shiel.campaignapi.dto;

import java.util.Date;

/** The result of the last look at the website. error is null when it worked. */
public record ArticleCheck(Date checkedAt, int added, int updated, String error) {
}
