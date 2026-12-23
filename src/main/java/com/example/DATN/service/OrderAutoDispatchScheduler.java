package com.example.DATN.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Bộ lập lịch chạy ngầm 24/7 (ngay cả khi Admin/STAFF không ngồi máy, và vẫn hoạt động song song khi đang ngồi máy theo dõi):
 * 1. Tự động chia đơn mới & điều phối lại đơn quá hạn SLA từ nhân viên chậm xử lý sang nhân viên đã rảnh.
 * 2. AI Agent tự động xử lý trạng thái hóa đơn (Chờ xác nhận -> Chuẩn bị hàng -> Đang giao) sau 1-2 phút nếu nhân viên/Admin chưa kịp thao tác.
 */
@Component
public class OrderAutoDispatchScheduler {

    private static final Logger log = LoggerFactory.getLogger(OrderAutoDispatchScheduler.class);

    @Autowired
    private OrderService orderService;

    @Scheduled(fixedDelay = 20_000, initialDelay = 12_000)
    public void runAutoDispatchAndAgentOrderProcessing() {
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

        try {
            List<OrderService.AgentOrderAction> actions = orderService.autoProcessPendingOrdersByAgent(
                    false, "🤖 AI Agent FlareHub");
            if (actions != null && !actions.isEmpty()) {
                log.info("AI Agent 24/7: đã tự động xử lý trạng thái cho {} đơn hàng.", actions.size());
            }
        } catch (Exception ex) {
            log.warn("AI Agent order processor skipped cycle: {}", ex.getMessage());
        }
    }
}
