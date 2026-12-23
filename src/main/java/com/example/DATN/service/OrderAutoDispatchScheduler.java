package com.example.DATN.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Bộ lập lịch chạy ngầm 24/7 (dự phòng khi Admin/STAFF tắt trình duyệt hoặc không ngồi máy):
 * - AI Agent trực tiếp xử lý trạng thái hóa đơn (Chờ xác nhận -> Chuẩn bị hàng -> Đang giao)
 *   mà không cần bước điều phối qua lại giữa nhân viên khi không có người trực.
 * - Khi Admin đang mở trình duyệt tại trang Đơn hàng, trình duyệt sẽ chủ động cho con trỏ
 *   🤖 Agent tự động thao tác từng bước thật trên giao diện trước khi lịch ngầm này chạy.
 */
@Component
public class OrderAutoDispatchScheduler {

    private static final Logger log = LoggerFactory.getLogger(OrderAutoDispatchScheduler.class);

    @Autowired
    private OrderService orderService;

    @Scheduled(fixedDelay = 25_000, initialDelay = 15_000)
    public void runAutoDispatchAndAgentOrderProcessing() {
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
