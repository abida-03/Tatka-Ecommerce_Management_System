package com.ecommerce.util;

import javafx.scene.image.Image;

public final class ImageUtil {
	private static final String CLASSPATH_PREFIX = "classpath:";
	private static final String IMAGES_ROOT = "/images/";
	private static final String PLACEHOLDER_PATH = "/images/placeholder.jpg";

	private ImageUtil() {}

	public static Image load(String input) {
		return load(input, 0, 0, true, true);
	}

	public static Image load(String input, double requestedWidth, double requestedHeight) {
		return load(input, requestedWidth, requestedHeight, true, true);
	}

	public static Image load(String input, double requestedWidth, double requestedHeight, boolean preserveRatio, boolean smooth) {
		try {
			String normalized = normalizeToLoadableUrl(input);
			if (normalized == null) return null;

			if (normalized.startsWith(CLASSPATH_PREFIX)) {
				String cp = normalized.substring(CLASSPATH_PREFIX.length());
				if (!cp.startsWith("/")) cp = "/" + cp;
				var stream = ImageUtil.class.getResourceAsStream(cp);
				if (stream != null) {
					return new Image(stream, requestedWidth, requestedHeight, preserveRatio, smooth);
				}
				return null;
			}

			return new Image(normalized, requestedWidth, requestedHeight, preserveRatio, smooth);
		} catch (Exception ex) {
			return null;
		}
	}

	public static Image loadOrPlaceholder(String input, double requestedWidth, double requestedHeight, boolean preserveRatio, boolean smooth) {
		Image img = load(input, requestedWidth, requestedHeight, preserveRatio, smooth);
		if (img == null || img.isError()) {
			return loadFromClasspath(PLACEHOLDER_PATH, requestedWidth, requestedHeight, preserveRatio, smooth);
		}
		return img;
	}

	public static Image loadFromClasspath(String classpathPath) {
		return loadFromClasspath(classpathPath, 0, 0, true, true);
	}

	public static Image loadFromClasspath(String classpathPath, double requestedWidth, double requestedHeight, boolean preserveRatio, boolean smooth) {
		try {
			String cp = classpathPath;
			if (!cp.startsWith("/")) cp = "/" + cp;
			var stream = ImageUtil.class.getResourceAsStream(cp);
			if (stream != null) {
				return new Image(stream, requestedWidth, requestedHeight, preserveRatio, smooth);
			}
		} catch (Exception ignored) {}
		return null;
	}

	public static String normalizeForStorage(String input) {
		if (input == null) return null;
		String trimmed = input.trim();
		if (trimmed.isEmpty()) return trimmed;
		String forward = trimmed.replace('\\', '/');

		// External URLs should be kept as-is
		if (forward.startsWith("http://") || forward.startsWith("https://")) {
			return forward;
		}

		// If any path contains /images/, store from that point
		int idx = forward.indexOf(IMAGES_ROOT);
		if (idx >= 0) {
			return forward.substring(idx);
		}

		// If starts with images/ (missing leading slash), add it
		if (forward.startsWith("images/")) {
			return "/" + forward;
		}

		// Otherwise return as-is
		return forward;
	}

	private static String normalizeToLoadableUrl(String input) {
		if (input == null) return null;
		String trimmed = input.trim();
		if (trimmed.isEmpty()) return null;

		String forward = trimmed.replace('\\', '/');

		// Map ANY path containing /images/ to classpath
		int imagesIdx = forward.indexOf(IMAGES_ROOT);
		if (imagesIdx >= 0) {
			String cpPath = forward.substring(imagesIdx);
			return CLASSPATH_PREFIX + cpPath;
		}

		// Already a URL-like input
		if (forward.startsWith("http://") || forward.startsWith("https://") || forward.startsWith("file:/") || forward.startsWith("jar:")) {
			return forward;
		}

		// If it already looks like a classpath path
		if (forward.startsWith("classpath:")) {
			return forward;
		}
		if (forward.startsWith("/images/")) {
			return CLASSPATH_PREFIX + forward;
		}
		if (forward.startsWith("images/")) {
			return CLASSPATH_PREFIX + "/" + forward;
		}

		// Windows drive-absolute path like D:/...
		int colon = forward.indexOf(":/");
		if (colon == 1 || colon == 2) {
			// If user saved a local absolute path with no /images/, we can only attempt to load as file URL
			return "file:/" + forward;
		}

		// Fallback: treat as a relative filename under /images/
		return CLASSPATH_PREFIX + IMAGES_ROOT + forward;
	}
} 