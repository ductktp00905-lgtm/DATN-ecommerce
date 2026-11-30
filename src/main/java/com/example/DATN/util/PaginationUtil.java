package com.example.DATN.util;

import java.util.Collections;
import java.util.List;

/**
 * Tiện ích phân trang dùng chung cho danh sách in-memory đã lọc/sắp xếp.
 */
public final class PaginationUtil {

    private PaginationUtil() {
    }

    public record PageResult<T>(
            List<T> content,
            int currentPage,
            int totalPages,
            long totalItems,
            int pageSize
    ) {
        public boolean hasPrevious() {
            return currentPage > 1;
        }

        public boolean hasNext() {
            return currentPage < totalPages;
        }

        public int startItem() {
            if (totalItems == 0) return 0;
            return (currentPage - 1) * pageSize + 1;
        }

        public int endItem() {
            return (int) Math.min((long) currentPage * pageSize, totalItems);
        }
    }

    public static <T> PageResult<T> paginate(List<T> items, Integer pageParam, int pageSize) {
        int size = Math.max(1, pageSize);
        List<T> safeList = items == null ? Collections.emptyList() : items;
        long totalItems = safeList.size();
        int totalPages = Math.max(1, (int) Math.ceil((double) totalItems / size));
        int currentPage = (pageParam == null || pageParam < 1) ? 1 : Math.min(pageParam, totalPages);

        int fromIndex = (currentPage - 1) * size;
        int toIndex = (int) Math.min(fromIndex + size, totalItems);
        List<T> content = fromIndex >= totalItems ? Collections.emptyList() : safeList.subList(fromIndex, toIndex);

        return new PageResult<>(content, currentPage, totalPages, totalItems, size);
    }
}
