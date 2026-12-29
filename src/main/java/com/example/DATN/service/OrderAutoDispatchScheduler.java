package com.example.DATN.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Bộ lập lịch chạy ngầm 24/7 theo mô hình Bán tự động thực tế (Human-in-the-loop):
 * - Dự phòng khi Admin/STAFF tắt trình duyệt hoặc ngoài giờ hành chính: AI Agent CHỈ tự động
 *   duyệt đơn Chờ xác nhận (PENDING_CONFIRMATION -> PENDING) sau khi đã đợi đủ >1 phút để khách kịp hủy đơn.
 * - Các bước bàn giao vận chuyển (Đang giao) và xác nhận giao thành công / thu tiền (Hoàn tất)
 *   TUYỆT ĐỐI KHÔNG tự chạy ngầm mà bắt buộc Admin/Nhân viên xác nhận thủ công theo giao nhận thực tế.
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
