package com.ecommerce.product.service;

import org.springframework.util.StringUtils;

import java.util.Locale;

/**
 * Normalizes URL-friendly slugs from explicit input or display names.
 */
public final class SlugUtils {

    private SlugUtils() {
    }

    public static String resolveSlug(String explicitSlug, String fallbackName) {
        String source = StringUtils.hasText(explicitSlug) ? explicitSlug : fallbackName;
        String normalized = source.trim()
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("^-+|-+$", "");
        if (normalized.isEmpty()) {
            throw new IllegalArgumentException("Slug cannot be empty");
        }
        return normalized;
    }
}
