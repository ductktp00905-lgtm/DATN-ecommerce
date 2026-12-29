package com.example.DATN.controller.admin;

import com.example.DATN.entity.OrderStatusHistory;
import com.example.DATN.entity.StoreSetting;
import com.example.DATN.repository.OrderStatusHistoryRepository;
import com.example.DATN.repository.StoreSettingRepository;
import com.example.DATN.repository.SupportTicketRepository;
import com.example.DATN.service.SupportAiAssistantService;
import com.example.DATN.util.PaginationUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Trung tâm điều khiển & Giám sát toàn bộ hệ thống AI Agent tự động hóa của FlareHub:
 * 1. AI Agent tự động xử lý trạng thái hóa đơn 24/7
 * 2. Tự động chia & điều phối đơn hàng theo SLA
 * 3. AI Chat hỗ trợ & tự động lên đơn cho khách hàng
 * + Nhật ký hoạt động tập trung của AI Agent.
 */
@Controller
@RequestMapping("/admin/agent-center")
public class AdminAgentCenterController {

    @Autowired(required = false)
    private StoreSettingRepository storeSettingRepository;

    @Autowired(required = false)
    private OrderStatusHistoryRepository orderStatusHistoryRepository;

    @Autowired(required = false)
    private SupportTicketRepository supportTicketRepository;

    @Autowired(required = false)
    private SupportAiAssistantService aiAssistantService;

    @GetMapping
    public String center(@RequestParam(required = false, defaultValue = "ALL") String filter,
                         @RequestParam(defaultValue = "1") int page,
                         @RequestParam(defaultValue = "12") int size,
                         Model model) {
        StoreSetting setting = (storeSettingRepository != null)
                ? storeSettingRepository.findTopByOrderByIdAsc().orElseGet(StoreSetting::new)
                : new StoreSetting();

        List<OrderStatusHistory> allHistories = (orderStatusHistoryRepository != null)
                ? orderStatusHistoryRepository.findAll()
                : List.of();

        List<OrderStatusHistory> autoLogs = allHistories.stream()
                .filter(h -> {
                    String by = h.getUpdatedBy() != null ? h.getUpdatedBy().toLowerCase(Locale.ROOT) : "";
                    String title = h.getActionTitle() != null ? h.getActionTitle().toLowerCase(Locale.ROOT) : "";
                    return by.contains("ai agent")
                            || by.contains("tự động")
                            || title.contains("ai agent")
                            || title.contains("tự động điều phối")
                            || title.contains("tự động chia");
                })
                .sorted(Comparator.comparing(OrderStatusHistory::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder()))
                        .thenComparing(OrderStatusHistory::getHistoryId, Comparator.nullsLast(Comparator.reverseOrder())))
                .toList();

        long agentOrderActionsCount = autoLogs.stream()
                .filter(h -> (h.getUpdatedBy() != null && h.getUpdatedBy().toLowerCase(Locale.ROOT).contains("ai agent"))
                        || (h.getActionTitle() != null && h.getActionTitle().toLowerCase(Locale.ROOT).contains("ai agent")))
                .count();
        long autoDispatchActionsCount = autoLogs.size() - agentOrderActionsCount;

        String cleanFilter = filter != null ? filter.trim().toUpperCase(Locale.ROOT) : "ALL";
        List<OrderStatusHistory> filteredLogs = autoLogs.stream()
                .filter(h -> {
                    boolean isAgentOrder = (h.getUpdatedBy() != null && h.getUpdatedBy().toLowerCase(Locale.ROOT).contains("ai agent"))
                            || (h.getActionTitle() != null && h.getActionTitle().toLowerCase(Locale.ROOT).contains("ai agent"));
                    if ("ORDER_AGENT".equals(cleanFilter)) return isAgentOrder;
                    if ("DISPATCH".equals(cleanFilter)) return !isAgentOrder;
                    return true;
                })
                .toList();

        PaginationUtil.PageResult<OrderStatusHistory> pageResult = PaginationUtil.paginate(filteredLogs, page, size);

        long openSupportTickets = (supportTicketRepository != null)
                ? supportTicketRepository.findAll().stream()
                        .filter(t -> "OPEN".equalsIgnoreCase(t.getStatus()))
                        .count()
                : 0;

        model.addAttribute("autoProcessEnabled", !Boolean.FALSE.equals(setting.getAutoProcessOrders()));
        model.addAttribute("autoProcessDelayMinutes",
                setting.getAutoProcessDelayMinutes() != null && setting.getAutoProcessDelayMinutes() >= 2
                        ? setting.getAutoProcessDelayMinutes() : 15);
        model.addAttribute("autoAssignEnabled", !Boolean.FALSE.equals(setting.getAutoAssignOrders()));
        model.addAttribute("autoReassignMinutes",
                setting.getAutoReassignMinutes() != null && setting.getAutoReassignMinutes() >= 1
                        ? setting.getAutoReassignMinutes() : 5);
        model.addAttribute("aiChatEnabled", aiAssistantService != null && aiAssistantService.isAiEnabled());
        model.addAttribute("aiChatMode", aiAssistantService != null ? aiAssistantService.getActiveModeLabel() : "OFF");
        model.addAttribute("aiChatModel", aiAssistantService != null ? aiAssistantService.getGeminiModel() : "auto");
        model.addAttribute("openSupportTickets", openSupportTickets);
        model.addAttribute("totalAutoLogs", autoLogs.size());
        model.addAttribute("agentOrderActionsCount", agentOrderActionsCount);
        model.addAttribute("autoDispatchActionsCount", autoDispatchActionsCount);
        model.addAttribute("selectedFilter", cleanFilter);
        model.addAttribute("logs", pageResult.content());
        model.addAttribute("pageResult", pageResult);

        return "admin/agent-center";
    }
}
