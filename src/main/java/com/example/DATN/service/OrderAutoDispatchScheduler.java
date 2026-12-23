package com.example.DATN.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Bộ lập lịch chạy ngầm 24/7 (ngay cả khi Admin không ngồi máy):
 * - Tự động chia các đơn mới chưa có nhân viên phụ trách cho nhân viên ít đơn nhất.
 * - Tự động điều chuyển các đơn PENDING_CONFIRMATION quá hạn SLA từ nhân viên chậm xử lý sang nhân viên đã rảnh / ít đơn hơn.
 */
@Component
public class OrderAutoDispatchScheduler {

    private static final Logger log = LoggerFactory.getLogger(OrderAutoDispatchScheduler.class);

    @Autowired
    private OrderService orderService;

    @Scheduled(fixedDelay = 30_000, initialDelay = 15_000)
    public void runAutoDispatchAndRebalance() {
        try {
            OrderService.AutoDispatchResult res = orderService.autoDispatchAndRebalance(
                    false, "Hệ thống Tự động điều phối (24/7)");
            if (res != null && res.totalMoved() > 0) {
                log.info("Auto-Dispatch 24/7: chia mới {} đơn, điều phối lại {} đơn quá hạn/cân tải.",
                        res.newlyAssignedCount(), res.reassignedCount());
            }
        } catch (Exception ex) {
            log.warn("Auto-Dispatch scheduler skipped cycle: {}", ex.getMessage());
        }
    }
}
