package com.threadform.cart;

import jakarta.validation.constraints.NotBlank;

public record MergeGuestCartRequest(@NotBlank String guestId) {
}
