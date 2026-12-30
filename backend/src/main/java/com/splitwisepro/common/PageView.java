package com.splitwisepro.common;

import java.util.List;

public record PageView<T>(List<T> items, int page, int totalPages, long totalItems) {
}
