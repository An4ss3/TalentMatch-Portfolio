package com.talentmatch.application.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ApplyRequest(@NotNull Long jobOfferId, @Size(max = 4000) String coverLetter) {
}
